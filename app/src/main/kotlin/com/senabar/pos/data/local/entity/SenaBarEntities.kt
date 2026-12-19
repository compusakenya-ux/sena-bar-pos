package com.senabar.pos.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.PinCandidate
import com.senabar.pos.core.security.TaskPermissions
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.data.local.AuditHashChain

@Entity(tableName = "branch_config")
data class BranchConfigEntity(
  @PrimaryKey val branchId: String,
  val businessName: String,
  val businessType: String = "Bar & Grill",
  val branchName: String,
  val branchCode: String = "",
  val location: String,
  val phone: String,
  val tillOrPaybill: String,
  val kraPin: String = "",
  val currency: String = "KES",
  val customReceiptNote: String = "",
  val googleAccountEmail: String = "",
  val googleDriveFolderId: String = "",
  val googleSpreadsheetId: String = "",
  val googleSpreadsheetName: String = "",
  val lastSyncedAt: Long = 0L,
  val lastSyncMessage: String = "Local mode (connect Google Account to sync)",
  val createdAt: Long
)

@Entity(tableName = "users")
data class UserEntity(
  @PrimaryKey val id: String,
  val fullName: String,
  val role: String, // "MANAGER", "SUPERVISOR", "WAITER", or "CHEF_KITCHEN"
  val pinHash: String,
  val canReceiveStock: Boolean,
  val canAdjustPrices: Boolean,
  val canVoidSales: Boolean,
  val canApplyDiscounts: Boolean,
  val canManageMenu: Boolean,
  val canRecordExpenses: Boolean,
  val canToggleKitchenAvailability: Boolean,
  val isActive: Boolean = true,
  val createdAt: Long,
  val updatedAt: Long
) {
  fun toAuthenticatedUser(): AuthenticatedUser = AuthenticatedUser(
    id = id,
    fullName = fullName,
    role = UserRole.fromString(role),
    permissions = TaskPermissions(
      canReceiveStock = canReceiveStock,
      canAdjustPrices = canAdjustPrices,
      canVoidSales = canVoidSales,
      canApplyDiscounts = canApplyDiscounts,
      canManageMenu = canManageMenu,
      canRecordExpenses = canRecordExpenses,
      canToggleKitchenAvailability = canToggleKitchenAvailability
    ),
    isActive = isActive
  )

  fun toPinCandidate(): PinCandidate = PinCandidate(
    user = toAuthenticatedUser(),
    pinHash = pinHash
  )
}

object ProductStation {
  const val BAR = "BAR"
  const val KITCHEN = "KITCHEN"

  val ALL = listOf(BAR, KITCHEN)

  fun displayLabel(station: String): String = when (station.uppercase()) {
    BAR -> "Bar"
    KITCHEN -> "Kitchen"
    else -> station
  }
}

@Entity(
  tableName = "products",
  indices = [Index(value = ["sku"]), Index(value = ["category"]), Index(value = ["station"])]
)
data class ProductEntity(
  @PrimaryKey val id: String,
  val sku: String,
  val name: String,
  val category: String,
  val station: String = ProductStation.BAR, // "BAR" or "KITCHEN"
  val unit: String,
  val buyingPriceKes: Double,
  val sellingPriceKes: Double,
  val stockQty: Double,
  val lowStockThreshold: Double,
  val isAvailable: Boolean = true, // Supports Chef 86'ing / marking dishes out of stock
  val isActive: Boolean = true,
  val updatedAt: Long
)

object SaleStatus {
  const val COMPLETED = "COMPLETED"
  const val VOIDED = "VOIDED"
}

object KitchenStatus {
  const val NONE = "NONE" // Bar-only order (no kitchen items)
  const val PENDING = "PENDING"
  const val PREPARING = "PREPARING"
  const val READY = "READY"
  const val SERVED = "SERVED"

  val ALL_TICKET_STATUSES = listOf(PENDING, PREPARING, READY, SERVED)
  val ACTIVE_TICKET_STATUSES = listOf(PENDING, PREPARING, READY)

  fun nextStatus(current: String): String? = when (current.uppercase()) {
    PENDING -> PREPARING
    PREPARING -> READY
    READY -> SERVED
    else -> null
  }

  fun displayLabel(status: String): String = when (status.uppercase()) {
    NONE -> "Bar Only"
    PENDING -> "Pending"
    PREPARING -> "In Process Cooking"
    READY -> "Approved for Pick Up"
    SERVED -> "Picked Up / Served"
    else -> status
  }
}

object PaymentMethod {
  const val CASH = "CASH"
  const val MPESA = "MPESA"
  const val CARD = "CARD"
  const val SPLIT = "SPLIT"

  val ALL = listOf(CASH, MPESA, CARD, SPLIT)

  fun displayLabel(method: String): String = when (method.uppercase()) {
    CASH -> "Cash"
    MPESA -> "M-Pesa"
    CARD -> "Card / PDQ"
    SPLIT -> "Split Payment"
    else -> method
  }
}

/**
 * Immutable sale / order header. Records are NEVER deleted; voiding transitions status to VOIDED
 * while retaining full original financial amounts, waiter, table/tab, actor, override approver,
 * timestamp, and reason.
 */
@Entity(
  tableName = "sales",
  indices = [
    Index(value = ["dateKey"]),
    Index(value = ["createdAt"]),
    Index(value = ["status"]),
    Index(value = ["kitchenStatus"]),
    Index(value = ["waiterId"])
  ]
)
data class SaleEntity(
  @PrimaryKey val id: String,
  val receiptNo: String,
  val dateKey: String, // YYYY-MM-DD in Africa/Nairobi
  val createdAt: Long,
  val waiterId: String,
  val waiterName: String,
  val tableOrTab: String = "Bar Counter",
  val orderNotes: String = "",
  val kitchenStatus: String = KitchenStatus.NONE,
  val kitchenUpdatedAt: Long? = null,
  val kitchenUpdatedByName: String? = null,
  val paymentMethod: String,
  val paymentRef: String = "",
  val splitPaymentDetails: String = "",
  val customerName: String = "",
  val customerPhone: String = "",
  val subtotalKes: Double,
  val discountKes: Double = 0.0,
  val totalKes: Double,
  val amountPaidKes: Double,
  val balanceDueKes: Double = 0.0,
  val overrideApprovedBy: String? = null,
  val status: String = SaleStatus.COMPLETED,
  val voidedAt: Long? = null,
  val voidedById: String? = null,
  val voidedByName: String? = null,
  val voidReason: String? = null
)

@Entity(
  tableName = "sale_items",
  indices = [Index(value = ["saleId"]), Index(value = ["productId"])]
)
data class SaleItemEntity(
  @PrimaryKey val id: String,
  val saleId: String,
  val productId: String,
  val productName: String,
  val station: String = ProductStation.BAR,
  val unit: String,
  val quantity: Double,
  val unitPriceKes: Double,
  val buyingPriceSnapshotKes: Double,
  val lineTotalKes: Double
)

object StockMovementType {
  const val STOCK_IN = "STOCK_IN"
  const val SALE_OUT = "SALE_OUT"
  const val SALE_VOID_RESTORE = "SALE_VOID_RESTORE"
  const val DAMAGE_ADJUSTMENT = "DAMAGE_ADJUSTMENT"
  const val STOCK_TAKE = "STOCK_TAKE"
}

@Entity(
  tableName = "stock_movements",
  indices = [Index(value = ["productId"]), Index(value = ["createdAt"])]
)
data class StockMovementEntity(
  @PrimaryKey val id: String,
  val createdAt: Long,
  val productId: String,
  val productName: String,
  val type: String,
  val qtyDelta: Double,
  val stockBefore: Double,
  val stockAfter: Double,
  val unitCostKes: Double,
  val note: String,
  val actorId: String,
  val actorName: String
)

@Entity(
  tableName = "price_history",
  indices = [Index(value = ["productId"]), Index(value = ["createdAt"])]
)
data class PriceHistoryEntity(
  @PrimaryKey val id: String,
  val createdAt: Long,
  val productId: String,
  val productName: String,
  val oldBuyingKes: Double,
  val newBuyingKes: Double,
  val oldSellingKes: Double,
  val newSellingKes: Double,
  val reason: String,
  val actorId: String,
  val actorName: String
)

@Entity(
  tableName = "credit_payments",
  indices = [Index(value = ["saleId"]), Index(value = ["createdAt"])]
)
data class CreditPaymentEntity(
  @PrimaryKey val id: String,
  val saleId: String,
  val receiptNo: String,
  val customerName: String,
  val amountKes: Double,
  val paymentMethod: String,
  val paymentRef: String,
  val note: String,
  val createdAt: Long,
  val actorId: String,
  val actorName: String
)

object ExpenseStatus {
  const val RECORDED = "RECORDED"
  const val VOIDED = "VOIDED"
}

@Entity(
  tableName = "expenses",
  indices = [Index(value = ["dateKey"]), Index(value = ["createdAt"])]
)
data class ExpenseEntity(
  @PrimaryKey val id: String,
  val dateKey: String,
  val createdAt: Long,
  val category: String,
  val description: String,
  val amountKes: Double,
  val paymentMethod: String,
  val actorId: String,
  val actorName: String,
  val status: String = ExpenseStatus.RECORDED,
  val voidedAt: Long? = null,
  val voidedByName: String? = null,
  val voidReason: String? = null
)

object AuditActionType {
  const val BRANCH_SETUP = "BRANCH_SETUP"
  const val BRANCH_UPDATED = "BRANCH_UPDATED"
  const val SALE_COMPLETED = AuditHashChain.EventCategory.SALE_COMPLETED
  const val SALE_VOIDED = AuditHashChain.EventCategory.SALE_VOIDED
  const val OVERRIDE_APPROVED = AuditHashChain.EventCategory.OVERRIDE_APPROVED
  const val OVERRIDE_DENIED = AuditHashChain.EventCategory.OVERRIDE_DENIED
  const val KITCHEN_STATUS_CHANGED = AuditHashChain.EventCategory.KITCHEN_STATUS_CHANGED
  const val ITEM_AVAILABILITY_CHANGED = AuditHashChain.EventCategory.ITEM_AVAILABILITY_CHANGED
  const val STOCK_ADDED = AuditHashChain.EventCategory.STOCK_ADDED
  const val STOCK_ADJUSTED = AuditHashChain.EventCategory.STOCK_ADJUSTED
  const val PRICE_ADJUSTED = AuditHashChain.EventCategory.PRICE_ADJUSTED
  const val PRODUCT_CREATED = "PRODUCT_CREATED"
  const val PRODUCT_UPDATED = "PRODUCT_UPDATED"
  const val CREDIT_PAYMENT = "CREDIT_PAYMENT"
  const val EXPENSE_RECORDED = "EXPENSE_RECORDED"
  const val EXPENSE_VOIDED = "EXPENSE_VOIDED"
  const val USER_CREATED = AuditHashChain.EventCategory.USER_CREATED
  const val USER_UPDATED = AuditHashChain.EventCategory.USER_UPDATED
  const val USER_ROLE_CHANGED = AuditHashChain.EventCategory.USER_ROLE_CHANGED
  const val USER_LOGIN = AuditHashChain.EventCategory.USER_LOGIN
  const val LOGIN_FAILED = AuditHashChain.EventCategory.LOGIN_FAILED
  const val LOGIN_LOCKED_OUT = AuditHashChain.EventCategory.LOGIN_LOCKED_OUT
  const val SECURITY_DENIED = AuditHashChain.EventCategory.SECURITY_DENIED
  const val SYNC_COMPLETED = AuditHashChain.EventCategory.SYNC_COMPLETED
  const val CSV_EXPORTED = AuditHashChain.EventCategory.CSV_EXPORTED
}

/**
 * Strictly append-only, simplified human-readable audit log (no raw JSON).
 * Tamper-evident via SHA-256 hash chaining (prevHash -> entryHash).
 */
@Entity(
  tableName = "audit_trail",
  indices = [Index(value = ["seqNo"], unique = true), Index(value = ["actionType"]), Index(value = ["createdAt"])]
)
data class AuditTrailEntity(
  @PrimaryKey val id: String,
  val seqNo: Long,
  val createdAt: Long,
  val actionType: String,
  val entityType: String,
  val entityId: String,
  val actorId: String,
  val actorName: String,
  val actorRole: String,
  val summary: String,
  val details: String,
  val reason: String,
  val deviceId: String,
  val prevHash: String,
  val entryHash: String
)

object SyncStatus {
  const val PENDING = "PENDING"
  const val SYNCED = "SYNCED"
  const val FAILED = "FAILED"
}

object SyncEntityType {
  const val BRANCH_SUMMARY = "BranchSummary"
  const val USER = "Users"
  const val PRODUCT = "Products"
  const val SALE = "Sales"
  const val SALE_ITEM = "SaleItems"
  const val STOCK_MOVEMENT = "StockMovements"
  const val PRICE_HISTORY = "PriceHistory"
  const val EXPENSE = "Expenses"
  const val AUDIT_LOG = "AuditLogs"
}

@Entity(
  tableName = "sync_queue",
  indices = [Index(value = ["status"]), Index(value = ["createdAt"])]
)
data class SyncQueueEntity(
  @PrimaryKey(autoGenerate = true) val queueId: Long = 0L,
  val entityType: String,
  val entityId: String,
  val operation: String, // "APPEND" or "UPSERT"
  val status: String = SyncStatus.PENDING,
  val retryCount: Int = 0,
  val lastError: String = "",
  val createdAt: Long,
  val syncedAt: Long? = null
)
