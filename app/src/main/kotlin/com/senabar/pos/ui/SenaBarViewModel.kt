package com.senabar.pos.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.senabar.pos.SenaBarPosApp
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.LockoutState
import com.senabar.pos.core.security.OverrideApproval
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.TaskPermissions
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.AuditHashChain
import com.senabar.pos.data.local.entity.AuditTrailEntity
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.data.local.entity.ExpenseEntity
import com.senabar.pos.data.local.entity.PriceHistoryEntity
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.SaleEntity
import com.senabar.pos.data.local.entity.StockMovementEntity
import com.senabar.pos.data.local.entity.UserEntity
import com.senabar.pos.data.sync.GoogleAuthResult
import com.senabar.pos.data.sync.SyncWorker
import com.senabar.pos.domain.repository.CartLineInput
import com.senabar.pos.domain.repository.DefaultStaffSetup
import com.senabar.pos.domain.repository.KitchenOrderTicket
import com.senabar.pos.domain.usecase.DailySalesReport
import com.senabar.pos.domain.usecase.ManagerAnalyticsReport
import com.senabar.pos.domain.usecase.ShiftOperationsReport
import com.senabar.pos.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class CartItem(
  val product: ProductEntity,
  val quantity: Double
) {
  val lineTotalKes: Double get() = product.sellingPriceKes * quantity
}

enum class PendingGoogleAction {
  CREATE_BRANCH_SHEET,
  SYNC_NOW,
  LINK_EXISTING_SHEET
}

class SenaBarViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as SenaBarPosApp
  private val repo = app.repository
  private val reports = app.reportsEngine
  private val session = app.sessionManager
  private val themePrefs = ThemePreferences(application)

  val isDarkTheme: StateFlow<Boolean> = themePrefs.isDarkMode
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val branch: StateFlow<BranchConfigEntity?> = repo.observeBranch()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val _branchLoaded = MutableStateFlow(false)
  val branchLoaded: StateFlow<Boolean> = _branchLoaded.asStateFlow()

  val currentUser: StateFlow<AuthenticatedUser?> = session.currentUser
  val lockoutState: StateFlow<LockoutState> = session.lockoutState

  val activeUsers: StateFlow<List<UserEntity>> = repo.observeActiveUsers()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val allUsers: StateFlow<List<UserEntity>> = repo.observeAllUsers()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val activeProducts: StateFlow<List<ProductEntity>> = repo.observeActiveProducts()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val allSales: StateFlow<List<SaleEntity>> = repo.observeAllSales()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val kitchenOrders: StateFlow<List<KitchenOrderTicket>> = repo.observeKitchenOrders()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val openTabs: StateFlow<List<SaleEntity>> = repo.observeOpenTabs()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val expenses: StateFlow<List<ExpenseEntity>> = repo.observeExpenses()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val auditTrail: StateFlow<List<AuditTrailEntity>> = repo.observeAuditTrail()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val pendingSyncCount: StateFlow<Int> = repo.observePendingSyncCount()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

  private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
  val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

  private val _activeReceipt = MutableStateFlow<ReceiptFormatter.ReceiptData?>(null)
  val activeReceipt: StateFlow<ReceiptFormatter.ReceiptData?> = _activeReceipt.asStateFlow()

  private val _dailyReport = MutableStateFlow<DailySalesReport?>(null)
  val dailyReport: StateFlow<DailySalesReport?> = _dailyReport.asStateFlow()

  private val _shiftReport = MutableStateFlow<ShiftOperationsReport?>(null)
  val shiftReport: StateFlow<ShiftOperationsReport?> = _shiftReport.asStateFlow()

  private val _managerReport = MutableStateFlow<ManagerAnalyticsReport?>(null)
  val managerReport: StateFlow<ManagerAnalyticsReport?> = _managerReport.asStateFlow()

  private val _ledgerCheck = MutableStateFlow<AuditHashChain.VerificationResult?>(null)
  val ledgerCheck: StateFlow<AuditHashChain.VerificationResult?> = _ledgerCheck.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _isSyncing = MutableStateFlow(false)
  val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

  private val _googleConsentIntent = MutableStateFlow<PendingIntent?>(null)
  val googleConsentIntent: StateFlow<PendingIntent?> = _googleConsentIntent.asStateFlow()

  private var pendingGoogleAction: PendingGoogleAction? = null
  private var pendingLinkSheetId: String = ""

  init {
    viewModelScope.launch {
      repo.getBranch()
      _branchLoaded.value = true
    }
  }

  fun toggleTheme() {
    val next = !isDarkTheme.value
    viewModelScope.launch {
      themePrefs.setDarkMode(next)
    }
  }

  fun clearMessage() {
    _statusMessage.value = null
  }

  fun showMessage(msg: String) {
    _statusMessage.value = msg
  }

  fun clearReceipt() {
    _activeReceipt.value = null
  }

  fun touchActivity() {
    session.touchActivity()
  }

  fun checkInactivityTimeout(): Boolean = session.enforceInactivityTimeout()

  // ==================== ONBOARDING & AUTH ====================

  fun completeBranchSetup(
    businessName: String,
    businessType: String,
    branchName: String,
    branchCode: String,
    location: String,
    phone: String,
    tillOrPaybill: String,
    kraPin: String,
    managerName: String,
    managerPin: String,
    seedStarterCatalog: Boolean,
    defaultStaff: DefaultStaffSetup?
  ) {
    viewModelScope.launch {
      runCatching {
        val manager = repo.setupBranchAndInitialManager(
          businessName = businessName,
          businessType = businessType,
          branchName = branchName,
          branchCode = branchCode,
          location = location,
          phone = phone,
          tillOrPaybill = tillOrPaybill,
          kraPin = kraPin,
          managerName = managerName,
          managerPin = managerPin,
          seedStarterCatalog = seedStarterCatalog,
          defaultStaff = defaultStaff
        )
        session.signIn(manager)
        refreshReports()
      }.onSuccess {
        _statusMessage.value = "SENA-BAR v1.2 configured! Welcome, $managerName."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to save venue setup."
      }
    }
  }

  fun loginWithPin(userId: String, pin: String, onResult: (Boolean, String?) -> Unit) {
    if (session.isLoginLocked()) {
      val secs = session.remainingLockoutSeconds()
      onResult(false, "Terminal locked for ${secs}s due to repeated failed PIN attempts.")
      return
    }
    viewModelScope.launch {
      val user = repo.authenticateWithPin(userId, pin)
      if (user != null) {
        session.signIn(user)
        _cart.value = emptyList()
        refreshReports()
        onResult(true, null)
      } else {
        val state = session.recordFailedLoginAttempt()
        val remainingSecs = state.remainingLockSeconds()
        if (remainingSecs > 0) {
          runCatching { repo.recordLoginLockout(userId, state.failedAttempts, remainingSecs) }
          onResult(false, "Too many failed attempts. Locked for ${remainingSecs}s.")
        } else {
          val left = (state.maxAttemptsBeforeLockout - state.failedAttempts).coerceAtLeast(0)
          onResult(false, "Incorrect PIN ($left attempts left before lockout). Logged in Audit Trail.")
        }
      }
    }
  }

  fun lockSession() {
    _cart.value = emptyList()
    _dailyReport.value = null
    _shiftReport.value = null
    _managerReport.value = null
    _ledgerCheck.value = null
    session.lockSession()
  }

  // ==================== CART & BAR/RESTAURANT CHECKOUT ====================

  fun addToCart(product: ProductEntity, delta: Double = 1.0) {
    session.touchActivity()
    _cart.update { current ->
      val existing = current.find { it.product.id == product.id }
      if (existing == null) {
        if (!product.isAvailable) {
          _statusMessage.value = "${product.name} is currently 86'd / unavailable from Kitchen."
          return@update current
        }
        if (product.stockQty <= 0.0) {
          _statusMessage.value = "${product.name} is out of stock."
          return@update current
        }
        current + CartItem(product, delta.coerceAtMost(product.stockQty))
      } else {
        val nextQty = existing.quantity + delta
        when {
          nextQty <= 0.0 -> current.filterNot { it.product.id == product.id }
          nextQty > product.stockQty -> {
            _statusMessage.value = "Only ${KesFormatter.formatQty(product.stockQty)} ${product.unit} available."
            current
          }
          else -> current.map { if (it.product.id == product.id) it.copy(quantity = nextQty) else it }
        }
      }
    }
  }

  fun clearCart() {
    session.touchActivity()
    _cart.value = emptyList()
  }

  fun checkoutCart(
    paymentMethod: String,
    tableOrTab: String,
    orderNotes: String,
    paymentRef: String,
    splitPaymentDetails: String,
    customerName: String,
    customerPhone: String,
    discountKes: Double,
    amountPaidKes: Double?,
    discountOverridePin: String? = null,
    discountOverrideReason: String = "Counter discount",
    onCompleted: () -> Unit = {},
    onError: (String) -> Unit = {}
  ) {
    val actor = currentUser.value ?: return
    val lines = _cart.value.map { CartLineInput(it.product.id, it.quantity) }
    if (lines.isEmpty()) return
    session.touchActivity()

    viewModelScope.launch {
      runCatching {
        var overrideApproval: OverrideApproval? = null
        if (discountKes > 0.0 && AuthorizationGuard.requiresOverrideFor(actor, Permission.APPLY_DISCOUNT)) {
          val pin = discountOverridePin.orEmpty()
          overrideApproval = repo.verifySupervisorOrManagerOverride(
            actor = actor,
            approverPin = pin,
            permission = Permission.APPLY_DISCOUNT,
            reason = discountOverrideReason.ifBlank { "Discount KES ${KesFormatter.formatCompact(discountKes)}" }
          ) ?: throw SecurityException("Invalid Supervisor or Manager PIN for discount override.")
        }

        val completed = repo.completeSale(
          actor = actor,
          cartLines = lines,
          paymentMethod = paymentMethod,
          tableOrTab = tableOrTab,
          orderNotes = orderNotes,
          paymentRef = paymentRef,
          splitPaymentDetails = splitPaymentDetails,
          customerName = customerName,
          customerPhone = customerPhone,
          discountKes = discountKes,
          amountPaidKes = amountPaidKes,
          discountOverride = overrideApproval
        )
        _cart.value = emptyList()
        _activeReceipt.value = repo.buildReceiptData(completed.sale.id)
        refreshReports()
        SyncWorker.triggerImmediate(app)
        completed
      }.onSuccess {
        val kitchenNote = if (it.sale.kitchenStatus != "NONE") " • Sent to Kitchen KDS" else ""
        _statusMessage.value = "Order ${it.sale.receiptNo} (${it.sale.tableOrTab}) recorded$kitchenNote"
        onCompleted()
      }.onFailure { err ->
        val msg = err.localizedMessage ?: "Could not complete order."
        _statusMessage.value = msg
        onError(msg)
      }
    }
  }

  fun openReceipt(saleId: String) {
    session.touchActivity()
    viewModelScope.launch {
      _activeReceipt.value = repo.buildReceiptData(saleId)
    }
  }

  fun voidSale(
    saleId: String,
    reason: String,
    overridePin: String? = null,
    onDone: (Boolean, String?) -> Unit = { _, _ -> }
  ) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val approval: OverrideApproval? =
          if (AuthorizationGuard.requiresOverrideFor(actor, Permission.APPROVE_VOID_OR_REFUND)) {
            val pin = overridePin.orEmpty()
            repo.verifySupervisorOrManagerOverride(
              actor = actor,
              approverPin = pin,
              permission = Permission.APPROVE_VOID_OR_REFUND,
              reason = reason
            ) ?: throw SecurityException("Invalid Supervisor or Manager PIN. Void rejected.")
          } else null

        val voided = repo.voidSale(actor, saleId, reason, approval)
        refreshReports()
        SyncWorker.triggerImmediate(app)
        voided
      }.onSuccess {
        _statusMessage.value = "Order ${it.receiptNo} voided. Stock restored & logged in Audit Trail."
        onDone(true, null)
      }.onFailure { err ->
        val msg = err.localizedMessage ?: "Failed to void order."
        _statusMessage.value = msg
        onDone(false, msg)
      }
    }
  }

  fun recordTabPayment(
    saleId: String,
    amountKes: Double,
    paymentMethod: String,
    paymentRef: String,
    note: String
  ) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        repo.recordTabPayment(actor, saleId, amountKes, paymentMethod, paymentRef, note)
        refreshReports()
        SyncWorker.triggerImmediate(app)
      }.onSuccess {
        _statusMessage.value = "Tab payment of ${KesFormatter.format(amountKes)} recorded."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to record tab payment."
      }
    }
  }

  // ==================== KITCHEN DISPLAY SYSTEM (KDS) ====================

  fun updateKitchenOrderStatus(saleId: String, newStatus: String) {
    val actor = currentUser.value ?: return
    if (actor.role != UserRole.CHEF_KITCHEN || !AuthorizationGuard.hasPermission(actor, Permission.UPDATE_KITCHEN_STATUS)) {
      _statusMessage.value = "Read-Only: Only Chef / Kitchen credentials can update Cooking or Pick-Up Approval status."
      return
    }
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val updated = repo.updateKitchenOrderStatus(actor, saleId, newStatus)
        SyncWorker.triggerImmediate(app)
        updated
      }.onSuccess {
        val friendlyStatus = when (it.kitchenStatus.uppercase()) {
          "PREPARING" -> "In Process Cooking"
          "READY" -> "Approved for Pick Up"
          "SERVED" -> "Picked Up"
          else -> it.kitchenStatus
        }
        _statusMessage.value = "${it.tableOrTab} (${it.receiptNo}) → $friendlyStatus"
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to update kitchen ticket status."
      }
    }
  }

  fun toggleItemAvailability(productId: String, isAvailable: Boolean, reason: String = "") {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val updated = repo.toggleItemAvailability(actor, productId, isAvailable, reason)
        SyncWorker.triggerImmediate(app)
        updated
      }.onSuccess {
        val stateLabel = if (it.isAvailable) "AVAILABLE" else "86'd / OUT OF STOCK"
        _statusMessage.value = "${it.name} marked $stateLabel."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to update menu availability."
      }
    }
  }

  // ==================== INVENTORY, MENU & PRICE ====================

  fun createProduct(
    sku: String,
    name: String,
    category: String,
    station: String,
    unit: String,
    buyingPriceKes: Double,
    sellingPriceKes: Double,
    initialStock: Double,
    lowStockThreshold: Double
  ) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val created = repo.createProduct(
          actor, sku, name, category, station, unit,
          buyingPriceKes, sellingPriceKes, initialStock, lowStockThreshold
        )
        SyncWorker.triggerImmediate(app)
        created
      }.onSuccess {
        _statusMessage.value = "Menu item '${it.name}' added."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to add menu item."
      }
    }
  }

  fun addStock(productId: String, qtyAdded: Double, unitCostKes: Double?, note: String) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val updated = repo.addStock(actor, productId, qtyAdded, unitCostKes, note)
        SyncWorker.triggerImmediate(app)
        updated
      }.onSuccess {
        _statusMessage.value = "Stock updated: ${it.name} now ${KesFormatter.formatQty(it.stockQty)} ${it.unit}."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to add stock."
      }
    }
  }

  fun recordStockAdjustment(productId: String, newQty: Double, type: String, reason: String) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        repo.recordStockAdjustment(actor, productId, newQty, type, reason)
        SyncWorker.triggerImmediate(app)
      }.onSuccess {
        _statusMessage.value = "Stock adjusted & recorded in Audit Trail."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Stock adjustment failed."
      }
    }
  }

  fun adjustPrice(productId: String, newSellingKes: Double, newBuyingKes: Double?, reason: String) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val updated = repo.adjustPrice(actor, productId, newSellingKes, newBuyingKes, reason)
        SyncWorker.triggerImmediate(app)
        updated
      }.onSuccess {
        _statusMessage.value = "Price updated for ${it.name} to ${KesFormatter.format(it.sellingPriceKes)}."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Price update failed."
      }
    }
  }

  fun observeStockHistory(productId: String): Flow<List<StockMovementEntity>> =
    repo.observeStockMovementsForProduct(productId)

  fun observePriceHistory(productId: String): Flow<List<PriceHistoryEntity>> =
    repo.observePriceHistoryForProduct(productId)

  // ==================== EXPENSES ====================

  fun recordExpense(category: String, description: String, amountKes: Double, paymentMethod: String) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        repo.recordExpense(actor, category, description, amountKes, paymentMethod)
        refreshReports()
        SyncWorker.triggerImmediate(app)
      }.onSuccess {
        _statusMessage.value = "Expense of ${KesFormatter.format(amountKes)} logged."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to record expense."
      }
    }
  }

  fun voidExpense(expenseId: String, reason: String) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        repo.voidExpense(actor, expenseId, reason)
        refreshReports()
        SyncWorker.triggerImmediate(app)
      }.onSuccess {
        _statusMessage.value = "Expense voided & recorded in Audit Trail."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to void expense."
      }
    }
  }

  // ==================== REPORTS & AUDIT ====================

  fun refreshReports(
    dailyDateKey: String = KesFormatter.todayDateKey(),
    rangeDaysBack: Long = 30L
  ) {
    val actor = currentUser.value ?: return
    viewModelScope.launch {
      val today = LocalDate.now(KesFormatter.KENYA_ZONE)
      val start = today.minusDays(rangeDaysBack).toString()
      val end = today.toString()

      if (AuthorizationGuard.hasPermission(actor, Permission.VIEW_OWN_SHIFT_SALES) ||
        AuthorizationGuard.hasPermission(actor, Permission.VIEW_SHIFT_REPORTS)
      ) {
        runCatching { reports.getDailySalesReport(actor, dailyDateKey) }
          .onSuccess { _dailyReport.value = it }
      } else {
        _dailyReport.value = null
      }

      if (AuthorizationGuard.hasPermission(actor, Permission.VIEW_SHIFT_REPORTS)) {
        runCatching { reports.getShiftOperationsReport(actor, start, end) }
          .onSuccess { _shiftReport.value = it }
      } else {
        _shiftReport.value = null
      }

      if (AuthorizationGuard.hasPermission(actor, Permission.VIEW_FINANCIAL_PROFIT_REPORTS)) {
        runCatching { reports.getManagerAnalyticsReport(actor, start, end) }
          .onSuccess { _managerReport.value = it }
      } else {
        _managerReport.value = null
      }
    }
  }

  fun verifyAuditIntegrity() {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        _ledgerCheck.value = repo.verifyAuditLedgerIntegrity(actor)
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Could not verify audit hash chain."
      }
    }
  }

  // ==================== USERS (4-ROLE MANAGEMENT) ====================

  fun createUser(
    fullName: String,
    role: UserRole,
    pin: String,
    permissions: TaskPermissions
  ) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val created = repo.createUser(actor, fullName, role, pin, permissions)
        SyncWorker.triggerImmediate(app)
        created
      }.onSuccess {
        _statusMessage.value = "Staff member '${it.fullName}' (${role.displayName}) created."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to create staff member."
      }
    }
  }

  fun updateUser(
    userId: String,
    fullName: String,
    role: UserRole,
    permissions: TaskPermissions,
    isActive: Boolean,
    newPin: String?
  ) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val updated = repo.updateUser(actor, userId, fullName, role, permissions, isActive, newPin)
        session.refreshUser(updated.toAuthenticatedUser())
        SyncWorker.triggerImmediate(app)
        updated
      }.onSuccess {
        _statusMessage.value = "Updated '${it.fullName}'."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to update staff member."
      }
    }
  }

  // ==================== BRANCH & GOOGLE DRIVE / SHEETS SYNC ====================

  fun updateBranchInfo(
    businessName: String,
    businessType: String,
    branchName: String,
    branchCode: String,
    location: String,
    phone: String,
    tillOrPaybill: String,
    kraPin: String,
    customReceiptNote: String
  ) {
    val actor = currentUser.value ?: return
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        repo.updateBranchInfo(
          actor, businessName, businessType, branchName, branchCode,
          location, phone, tillOrPaybill, kraPin, customReceiptNote
        )
        SyncWorker.triggerImmediate(app)
      }.onSuccess {
        _statusMessage.value = "Venue & branch details saved."
      }.onFailure {
        _statusMessage.value = it.localizedMessage ?: "Failed to update venue info."
      }
    }
  }

  fun startCreateGoogleBranchSheet() {
    pendingGoogleAction = PendingGoogleAction.CREATE_BRANCH_SHEET
    requestGoogleAuth()
  }

  fun startLinkExistingSheet(spreadsheetId: String) {
    if (spreadsheetId.isBlank()) {
      _statusMessage.value = "Please paste a valid Google Spreadsheet ID."
      return
    }
    pendingLinkSheetId = spreadsheetId.trim()
    pendingGoogleAction = PendingGoogleAction.LINK_EXISTING_SHEET
    requestGoogleAuth()
  }

  fun startSyncNow() {
    pendingGoogleAction = PendingGoogleAction.SYNC_NOW
    requestGoogleAuth()
  }

  private fun requestGoogleAuth() {
    session.touchActivity()
    viewModelScope.launch {
      _isSyncing.value = true
      when (val result = app.googleAuthManager.requestAuthorization()) {
        is GoogleAuthResult.Authorized -> executeGoogleAction(result.accessToken)
        is GoogleAuthResult.NeedsConsent -> {
          _isSyncing.value = false
          _googleConsentIntent.value = result.pendingIntent
        }
        is GoogleAuthResult.Error -> {
          _isSyncing.value = false
          _statusMessage.value = result.message
        }
      }
    }
  }

  fun consumeConsentIntent() {
    _googleConsentIntent.value = null
  }

  fun handleGoogleConsentResult(data: Intent?) {
    viewModelScope.launch {
      when (val result = app.googleAuthManager.parseAuthorizationResult(data)) {
        is GoogleAuthResult.Authorized -> executeGoogleAction(result.accessToken)
        is GoogleAuthResult.Error -> {
          _isSyncing.value = false
          _statusMessage.value = result.message
        }
        is GoogleAuthResult.NeedsConsent -> _isSyncing.value = false
      }
    }
  }

  private suspend fun executeGoogleAction(accessToken: String) {
    val actor = currentUser.value
    val branchCfg = branch.value
    if (actor == null || branchCfg == null) {
      _isSyncing.value = false
      return
    }
    _isSyncing.value = true
    try {
      when (pendingGoogleAction) {
        PendingGoogleAction.CREATE_BRANCH_SHEET -> {
          val email = app.driveSheetsClient.fetchUserEmail(accessToken)
          val created = app.driveSheetsClient.createBranchDatabaseSheet(
            accessToken = accessToken,
            businessName = branchCfg.businessName,
            branchName = branchCfg.branchName
          )
          repo.updateGoogleSyncLink(
            actor = actor,
            email = email,
            folderId = created.folderId,
            spreadsheetId = created.spreadsheetId,
            spreadsheetName = created.spreadsheetTitle,
            message = "Connected to ${created.spreadsheetTitle}"
          )
          val outcome = app.syncEngine.syncPending(accessToken)
          repo.logSyncCompleted(actor, "Google Sheet created & synced", outcome.message)
          _statusMessage.value = "Google Sheet created & ${outcome.message}"
        }
        PendingGoogleAction.LINK_EXISTING_SHEET -> {
          val email = app.driveSheetsClient.fetchUserEmail(accessToken)
          repo.updateGoogleSyncLink(
            actor = actor,
            email = email,
            folderId = "",
            spreadsheetId = pendingLinkSheetId,
            spreadsheetName = "Linked SENA-BAR Sheet",
            message = "Linked to existing Google Sheet"
          )
          val outcome = app.syncEngine.syncPending(accessToken)
          repo.logSyncCompleted(actor, "Linked existing Google Sheet", outcome.message)
          _statusMessage.value = outcome.message
        }
        PendingGoogleAction.SYNC_NOW, null -> {
          val outcome = app.syncEngine.syncPending(accessToken)
          if (outcome.success) {
            repo.logSyncCompleted(actor, "Manual Google Sheets sync", outcome.message)
          }
          _statusMessage.value = outcome.message
        }
      }
    } catch (e: Exception) {
      _statusMessage.value = "Google Sync error: ${e.localizedMessage ?: "Check network & permissions"}"
    } finally {
      _isSyncing.value = false
      pendingGoogleAction = null
    }
  }

  fun exportCsvBackup(onFileReady: (File) -> Unit) {
    val actor = currentUser.value
    session.touchActivity()
    viewModelScope.launch {
      runCatching {
        val file = app.csvBackupExporter.exportFullBranchBackupCsv()
        if (actor != null) {
          runCatching { repo.logCsvExported(actor, file.name) }
        }
        file
      }.onSuccess { file ->
        onFileReady(file)
      }.onFailure {
        _statusMessage.value = "Backup export failed: ${it.localizedMessage}"
      }
    }
  }

  fun shareableUriFor(file: File) = app.csvBackupExporter.getShareableUri(file)
}
