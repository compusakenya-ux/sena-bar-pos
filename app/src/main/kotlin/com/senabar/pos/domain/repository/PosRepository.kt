package com.senabar.pos.domain.repository

import androidx.room.withTransaction
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.OverrideApproval
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.PinHasher
import com.senabar.pos.core.security.TaskPermissions
import com.senabar.pos.core.security.UnauthorizedActionException
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.AuditHashChain
import com.senabar.pos.data.local.SenaBarCatalogSeed
import com.senabar.pos.data.local.SenaBarDatabase
import com.senabar.pos.data.local.entity.AuditActionType
import com.senabar.pos.data.local.entity.AuditTrailEntity
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.data.local.entity.CreditPaymentEntity
import com.senabar.pos.data.local.entity.ExpenseEntity
import com.senabar.pos.data.local.entity.ExpenseStatus
import com.senabar.pos.data.local.entity.KitchenStatus
import com.senabar.pos.data.local.entity.PaymentMethod
import com.senabar.pos.data.local.entity.PriceHistoryEntity
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.data.local.entity.SaleEntity
import com.senabar.pos.data.local.entity.SaleItemEntity
import com.senabar.pos.data.local.entity.SaleStatus
import com.senabar.pos.data.local.entity.StockMovementEntity
import com.senabar.pos.data.local.entity.StockMovementType
import com.senabar.pos.data.local.entity.SyncEntityType
import com.senabar.pos.data.local.entity.SyncQueueEntity
import com.senabar.pos.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class CartLineInput(
  val productId: String,
  val quantity: Double
)

data class SaleWithItems(
  val sale: SaleEntity,
  val items: List<SaleItemEntity>
)

data class KitchenOrderTicket(
  val sale: SaleEntity,
  val kitchenItems: List<SaleItemEntity>,
  val allItems: List<SaleItemEntity>
)

data class DefaultStaffSetup(
  val supervisorName: String = "Floor Supervisor",
  val supervisorPin: String = "",
  val waiterName: String = "Head Waiter",
  val waiterPin: String = "",
  val chefName: String = "Head Chef",
  val chefPin: String = ""
)

class PosRepository(
  private val db: SenaBarDatabase,
  private val deviceId: String = "SENA-BAR-POS"
) {
  private val branchDao = db.branchConfigDao()
  private val userDao = db.userDao()
  private val productDao = db.productDao()
  private val saleDao = db.saleDao()
  private val stockMovementDao = db.stockMovementDao()
  private val priceHistoryDao = db.priceHistoryDao()
  private val creditPaymentDao = db.creditPaymentDao()
  private val expenseDao = db.expenseDao()
  private val auditDao = db.auditTrailDao()
  private val syncQueueDao = db.syncQueueDao()

  // ==================== REACTIVE STREAMS ====================

  fun observeBranch(): Flow<BranchConfigEntity?> = branchDao.observeBranch()
  fun observeActiveUsers(): Flow<List<UserEntity>> = userDao.observeActiveUsers()
  fun observeAllUsers(): Flow<List<UserEntity>> = userDao.observeAllUsers()
  fun observeActiveProducts(): Flow<List<ProductEntity>> = productDao.observeActiveProducts()
  fun observeActiveProductsByStation(station: String): Flow<List<ProductEntity>> =
    productDao.observeActiveProductsByStation(station)
  fun observeAllProducts(): Flow<List<ProductEntity>> = productDao.observeAllProducts()
  fun observeAllSales(): Flow<List<SaleEntity>> = saleDao.observeAllSales()
  fun observeTodaySales(): Flow<List<SaleEntity>> =
    saleDao.observeSalesForDate(KesFormatter.todayDateKey())
  fun observeTodaySalesForWaiter(waiterId: String): Flow<List<SaleEntity>> =
    saleDao.observeSalesForDateAndWaiter(KesFormatter.todayDateKey(), waiterId)
  fun observeOpenTabs(): Flow<List<SaleEntity>> = saleDao.observeOpenTabsWithBalance()
  fun observeExpenses(): Flow<List<ExpenseEntity>> = expenseDao.observeAll()
  fun observeAuditTrail(): Flow<List<AuditTrailEntity>> = auditDao.observeAll()
  fun observePendingSyncCount(): Flow<Int> = syncQueueDao.observePendingCount()
  fun observeStockMovementsForProduct(productId: String): Flow<List<StockMovementEntity>> =
    stockMovementDao.observeForProduct(productId)
  fun observePriceHistoryForProduct(productId: String): Flow<List<PriceHistoryEntity>> =
    priceHistoryDao.observeForProduct(productId)

  /**
   * Reactive Kitchen Display System (KDS) feed returning active & served kitchen order tickets
   * with their food/grill items resolved cleanly.
   */
  fun observeKitchenOrders(): Flow<List<KitchenOrderTicket>> =
    saleDao.observeKitchenOrders().map { sales ->
      if (sales.isEmpty()) {
        emptyList()
      } else {
        val itemsBySaleId = saleDao.getItemsForSales(sales.map { it.id }).groupBy { it.saleId }
        sales.map { sale ->
          val allItems = itemsBySaleId[sale.id].orEmpty()
          val kitchenItems = allItems.filter { it.station.equals(ProductStation.KITCHEN, ignoreCase = true) }
          KitchenOrderTicket(sale = sale, kitchenItems = kitchenItems, allItems = allItems)
        }
      }
    }

  suspend fun getBranch(): BranchConfigEntity? = branchDao.getBranch()

  suspend fun getSaleWithItems(saleId: String): SaleWithItems? {
    val sale = saleDao.getSaleById(saleId) ?: return null
    val items = saleDao.getItemsForSale(saleId)
    return SaleWithItems(sale, items)
  }

  suspend fun buildReceiptData(saleId: String): ReceiptFormatter.ReceiptData? {
    val branch = branchDao.getBranch() ?: return null
    val saleWithItems = getSaleWithItems(saleId) ?: return null
    val sale = saleWithItems.sale
    return ReceiptFormatter.ReceiptData(
      businessName = branch.businessName,
      businessType = branch.businessType,
      branchName = branch.branchName,
      branchLocation = branch.location,
      branchPhone = branch.phone,
      tillOrPaybill = branch.tillOrPaybill,
      kraPin = branch.kraPin,
      customBranchNote = branch.customReceiptNote,
      receiptNo = sale.receiptNo,
      timestampMillis = sale.createdAt,
      tableOrTab = sale.tableOrTab,
      waiterName = sale.waiterName,
      paymentMethod = PaymentMethod.displayLabel(sale.paymentMethod),
      paymentRef = sale.paymentRef,
      splitPaymentDetails = sale.splitPaymentDetails,
      orderNotes = sale.orderNotes,
      kitchenStatus = sale.kitchenStatus,
      customerName = sale.customerName,
      customerPhone = sale.customerPhone,
      lines = saleWithItems.items.map {
        ReceiptFormatter.ReceiptLine(
          productName = it.productName,
          unit = it.unit,
          quantity = it.quantity,
          unitPriceKes = it.unitPriceKes,
          lineTotalKes = it.lineTotalKes,
          station = it.station
        )
      },
      subtotalKes = sale.subtotalKes,
      discountKes = sale.discountKes,
      totalKes = sale.totalKes,
      amountPaidKes = sale.amountPaidKes,
      balanceDueKes = sale.balanceDueKes,
      isVoided = sale.status == SaleStatus.VOIDED,
      voidedBy = sale.voidedByName,
      voidReason = sale.voidReason,
      overrideApprovedBy = sale.overrideApprovedBy
    )
  }

  // ==================== ONBOARDING, AUTH & PIN OVERRIDES ====================

  suspend fun setupBranchAndInitialManager(
    businessName: String,
    businessType: String = "Bar & Grill",
    branchName: String,
    branchCode: String = "",
    location: String,
    phone: String,
    tillOrPaybill: String,
    kraPin: String = "",
    managerName: String,
    managerPin: String,
    seedStarterCatalog: Boolean = true,
    defaultStaff: DefaultStaffSetup? = null,
    nowMillis: Long = System.currentTimeMillis()
  ): AuthenticatedUser {
    require(businessName.isNotBlank()) { "Business name is required." }
    require(branchName.isNotBlank()) { "Branch name is required." }
    require(managerName.isNotBlank()) { "Manager name is required." }
    require(PinHasher.isValidPinFormat(managerPin)) { "Manager PIN must be 4 to 6 digits." }

    val resolvedBranchCode = branchCode.trim().uppercase().ifBlank {
      KesFormatter.generateBranchCode(branchName)
    }

    val branch = BranchConfigEntity(
      branchId = UUID.randomUUID().toString(),
      businessName = businessName.trim(),
      businessType = businessType.trim().ifBlank { "Bar & Grill" },
      branchName = branchName.trim(),
      branchCode = resolvedBranchCode,
      location = location.trim(),
      phone = phone.trim(),
      tillOrPaybill = tillOrPaybill.trim(),
      kraPin = kraPin.trim().uppercase(),
      currency = "KES",
      createdAt = nowMillis
    )

    val manager = buildUserEntity(
      fullName = managerName.trim(),
      role = UserRole.MANAGER,
      pin = managerPin,
      permissions = TaskPermissions.defaultFor(UserRole.MANAGER),
      nowMillis = nowMillis
    )

    val extraStaff = mutableListOf<UserEntity>()
    if (defaultStaff != null) {
      if (defaultStaff.supervisorPin.isNotBlank()) {
        require(PinHasher.isValidPinFormat(defaultStaff.supervisorPin)) {
          "Supervisor PIN must be 4 to 6 digits."
        }
        extraStaff += buildUserEntity(
          fullName = defaultStaff.supervisorName.trim().ifBlank { "Floor Supervisor" },
          role = UserRole.SUPERVISOR,
          pin = defaultStaff.supervisorPin,
          permissions = TaskPermissions.defaultFor(UserRole.SUPERVISOR),
          nowMillis = nowMillis
        )
      }
      if (defaultStaff.waiterPin.isNotBlank()) {
        require(PinHasher.isValidPinFormat(defaultStaff.waiterPin)) {
          "Waiter PIN must be 4 to 6 digits."
        }
        extraStaff += buildUserEntity(
          fullName = defaultStaff.waiterName.trim().ifBlank { "Head Waiter" },
          role = UserRole.WAITER,
          pin = defaultStaff.waiterPin,
          permissions = TaskPermissions.defaultFor(UserRole.WAITER),
          nowMillis = nowMillis
        )
      }
      if (defaultStaff.chefPin.isNotBlank()) {
        require(PinHasher.isValidPinFormat(defaultStaff.chefPin)) {
          "Chef/Kitchen PIN must be 4 to 6 digits."
        }
        extraStaff += buildUserEntity(
          fullName = defaultStaff.chefName.trim().ifBlank { "Head Chef" },
          role = UserRole.CHEF_KITCHEN,
          pin = defaultStaff.chefPin,
          permissions = TaskPermissions.defaultFor(UserRole.CHEF_KITCHEN),
          nowMillis = nowMillis
        )
      }
    }

    db.withTransaction {
      branchDao.upsert(branch)
      userDao.upsert(manager)
      enqueueSync(SyncEntityType.BRANCH_SUMMARY, branch.branchId, "UPSERT", nowMillis)
      enqueueSync(SyncEntityType.USER, manager.id, "UPSERT", nowMillis)

      extraStaff.forEach { staff ->
        userDao.upsert(staff)
        enqueueSync(SyncEntityType.USER, staff.id, "UPSERT", nowMillis)
      }

      if (seedStarterCatalog) {
        val starters = SenaBarCatalogSeed.starterProducts(nowMillis)
        productDao.upsertAll(starters)
        starters.forEach { prod ->
          enqueueSync(SyncEntityType.PRODUCT, prod.id, "UPSERT", nowMillis)
        }
      }

      val staffCount = 1 + extraStaff.size
      appendAuditEntry(
        actionType = AuditActionType.BRANCH_SETUP,
        entityType = SyncEntityType.BRANCH_SUMMARY,
        entityId = branch.branchId,
        actorId = manager.id,
        actorName = manager.fullName,
        actorRole = UserRole.MANAGER.displayName,
        summary = "Venue '${branch.businessName} - ${branch.branchName}' (${branch.businessType}) initialized",
        details = "Code: ${branch.branchCode} | Currency: KES | Starter Bar & Restaurant Menu: ${if (seedStarterCatalog) "Included" else "Blank"} | Staff created: $staffCount",
        reason = "Initial SENA-BAR v1.2 setup",
        nowMillis = nowMillis
      )
    }

    return manager.toAuthenticatedUser()
  }

  suspend fun authenticateWithPin(
    userId: String,
    pin: String,
    nowMillis: Long = System.currentTimeMillis()
  ): AuthenticatedUser? {
    val entity = userDao.getById(userId) ?: return null
    if (!entity.isActive) return null
    val roleLabel = UserRole.fromString(entity.role).displayName

    return if (PinHasher.verifyPin(pin, entity.pinHash)) {
      db.withTransaction {
        appendAuditEntry(
          actionType = AuditActionType.USER_LOGIN,
          entityType = SyncEntityType.USER,
          entityId = entity.id,
          actorId = entity.id,
          actorName = entity.fullName,
          actorRole = roleLabel,
          summary = "${entity.fullName} signed in ($roleLabel)",
          details = "POS terminal session started via PIN",
          reason = "",
          nowMillis = nowMillis
        )
      }
      entity.toAuthenticatedUser()
    } else {
      db.withTransaction {
        appendAuditEntry(
          actionType = AuditActionType.LOGIN_FAILED,
          entityType = SyncEntityType.USER,
          entityId = entity.id,
          actorId = entity.id,
          actorName = entity.fullName,
          actorRole = roleLabel,
          summary = "Failed PIN login attempt for ${entity.fullName}",
          details = "Incorrect PIN entered at SENA-BAR lock screen",
          reason = "",
          nowMillis = nowMillis
        )
      }
      null
    }
  }

  suspend fun recordLoginLockout(
    userId: String?,
    failedAttempts: Int,
    lockSeconds: Long,
    nowMillis: Long = System.currentTimeMillis()
  ) {
    val user = userId?.let { userDao.getById(it) }
    db.withTransaction {
      appendAuditEntry(
        actionType = AuditActionType.LOGIN_LOCKED_OUT,
        entityType = SyncEntityType.USER,
        entityId = user?.id ?: "TERMINAL",
        actorId = user?.id ?: "TERMINAL",
        actorName = user?.fullName ?: "Unknown Staff",
        actorRole = user?.let { UserRole.fromString(it.role).displayName } ?: "Locked Terminal",
        summary = "PIN terminal locked for ${lockSeconds}s after $failedAttempts failed attempts",
        details = "Exponential backoff lockout triggered on shared counter terminal",
        reason = "Security lockout",
        nowMillis = nowMillis
      )
    }
  }

  /**
   * Verifies a Supervisor or Manager PIN override for a Waiter-initiated void/refund or discount
   * and permanently records either OVERRIDE_APPROVED or OVERRIDE_DENIED in the audit hash chain.
   */
  suspend fun verifySupervisorOrManagerOverride(
    actor: AuthenticatedUser,
    approverPin: String,
    permission: Permission,
    reason: String,
    nowMillis: Long = System.currentTimeMillis()
  ): OverrideApproval? {
    val candidates = userDao.getActiveOverrideApprovers().map { it.toPinCandidate() }
    val approval = AuthorizationGuard.verifyOverridePin(
      pin = approverPin,
      permission = permission,
      candidates = candidates,
      reason = reason,
      nowMillis = nowMillis
    )

    db.withTransaction {
      if (approval != null) {
        appendAuditEntry(
          actionType = AuditActionType.OVERRIDE_APPROVED,
          entityType = "SecurityOverride",
          entityId = approval.approverId,
          actorId = approval.approverId,
          actorName = approval.approverName,
          actorRole = approval.approverRole.displayName,
          summary = "${approval.approverRole.displayName} ${approval.approverName} approved '${permission.label}' for ${actor.fullName}",
          details = "Requested by: ${actor.fullName} (${actor.role.displayName})",
          reason = reason.trim(),
          nowMillis = nowMillis
        )
      } else {
        appendAuditEntry(
          actionType = AuditActionType.OVERRIDE_DENIED,
          entityType = "SecurityOverride",
          entityId = actor.id,
          actorId = actor.id,
          actorName = actor.fullName,
          actorRole = actor.role.displayName,
          summary = "PIN override denied for '${permission.label}' requested by ${actor.fullName}",
          details = "Invalid or unauthorized Supervisor/Manager PIN supplied",
          reason = reason.trim(),
          nowMillis = nowMillis
        )
      }
    }
    return approval
  }

  // ==================== ORDERS, CHECKOUT & IMMUTABLE VOIDS ====================

  suspend fun completeSale(
    actor: AuthenticatedUser,
    cartLines: List<CartLineInput>,
    paymentMethod: String,
    tableOrTab: String = "Bar Counter",
    orderNotes: String = "",
    paymentRef: String = "",
    splitPaymentDetails: String = "",
    customerName: String = "",
    customerPhone: String = "",
    discountKes: Double = 0.0,
    amountPaidKes: Double? = null,
    discountOverride: OverrideApproval? = null,
    nowMillis: Long = System.currentTimeMillis()
  ): SaleWithItems {
    enforceAndAuditPermission(actor, Permission.TAKE_ORDERS, nowMillis)
    enforceAndAuditPermission(actor, Permission.PROCESS_PAYMENT, nowMillis)
    if (discountKes > 0.0) {
      enforceAndAuditPermissionOrOverride(actor, Permission.APPLY_DISCOUNT, discountOverride, nowMillis)
    }
    require(cartLines.isNotEmpty()) { "Order ticket cannot be empty." }
    require(discountKes >= 0.0) { "Discount cannot be negative." }

    val branch = branchDao.getBranch() ?: error("Venue branch is not configured.")
    val dateKey = KesFormatter.todayDateKey(nowMillis)
    val cleanTable = tableOrTab.trim().ifBlank { "Bar Counter" }

    return db.withTransaction {
      val saleId = UUID.randomUUID().toString()
      val nextSeq = saleDao.countSalesForDate(dateKey) + 1
      val receiptNo = KesFormatter.generateReceiptNumber(
        branch.branchCode.ifBlank { branch.branchName },
        nextSeq,
        nowMillis
      )

      val resolvedItems = mutableListOf<SaleItemEntity>()
      val stockMovements = mutableListOf<StockMovementEntity>()
      val updatedProducts = mutableListOf<ProductEntity>()
      var subtotal = 0.0
      var hasKitchenItems = false

      for (line in cartLines) {
        require(line.quantity > 0.0) { "Quantity must be greater than zero." }
        val product = productDao.getById(line.productId)
          ?: error("Menu item not found: ${line.productId}")
        require(product.isActive) { "${product.name} is archived and cannot be ordered." }
        require(product.isAvailable) {
          "${product.name} is currently 86'd / Out of Stock in ${ProductStation.displayLabel(product.station)}."
        }
        require(product.stockQty >= line.quantity) {
          "Insufficient stock for ${product.name}. Available: ${KesFormatter.formatQty(product.stockQty)} ${product.unit}."
        }

        if (product.station.equals(ProductStation.KITCHEN, ignoreCase = true)) {
          hasKitchenItems = true
        }

        val lineTotal = product.sellingPriceKes * line.quantity
        subtotal += lineTotal

        resolvedItems += SaleItemEntity(
          id = UUID.randomUUID().toString(),
          saleId = saleId,
          productId = product.id,
          productName = product.name,
          station = product.station,
          unit = product.unit,
          quantity = line.quantity,
          unitPriceKes = product.sellingPriceKes,
          buyingPriceSnapshotKes = product.buyingPriceKes,
          lineTotalKes = lineTotal
        )

        val newStock = product.stockQty - line.quantity
        updatedProducts += product.copy(stockQty = newStock, updatedAt = nowMillis)
        stockMovements += StockMovementEntity(
          id = UUID.randomUUID().toString(),
          createdAt = nowMillis,
          productId = product.id,
          productName = product.name,
          type = StockMovementType.SALE_OUT,
          qtyDelta = -line.quantity,
          stockBefore = product.stockQty,
          stockAfter = newStock,
          unitCostKes = product.buyingPriceKes,
          note = "Order $receiptNo ($cleanTable)",
          actorId = actor.id,
          actorName = actor.fullName
        )
      }

      require(discountKes <= subtotal) { "Discount cannot exceed subtotal." }
      val totalKes = subtotal - discountKes
      val paidKes = amountPaidKes ?: totalKes
      val balanceDue = if (paidKes + 0.01 < totalKes) {
        (totalKes - paidKes).coerceAtLeast(0.0)
      } else {
        0.0
      }

      val initialKitchenStatus = if (hasKitchenItems) KitchenStatus.PENDING else KitchenStatus.NONE
      val overrideLabel = discountOverride?.let { "${it.approverName} (${it.approverRole.displayName})" }

      val sale = SaleEntity(
        id = saleId,
        receiptNo = receiptNo,
        dateKey = dateKey,
        createdAt = nowMillis,
        waiterId = actor.id,
        waiterName = actor.fullName,
        tableOrTab = cleanTable,
        orderNotes = orderNotes.trim(),
        kitchenStatus = initialKitchenStatus,
        kitchenUpdatedAt = if (hasKitchenItems) nowMillis else null,
        kitchenUpdatedByName = if (hasKitchenItems) actor.fullName else null,
        paymentMethod = paymentMethod,
        paymentRef = paymentRef.trim(),
        splitPaymentDetails = splitPaymentDetails.trim(),
        customerName = customerName.trim(),
        customerPhone = customerPhone.trim(),
        subtotalKes = subtotal,
        discountKes = discountKes,
        totalKes = totalKes,
        amountPaidKes = paidKes,
        balanceDueKes = balanceDue,
        overrideApprovedBy = overrideLabel,
        status = SaleStatus.COMPLETED
      )

      saleDao.insertSale(sale)
      saleDao.insertSaleItems(resolvedItems)
      updatedProducts.forEach { productDao.update(it) }
      stockMovements.forEach { stockMovementDao.insert(it) }

      enqueueSync(SyncEntityType.SALE, sale.id, "APPEND", nowMillis)
      resolvedItems.forEach { enqueueSync(SyncEntityType.SALE_ITEM, it.id, "APPEND", nowMillis) }
      stockMovements.forEach { enqueueSync(SyncEntityType.STOCK_MOVEMENT, it.id, "APPEND", nowMillis) }
      updatedProducts.forEach { enqueueSync(SyncEntityType.PRODUCT, it.id, "UPSERT", nowMillis) }

      val itemsSummary = resolvedItems.joinToString(", ") {
        "${KesFormatter.formatQty(it.quantity)}x ${it.productName} [${it.station}]"
      }
      val orderDetail = buildString {
        append("Table/Tab: $cleanTable | Payment: ${PaymentMethod.displayLabel(paymentMethod)}")
        if (paymentRef.isNotBlank()) append(" (Ref: ${paymentRef.trim()})")
        if (splitPaymentDetails.isNotBlank()) append(" [Split: ${splitPaymentDetails.trim()}]")
        if (hasKitchenItems) append(" | Sent to Kitchen (PENDING)")
        if (discountKes > 0.0) {
          append(" | Discount: ${KesFormatter.format(discountKes)}")
          if (overrideLabel != null) append(" approved by $overrideLabel")
        }
        if (orderNotes.isNotBlank()) append(" | Note: ${orderNotes.trim()}")
      }

      appendAuditEntry(
        actionType = AuditActionType.SALE_COMPLETED,
        entityType = SyncEntityType.SALE,
        entityId = sale.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Order $receiptNo ($cleanTable) completed for ${KesFormatter.format(totalKes)}",
        details = "$orderDetail | Items: $itemsSummary",
        reason = "",
        nowMillis = nowMillis
      )

      SaleWithItems(sale, resolvedItems)
    }
  }

  /**
   * Voids a sale IMMUTABLY: never deletes the sale, restores exact stock via compensating
   * SALE_VOID_RESTORE movements, and writes a permanent human-readable Audit Log record.
   * Supports direct Supervisor/Manager voids OR Waiter-initiated voids with PIN [overrideApproval].
   */
  suspend fun voidSale(
    actor: AuthenticatedUser,
    saleId: String,
    reason: String,
    overrideApproval: OverrideApproval? = null,
    nowMillis: Long = System.currentTimeMillis()
  ): SaleEntity {
    enforceAndAuditPermissionOrOverride(
      actor = actor,
      permission = Permission.APPROVE_VOID_OR_REFUND,
      overrideApproval = overrideApproval,
      nowMillis = nowMillis
    )
    require(reason.trim().length >= 3) { "A clear void reason is required." }

    val overrideLabel = overrideApproval?.let { "${it.approverName} (${it.approverRole.displayName})" }

    return db.withTransaction {
      val sale = saleDao.getSaleById(saleId) ?: error("Order not found.")
      require(sale.status == SaleStatus.COMPLETED) { "Order ${sale.receiptNo} is already voided." }

      val items = saleDao.getItemsForSale(saleId)
      val updatedCount = saleDao.markSaleVoided(
        saleId = saleId,
        voidedAt = nowMillis,
        voidedById = actor.id,
        voidedByName = actor.fullName,
        reason = reason.trim(),
        overrideApprovedBy = overrideLabel
      )
      require(updatedCount == 1) { "Unable to void order ${sale.receiptNo}." }

      val restoredDescriptions = mutableListOf<String>()
      for (item in items) {
        val product = productDao.getById(item.productId) ?: continue
        val restoredQty = product.stockQty + item.quantity
        productDao.update(product.copy(stockQty = restoredQty, updatedAt = nowMillis))

        val movement = StockMovementEntity(
          id = UUID.randomUUID().toString(),
          createdAt = nowMillis,
          productId = product.id,
          productName = product.name,
          type = StockMovementType.SALE_VOID_RESTORE,
          qtyDelta = item.quantity,
          stockBefore = product.stockQty,
          stockAfter = restoredQty,
          unitCostKes = item.buyingPriceSnapshotKes,
          note = "Restored from voided order ${sale.receiptNo}",
          actorId = actor.id,
          actorName = actor.fullName
        )
        stockMovementDao.insert(movement)
        enqueueSync(SyncEntityType.STOCK_MOVEMENT, movement.id, "APPEND", nowMillis)
        enqueueSync(SyncEntityType.PRODUCT, product.id, "UPSERT", nowMillis)
        restoredDescriptions += "${KesFormatter.formatQty(item.quantity)} ${item.unit} ${item.productName}"
      }

      enqueueSync(SyncEntityType.SALE, sale.id, "UPSERT", nowMillis)

      val overrideDetail = if (overrideLabel != null) " | PIN Override: $overrideLabel" else ""
      appendAuditEntry(
        actionType = AuditActionType.SALE_VOIDED,
        entityType = SyncEntityType.SALE,
        entityId = sale.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Order ${sale.receiptNo} (${sale.tableOrTab}) VOIDED (${KesFormatter.format(sale.totalKes)})",
        details = "Original Waiter: ${sale.waiterName} | Payment: ${PaymentMethod.displayLabel(sale.paymentMethod)}$overrideDetail | Stock restored: ${restoredDescriptions.joinToString(", ")}",
        reason = reason.trim(),
        nowMillis = nowMillis
      )

      saleDao.getSaleById(saleId)!!
    }
  }

  // ==================== KITCHEN DISPLAY SYSTEM (KDS) & CHEF 86 ====================

  /**
   * Transitions a kitchen order ticket along PENDING -> PREPARING (In Process Cooking)
   * -> READY (Approved for Pick Up) -> SERVED (Picked Up / Served).
   * Strictly restricted to logged-in CHEF_KITCHEN staff only; MANAGER, SUPERVISOR,
   * and WAITER are blocked with UnauthorizedActionException.
   */
  suspend fun updateKitchenOrderStatus(
    actor: AuthenticatedUser,
    saleId: String,
    newStatus: String,
    nowMillis: Long = System.currentTimeMillis()
  ): SaleEntity {
    enforceAndAuditPermission(actor, Permission.UPDATE_KITCHEN_STATUS, nowMillis)
    if (actor.role != UserRole.CHEF_KITCHEN) {
      logSecurityDenied(actor, Permission.UPDATE_KITCHEN_STATUS, nowMillis)
      throw UnauthorizedActionException(actor.fullName, actor.role, Permission.UPDATE_KITCHEN_STATUS)
    }
    val normalizedStatus = newStatus.trim().uppercase()
    require(normalizedStatus in KitchenStatus.ALL_TICKET_STATUSES) {
      "Invalid kitchen ticket status: $newStatus"
    }

    return db.withTransaction {
      val sale = saleDao.getSaleById(saleId) ?: error("Order not found.")
      require(sale.status == SaleStatus.COMPLETED) { "Cannot update kitchen status of a voided order." }
      require(sale.kitchenStatus != KitchenStatus.NONE) {
        "Order ${sale.receiptNo} contains no kitchen items."
      }

      val previousStatus = sale.kitchenStatus
      val updated = saleDao.updateKitchenStatus(
        saleId = saleId,
        kitchenStatus = normalizedStatus,
        updatedAt = nowMillis,
        updatedByName = actor.fullName
      )
      require(updated == 1) { "Failed to update kitchen status for ${sale.receiptNo}." }
      enqueueSync(SyncEntityType.SALE, sale.id, "UPSERT", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.KITCHEN_STATUS_CHANGED,
        entityType = SyncEntityType.SALE,
        entityId = sale.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Kitchen ticket ${sale.receiptNo} (${sale.tableOrTab}): $previousStatus -> $normalizedStatus",
        details = "Waiter: ${sale.waiterName} | Updated by ${actor.fullName} (${actor.role.displayName})",
        reason = "",
        nowMillis = nowMillis
      )

      saleDao.getSaleById(saleId)!!
    }
  }

  /**
   * Chef/Supervisor/Manager real-time Menu 86 toggle (mark food or drink out-of-stock / back in stock).
   */
  suspend fun toggleItemAvailability(
    actor: AuthenticatedUser,
    productId: String,
    isAvailable: Boolean,
    reason: String = "",
    nowMillis: Long = System.currentTimeMillis()
  ): ProductEntity {
    enforceAndAuditPermission(actor, Permission.TOGGLE_ITEM_AVAILABILITY, nowMillis)

    return db.withTransaction {
      val product = productDao.getById(productId) ?: error("Menu item not found.")
      val updated = product.copy(isAvailable = isAvailable, updatedAt = nowMillis)
      productDao.update(updated)
      enqueueSync(SyncEntityType.PRODUCT, updated.id, "UPSERT", nowMillis)

      val stateLabel = if (isAvailable) "AVAILABLE (Restored to Menu)" else "86'd (Out of Stock)"
      appendAuditEntry(
        actionType = AuditActionType.ITEM_AVAILABILITY_CHANGED,
        entityType = SyncEntityType.PRODUCT,
        entityId = product.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "${product.name} marked $stateLabel",
        details = "Station: ${ProductStation.displayLabel(product.station)} | Category: ${product.category}",
        reason = reason.trim(),
        nowMillis = nowMillis
      )

      updated
    }
  }

  // ==================== MENU, INVENTORY, STOCK & PRICING ====================

  suspend fun createProduct(
    actor: AuthenticatedUser,
    sku: String,
    name: String,
    category: String,
    station: String = SenaBarCatalogSeed.defaultStationForCategory(category),
    unit: String,
    buyingPriceKes: Double,
    sellingPriceKes: Double,
    initialStock: Double,
    lowStockThreshold: Double,
    nowMillis: Long = System.currentTimeMillis()
  ): ProductEntity {
    enforceAndAuditPermission(actor, Permission.MANAGE_MENU_ITEMS, nowMillis)
    require(name.isNotBlank()) { "Menu item name is required." }
    require(sellingPriceKes > 0.0) { "Selling price must be greater than KES 0." }
    require(buyingPriceKes >= 0.0) { "Cost price cannot be negative." }
    require(initialStock >= 0.0) { "Opening stock cannot be negative." }

    val cleanSku = sku.trim().ifBlank {
      "${name.uppercase().filter { it.isLetterOrDigit() }.take(4)}-${(100..999).random()}"
    }
    val cleanStation = if (station.equals(ProductStation.KITCHEN, ignoreCase = true)) {
      ProductStation.KITCHEN
    } else {
      ProductStation.BAR
    }

    val product = ProductEntity(
      id = UUID.randomUUID().toString(),
      sku = cleanSku,
      name = name.trim(),
      category = category.trim().ifBlank { SenaBarCatalogSeed.CAT_KENYAN_BEERS },
      station = cleanStation,
      unit = unit.trim().ifBlank { "500ml Bottle" },
      buyingPriceKes = buyingPriceKes,
      sellingPriceKes = sellingPriceKes,
      stockQty = initialStock,
      lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
      isAvailable = true,
      isActive = true,
      updatedAt = nowMillis
    )

    db.withTransaction {
      productDao.upsert(product)
      enqueueSync(SyncEntityType.PRODUCT, product.id, "UPSERT", nowMillis)

      if (initialStock > 0.0) {
        val movement = StockMovementEntity(
          id = UUID.randomUUID().toString(),
          createdAt = nowMillis,
          productId = product.id,
          productName = product.name,
          type = StockMovementType.STOCK_IN,
          qtyDelta = initialStock,
          stockBefore = 0.0,
          stockAfter = initialStock,
          unitCostKes = buyingPriceKes,
          note = "Opening stock",
          actorId = actor.id,
          actorName = actor.fullName
        )
        stockMovementDao.insert(movement)
        enqueueSync(SyncEntityType.STOCK_MOVEMENT, movement.id, "APPEND", nowMillis)
      }

      appendAuditEntry(
        actionType = AuditActionType.PRODUCT_CREATED,
        entityType = SyncEntityType.PRODUCT,
        entityId = product.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Added menu item: ${product.name} [${product.station}]",
        details = "SKU: ${product.sku} | Category: ${product.category} | Selling: ${KesFormatter.format(sellingPriceKes)}/${product.unit} | Opening stock: ${KesFormatter.formatQty(initialStock)}",
        reason = "",
        nowMillis = nowMillis
      )
    }

    return product
  }

  suspend fun updateProductDetails(
    actor: AuthenticatedUser,
    productId: String,
    name: String,
    category: String,
    station: String,
    unit: String,
    lowStockThreshold: Double,
    isActive: Boolean,
    nowMillis: Long = System.currentTimeMillis()
  ): ProductEntity {
    enforceAndAuditPermission(actor, Permission.MANAGE_MENU_ITEMS, nowMillis)
    require(name.isNotBlank()) { "Menu item name is required." }

    val cleanStation = if (station.equals(ProductStation.KITCHEN, ignoreCase = true)) {
      ProductStation.KITCHEN
    } else {
      ProductStation.BAR
    }

    return db.withTransaction {
      val existing = productDao.getById(productId) ?: error("Menu item not found.")
      val updated = existing.copy(
        name = name.trim(),
        category = category.trim().ifBlank { existing.category },
        station = cleanStation,
        unit = unit.trim().ifBlank { existing.unit },
        lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
        isActive = isActive,
        updatedAt = nowMillis
      )
      productDao.update(updated)
      enqueueSync(SyncEntityType.PRODUCT, updated.id, "UPSERT", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.PRODUCT_UPDATED,
        entityType = SyncEntityType.PRODUCT,
        entityId = updated.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Updated menu item: ${updated.name} [${updated.station}]",
        details = "Category: ${updated.category} | Unit: ${updated.unit} | Low-Stock Alert: ${KesFormatter.formatQty(updated.lowStockThreshold)} | Active: $isActive",
        reason = "",
        nowMillis = nowMillis
      )
      updated
    }
  }

  suspend fun addStock(
    actor: AuthenticatedUser,
    productId: String,
    quantityAdded: Double,
    unitCostKes: Double? = null,
    supplierOrNote: String = "",
    nowMillis: Long = System.currentTimeMillis()
  ): ProductEntity {
    enforceAndAuditPermission(actor, Permission.RECEIVE_AND_ADJUST_STOCK, nowMillis)
    require(quantityAdded > 0.0) { "Stock quantity added must be greater than zero." }

    return db.withTransaction {
      val product = productDao.getById(productId) ?: error("Menu item not found.")
      val newStock = product.stockQty + quantityAdded
      val effectiveCost = if (AuthorizationGuard.hasPermission(actor, Permission.VIEW_COST_PRICES)) {
        unitCostKes?.takeIf { it > 0.0 } ?: product.buyingPriceKes
      } else {
        product.buyingPriceKes
      }
      val updated = product.copy(
        stockQty = newStock,
        buyingPriceKes = effectiveCost,
        isAvailable = true,
        updatedAt = nowMillis
      )
      productDao.update(updated)

      val movement = StockMovementEntity(
        id = UUID.randomUUID().toString(),
        createdAt = nowMillis,
        productId = product.id,
        productName = product.name,
        type = StockMovementType.STOCK_IN,
        qtyDelta = quantityAdded,
        stockBefore = product.stockQty,
        stockAfter = newStock,
        unitCostKes = effectiveCost,
        note = supplierOrNote.trim().ifBlank { "Stock delivery received" },
        actorId = actor.id,
        actorName = actor.fullName
      )
      stockMovementDao.insert(movement)

      enqueueSync(SyncEntityType.PRODUCT, updated.id, "UPSERT", nowMillis)
      enqueueSync(SyncEntityType.STOCK_MOVEMENT, movement.id, "APPEND", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.STOCK_ADDED,
        entityType = SyncEntityType.PRODUCT,
        entityId = product.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Added ${KesFormatter.formatQty(quantityAdded)} ${product.unit} to ${product.name}",
        details = "Stock: ${KesFormatter.formatQty(product.stockQty)} -> ${KesFormatter.formatQty(newStock)} ${product.unit}",
        reason = supplierOrNote.trim(),
        nowMillis = nowMillis
      )

      updated
    }
  }

  suspend fun recordStockAdjustment(
    actor: AuthenticatedUser,
    productId: String,
    newStockQty: Double,
    type: String, // DAMAGE_ADJUSTMENT or STOCK_TAKE
    reason: String,
    nowMillis: Long = System.currentTimeMillis()
  ): ProductEntity {
    enforceAndAuditPermission(actor, Permission.RECEIVE_AND_ADJUST_STOCK, nowMillis)
    require(newStockQty >= 0.0) { "Stock cannot be negative." }
    require(reason.trim().length >= 3) { "Please enter a reason for stock adjustment." }

    return db.withTransaction {
      val product = productDao.getById(productId) ?: error("Menu item not found.")
      val delta = newStockQty - product.stockQty
      val updated = product.copy(stockQty = newStockQty, updatedAt = nowMillis)
      productDao.update(updated)

      val movement = StockMovementEntity(
        id = UUID.randomUUID().toString(),
        createdAt = nowMillis,
        productId = product.id,
        productName = product.name,
        type = type,
        qtyDelta = delta,
        stockBefore = product.stockQty,
        stockAfter = newStockQty,
        unitCostKes = product.buyingPriceKes,
        note = reason.trim(),
        actorId = actor.id,
        actorName = actor.fullName
      )
      stockMovementDao.insert(movement)
      enqueueSync(SyncEntityType.PRODUCT, updated.id, "UPSERT", nowMillis)
      enqueueSync(SyncEntityType.STOCK_MOVEMENT, movement.id, "APPEND", nowMillis)

      val sign = if (delta >= 0) "+" else ""
      appendAuditEntry(
        actionType = AuditActionType.STOCK_ADJUSTED,
        entityType = SyncEntityType.PRODUCT,
        entityId = product.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Stock adjusted for ${product.name} ($sign${KesFormatter.formatQty(delta)} ${product.unit})",
        details = "Stock: ${KesFormatter.formatQty(product.stockQty)} -> ${KesFormatter.formatQty(newStockQty)} ${product.unit} | Type: $type",
        reason = reason.trim(),
        nowMillis = nowMillis
      )
      updated
    }
  }

  suspend fun adjustPrice(
    actor: AuthenticatedUser,
    productId: String,
    newSellingPriceKes: Double,
    newBuyingPriceKes: Double? = null,
    reason: String,
    nowMillis: Long = System.currentTimeMillis()
  ): ProductEntity {
    enforceAndAuditPermission(actor, Permission.ADJUST_PRICES, nowMillis)
    require(newSellingPriceKes > 0.0) { "New selling price must be greater than KES 0." }
    require(reason.trim().length >= 3) { "A reason is required for every price adjustment." }

    return db.withTransaction {
      val product = productDao.getById(productId) ?: error("Menu item not found.")
      val effectiveBuying = newBuyingPriceKes?.takeIf { it >= 0.0 } ?: product.buyingPriceKes
      val updated = product.copy(
        sellingPriceKes = newSellingPriceKes,
        buyingPriceKes = effectiveBuying,
        updatedAt = nowMillis
      )
      productDao.update(updated)

      val priceChange = PriceHistoryEntity(
        id = UUID.randomUUID().toString(),
        createdAt = nowMillis,
        productId = product.id,
        productName = product.name,
        oldBuyingKes = product.buyingPriceKes,
        newBuyingKes = effectiveBuying,
        oldSellingKes = product.sellingPriceKes,
        newSellingKes = newSellingPriceKes,
        reason = reason.trim(),
        actorId = actor.id,
        actorName = actor.fullName
      )
      priceHistoryDao.insert(priceChange)

      enqueueSync(SyncEntityType.PRODUCT, updated.id, "UPSERT", nowMillis)
      enqueueSync(SyncEntityType.PRICE_HISTORY, priceChange.id, "APPEND", nowMillis)

      val detailsText = buildString {
        append("Selling Price: ${KesFormatter.format(product.sellingPriceKes)} -> ${KesFormatter.format(newSellingPriceKes)}")
        if (effectiveBuying != product.buyingPriceKes) {
          append(" | Cost Price: ${KesFormatter.format(product.buyingPriceKes)} -> ${KesFormatter.format(effectiveBuying)}")
        }
      }

      appendAuditEntry(
        actionType = AuditActionType.PRICE_ADJUSTED,
        entityType = SyncEntityType.PRODUCT,
        entityId = product.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Price updated for ${product.name}",
        details = detailsText,
        reason = reason.trim(),
        nowMillis = nowMillis
      )
      updated
    }
  }

  // ==================== TAB SETTLEMENTS & PETTY CASH EXPENSES ====================

  suspend fun recordTabPayment(
    actor: AuthenticatedUser,
    saleId: String,
    amountKes: Double,
    paymentMethod: String,
    paymentRef: String = "",
    note: String = "",
    nowMillis: Long = System.currentTimeMillis()
  ) {
    enforceAndAuditPermission(actor, Permission.PROCESS_PAYMENT, nowMillis)
    require(amountKes > 0.0) { "Payment amount must be greater than KES 0." }

    db.withTransaction {
      val sale = saleDao.getSaleById(saleId) ?: error("Order not found.")
      require(sale.status == SaleStatus.COMPLETED) { "Cannot record payment on a voided order." }
      require(sale.balanceDueKes > 0.0) { "Order ${sale.receiptNo} has no open tab balance." }
      val applied = amountKes.coerceAtMost(sale.balanceDueKes)

      saleDao.applyTabPayment(saleId, applied)
      val payment = CreditPaymentEntity(
        id = UUID.randomUUID().toString(),
        saleId = sale.id,
        receiptNo = sale.receiptNo,
        customerName = sale.customerName.ifBlank { sale.tableOrTab },
        amountKes = applied,
        paymentMethod = paymentMethod,
        paymentRef = paymentRef.trim(),
        note = note.trim(),
        createdAt = nowMillis,
        actorId = actor.id,
        actorName = actor.fullName
      )
      creditPaymentDao.insert(payment)
      enqueueSync(SyncEntityType.SALE, sale.id, "UPSERT", nowMillis)

      val remaining = (sale.balanceDueKes - applied).coerceAtLeast(0.0)
      appendAuditEntry(
        actionType = AuditActionType.CREDIT_PAYMENT,
        entityType = SyncEntityType.SALE,
        entityId = sale.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Tab payment of ${KesFormatter.format(applied)} received for ${sale.receiptNo}",
        details = "Table/Tab: ${sale.tableOrTab} | Method: ${PaymentMethod.displayLabel(paymentMethod)} | Remaining balance: ${KesFormatter.format(remaining)}",
        reason = note.trim(),
        nowMillis = nowMillis
      )
    }
  }

  suspend fun recordExpense(
    actor: AuthenticatedUser,
    category: String,
    description: String,
    amountKes: Double,
    paymentMethod: String,
    nowMillis: Long = System.currentTimeMillis()
  ): ExpenseEntity {
    enforceAndAuditPermission(actor, Permission.RECORD_EXPENSE, nowMillis)
    require(description.isNotBlank()) { "Expense description is required." }
    require(amountKes > 0.0) { "Expense amount must be greater than KES 0." }

    val expense = ExpenseEntity(
      id = UUID.randomUUID().toString(),
      dateKey = KesFormatter.todayDateKey(nowMillis),
      createdAt = nowMillis,
      category = category.trim().ifBlank { "Bar & Kitchen Expense" },
      description = description.trim(),
      amountKes = amountKes,
      paymentMethod = paymentMethod,
      actorId = actor.id,
      actorName = actor.fullName,
      status = ExpenseStatus.RECORDED
    )

    db.withTransaction {
      expenseDao.insert(expense)
      enqueueSync(SyncEntityType.EXPENSE, expense.id, "APPEND", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.EXPENSE_RECORDED,
        entityType = SyncEntityType.EXPENSE,
        entityId = expense.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Expense recorded: ${expense.category} (${KesFormatter.format(amountKes)})",
        details = "${expense.description} | Paid via ${PaymentMethod.displayLabel(paymentMethod)}",
        reason = "",
        nowMillis = nowMillis
      )
    }
    return expense
  }

  suspend fun voidExpense(
    actor: AuthenticatedUser,
    expenseId: String,
    reason: String,
    nowMillis: Long = System.currentTimeMillis()
  ) {
    enforceAndAuditPermission(actor, Permission.MANAGE_BRANCH_AND_SYNC, nowMillis)
    require(reason.trim().length >= 3) { "A reason is required to void an expense." }

    db.withTransaction {
      val expense = expenseDao.getById(expenseId) ?: error("Expense not found.")
      require(expense.status == ExpenseStatus.RECORDED) { "Expense is already voided." }
      expenseDao.markVoided(expenseId, nowMillis, actor.fullName, reason.trim())
      enqueueSync(SyncEntityType.EXPENSE, expenseId, "UPSERT", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.EXPENSE_VOIDED,
        entityType = SyncEntityType.EXPENSE,
        entityId = expenseId,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Expense VOIDED: ${expense.description} (${KesFormatter.format(expense.amountKes)})",
        details = "Category: ${expense.category} | Originally recorded by ${expense.actorName}",
        reason = reason.trim(),
        nowMillis = nowMillis
      )
    }
  }

  // ==================== 4-ROLE USER MANAGEMENT (MANAGER ONLY) ====================

  suspend fun createUser(
    actor: AuthenticatedUser,
    fullName: String,
    role: UserRole,
    pin: String,
    permissions: TaskPermissions = TaskPermissions.defaultFor(role),
    nowMillis: Long = System.currentTimeMillis()
  ): UserEntity {
    enforceAndAuditTargetUserMutation(actor, null, role, nowMillis)
    require(fullName.isNotBlank()) { "Staff full name is required." }
    require(PinHasher.isValidPinFormat(pin)) { "PIN must be 4 to 6 digits." }

    val effectivePermissions = if (role == UserRole.MANAGER) {
      TaskPermissions.defaultFor(UserRole.MANAGER)
    } else {
      permissions
    }

    val entity = buildUserEntity(
      fullName = fullName.trim(),
      role = role,
      pin = pin,
      permissions = effectivePermissions,
      nowMillis = nowMillis
    )

    db.withTransaction {
      userDao.upsert(entity)
      enqueueSync(SyncEntityType.USER, entity.id, "UPSERT", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.USER_CREATED,
        entityType = SyncEntityType.USER,
        entityId = entity.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Created staff account: ${entity.fullName} (${role.displayName})",
        details = summarizePermissions(role, effectivePermissions),
        reason = "",
        nowMillis = nowMillis
      )
    }
    return entity
  }

  suspend fun updateUser(
    actor: AuthenticatedUser,
    userId: String,
    fullName: String,
    role: UserRole,
    permissions: TaskPermissions,
    isActive: Boolean,
    newPin: String? = null,
    nowMillis: Long = System.currentTimeMillis()
  ): UserEntity {
    require(fullName.isNotBlank()) { "Staff full name is required." }
    if (!newPin.isNullOrBlank()) {
      require(PinHasher.isValidPinFormat(newPin)) { "New PIN must be 4 to 6 digits." }
    }

    val existing = userDao.getById(userId) ?: error("User not found.")
    val previousRole = UserRole.fromString(existing.role)
    enforceAndAuditTargetUserMutation(actor, previousRole, role, nowMillis)

    return db.withTransaction {
      val wasActiveManager = previousRole == UserRole.MANAGER && existing.isActive
      val staysActiveManager = role == UserRole.MANAGER && isActive
      if (wasActiveManager && !staysActiveManager && userDao.countActiveManagers() <= 1) {
        error("At least one active Manager account must remain.")
      }

      val effectivePermissions = if (role == UserRole.MANAGER) {
        TaskPermissions.defaultFor(UserRole.MANAGER)
      } else {
        permissions
      }

      val updated = existing.copy(
        fullName = fullName.trim(),
        role = role.name,
        pinHash = if (!newPin.isNullOrBlank()) PinHasher.hashPin(newPin) else existing.pinHash,
        canReceiveStock = effectivePermissions.canReceiveStock,
        canAdjustPrices = effectivePermissions.canAdjustPrices,
        canVoidSales = effectivePermissions.canVoidSales,
        canApplyDiscounts = effectivePermissions.canApplyDiscounts,
        canManageMenu = effectivePermissions.canManageMenu,
        canRecordExpenses = effectivePermissions.canRecordExpenses,
        canToggleKitchenAvailability = effectivePermissions.canToggleKitchenAvailability,
        isActive = isActive,
        updatedAt = nowMillis
      )
      userDao.upsert(updated)
      enqueueSync(SyncEntityType.USER, updated.id, "UPSERT", nowMillis)

      val roleChanged = previousRole != role
      val statusNote = if (isActive) "Active" else "Deactivated"
      val pinNote = if (!newPin.isNullOrBlank()) " | PIN reset" else ""
      appendAuditEntry(
        actionType = if (roleChanged) AuditActionType.USER_ROLE_CHANGED else AuditActionType.USER_UPDATED,
        entityType = SyncEntityType.USER,
        entityId = updated.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = if (roleChanged) {
          "Changed role for ${updated.fullName}: ${previousRole.displayName} -> ${role.displayName} ($statusNote)"
        } else {
          "Updated staff account: ${updated.fullName} (${role.displayName}, $statusNote)"
        },
        details = "${summarizePermissions(role, effectivePermissions)}$pinNote",
        reason = "",
        nowMillis = nowMillis
      )
      updated
    }
  }

  // ==================== BRANCH & GOOGLE DRIVE / SHEETS SETTINGS ====================

  suspend fun updateBranchInfo(
    actor: AuthenticatedUser,
    businessName: String,
    businessType: String,
    branchName: String,
    branchCode: String,
    location: String,
    phone: String,
    tillOrPaybill: String,
    kraPin: String,
    customReceiptNote: String,
    nowMillis: Long = System.currentTimeMillis()
  ): BranchConfigEntity {
    enforceAndAuditPermission(actor, Permission.MANAGE_BRANCH_AND_SYNC, nowMillis)
    require(businessName.isNotBlank() && branchName.isNotBlank()) {
      "Business and branch name are required."
    }

    return db.withTransaction {
      val current = branchDao.getBranch() ?: error("Branch not configured.")
      val updated = current.copy(
        businessName = businessName.trim(),
        businessType = businessType.trim().ifBlank { current.businessType },
        branchName = branchName.trim(),
        branchCode = branchCode.trim().uppercase().ifBlank { KesFormatter.generateBranchCode(branchName) },
        location = location.trim(),
        phone = phone.trim(),
        tillOrPaybill = tillOrPaybill.trim(),
        kraPin = kraPin.trim().uppercase(),
        customReceiptNote = customReceiptNote.trim()
      )
      branchDao.upsert(updated)
      enqueueSync(SyncEntityType.BRANCH_SUMMARY, updated.branchId, "UPSERT", nowMillis)

      appendAuditEntry(
        actionType = AuditActionType.BRANCH_UPDATED,
        entityType = SyncEntityType.BRANCH_SUMMARY,
        entityId = updated.branchId,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Venue details updated (${updated.businessName} - ${updated.branchName})",
        details = "Type: ${updated.businessType} | Phone: ${updated.phone} | Till/Paybill: ${updated.tillOrPaybill}",
        reason = "",
        nowMillis = nowMillis
      )
      updated
    }
  }

  suspend fun updateGoogleSyncLink(
    actor: AuthenticatedUser,
    email: String,
    folderId: String,
    spreadsheetId: String,
    spreadsheetName: String,
    message: String,
    nowMillis: Long = System.currentTimeMillis()
  ) {
    enforceAndAuditPermission(actor, Permission.MANAGE_BRANCH_AND_SYNC, nowMillis)
    db.withTransaction {
      val current = branchDao.getBranch() ?: return@withTransaction
      branchDao.upsert(
        current.copy(
          googleAccountEmail = email,
          googleDriveFolderId = folderId,
          googleSpreadsheetId = spreadsheetId,
          googleSpreadsheetName = spreadsheetName,
          lastSyncMessage = message
        )
      )
      appendAuditEntry(
        actionType = AuditActionType.BRANCH_UPDATED,
        entityType = SyncEntityType.BRANCH_SUMMARY,
        entityId = current.branchId,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Google Sheets database linked ($spreadsheetName)",
        details = "Account: $email | Sheet ID: $spreadsheetId | Folder: SENA-BAR POS Backups/${current.branchName}",
        reason = "",
        nowMillis = nowMillis
      )
    }
  }

  suspend fun logSyncCompleted(
    actor: AuthenticatedUser,
    summary: String,
    details: String,
    nowMillis: Long = System.currentTimeMillis()
  ) {
    enforceAndAuditPermission(actor, Permission.MANAGE_BRANCH_AND_SYNC, nowMillis)
    val branchId = branchDao.getBranch()?.branchId ?: "SYNC"
    db.withTransaction {
      appendAuditEntry(
        actionType = AuditActionType.SYNC_COMPLETED,
        entityType = SyncEntityType.BRANCH_SUMMARY,
        entityId = branchId,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = summary,
        details = details,
        reason = "",
        nowMillis = nowMillis
      )
    }
  }

  suspend fun logCsvExported(
    actor: AuthenticatedUser,
    fileName: String,
    nowMillis: Long = System.currentTimeMillis()
  ) {
    enforceAndAuditPermission(actor, Permission.MANAGE_BRANCH_AND_SYNC, nowMillis)
    val branchId = branchDao.getBranch()?.branchId ?: "CSV"
    db.withTransaction {
      appendAuditEntry(
        actionType = AuditActionType.CSV_EXPORTED,
        entityType = SyncEntityType.BRANCH_SUMMARY,
        entityId = branchId,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Exported full branch CSV backup ($fileName)",
        details = "Exported menu, sales, stock movements, price history, expenses, and audit logs",
        reason = "",
        nowMillis = nowMillis
      )
    }
  }

  suspend fun verifyAuditLedgerIntegrity(actor: AuthenticatedUser): AuditHashChain.VerificationResult {
    enforceAndAuditPermission(actor, Permission.VIEW_AUDIT_TRAIL, System.currentTimeMillis())
    val allEntries = auditDao.getAllAscending()
    return AuditHashChain.verifyChain(allEntries)
  }

  // ==================== INTERNAL HELPERS ====================

  private fun buildUserEntity(
    fullName: String,
    role: UserRole,
    pin: String,
    permissions: TaskPermissions,
    nowMillis: Long
  ): UserEntity = UserEntity(
    id = UUID.randomUUID().toString(),
    fullName = fullName,
    role = role.name,
    pinHash = PinHasher.hashPin(pin),
    canReceiveStock = permissions.canReceiveStock,
    canAdjustPrices = permissions.canAdjustPrices,
    canVoidSales = permissions.canVoidSales,
    canApplyDiscounts = permissions.canApplyDiscounts,
    canManageMenu = permissions.canManageMenu,
    canRecordExpenses = permissions.canRecordExpenses,
    canToggleKitchenAvailability = permissions.canToggleKitchenAvailability,
    isActive = true,
    createdAt = nowMillis,
    updatedAt = nowMillis
  )

  private suspend fun enforceAndAuditPermission(
    actor: AuthenticatedUser,
    permission: Permission,
    nowMillis: Long
  ) {
    try {
      AuthorizationGuard.requirePermission(actor, permission)
    } catch (ex: UnauthorizedActionException) {
      logSecurityDenied(actor, permission, nowMillis)
      throw ex
    }
  }

  private suspend fun enforceAndAuditPermissionOrOverride(
    actor: AuthenticatedUser,
    permission: Permission,
    overrideApproval: OverrideApproval?,
    nowMillis: Long
  ) {
    try {
      AuthorizationGuard.requirePermissionOrOverride(actor, permission, overrideApproval)
    } catch (ex: UnauthorizedActionException) {
      logSecurityDenied(actor, permission, nowMillis)
      throw ex
    }
  }

  private suspend fun enforceAndAuditTargetUserMutation(
    actor: AuthenticatedUser,
    targetCurrentRole: UserRole?,
    targetNewRole: UserRole,
    nowMillis: Long
  ) {
    try {
      AuthorizationGuard.requireCanModifyTargetUser(actor, targetCurrentRole, targetNewRole)
    } catch (ex: UnauthorizedActionException) {
      logSecurityDenied(actor, Permission.MANAGE_USERS, nowMillis)
      throw ex
    }
  }

  private suspend fun logSecurityDenied(
    actor: AuthenticatedUser,
    permission: Permission,
    nowMillis: Long
  ) {
    db.withTransaction {
      appendAuditEntry(
        actionType = AuditActionType.SECURITY_DENIED,
        entityType = "Security",
        entityId = actor.id,
        actorId = actor.id,
        actorName = actor.fullName,
        actorRole = actor.role.displayName,
        summary = "Blocked unauthorized action: ${permission.label}",
        details = "${actor.fullName} (${actor.role.displayName}) attempted restricted action '${permission.label}'",
        reason = "Enforced by SENA-BAR 4-role RBAC policy",
        nowMillis = nowMillis
      )
    }
  }

  private suspend fun appendAuditEntry(
    actionType: String,
    entityType: String,
    entityId: String,
    actorId: String,
    actorName: String,
    actorRole: String,
    summary: String,
    details: String,
    reason: String,
    nowMillis: Long
  ) {
    val latest = auditDao.getLatest()
    val seqNo = (latest?.seqNo ?: 0L) + 1L
    val prevHash = latest?.entryHash ?: AuditHashChain.GENESIS_HASH
    val entryHash = AuditHashChain.computeHash(
      seqNo = seqNo,
      createdAt = nowMillis,
      actionType = actionType,
      entityType = entityType,
      entityId = entityId,
      actorId = actorId,
      actorName = actorName,
      actorRole = actorRole,
      summary = summary,
      details = details,
      reason = reason,
      prevHash = prevHash
    )
    val entry = AuditTrailEntity(
      id = UUID.randomUUID().toString(),
      seqNo = seqNo,
      createdAt = nowMillis,
      actionType = actionType,
      entityType = entityType,
      entityId = entityId,
      actorId = actorId,
      actorName = actorName,
      actorRole = actorRole,
      summary = summary,
      details = details,
      reason = reason,
      deviceId = deviceId,
      prevHash = prevHash,
      entryHash = entryHash
    )
    auditDao.insert(entry)
    enqueueSync(SyncEntityType.AUDIT_LOG, entry.id, "APPEND", nowMillis)
  }

  private suspend fun enqueueSync(
    entityType: String,
    entityId: String,
    operation: String,
    nowMillis: Long
  ) {
    syncQueueDao.enqueue(
      SyncQueueEntity(
        entityType = entityType,
        entityId = entityId,
        operation = operation,
        createdAt = nowMillis
      )
    )
  }

  private fun summarizePermissions(role: UserRole, p: TaskPermissions): String = when (role) {
    UserRole.MANAGER -> "Full Access (POS, Read-Only KDS, Pricing/Cost, Profit Reports, Users, Audit & Google Sync)"
    UserRole.CHEF_KITCHEN -> "Kitchen Display System Exclusive (In Process Cooking / Pick-Up Approval & Menu 86)"
    UserRole.WAITER -> "Front-of-House POS Orders, Table/Tab Service, Read-Only KDS Ready Alerts & Own Shift Sales"
    UserRole.SUPERVISOR -> {
      val allowed = buildList {
        add("POS & Read-Only KDS")
        add("Shift Reports & Audit Trail")
        if (p.canVoidSales) add("Void Approvals/PIN Overrides")
        if (p.canApplyDiscounts) add("Shift Discounts")
        if (p.canReceiveStock) add("Receive Stock")
        if (p.canManageMenu) add("Manage Menu")
        if (p.canRecordExpenses) add("Expenses")
      }
      "Permitted: ${allowed.joinToString(", ")}"
    }
  }
}
