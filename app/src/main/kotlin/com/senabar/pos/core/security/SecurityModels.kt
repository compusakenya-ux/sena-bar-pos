package com.senabar.pos.core.security

/**
 * 4-Role Bar & Restaurant RBAC model for SENA-BAR v1.2:
 * - MANAGER: Full business control across POS, read-only KDS tracking, inventory, pricing/cost/margins,
 *   voids/refunds, discounts, full financial reports, audit trail, staff management, and sync/backup.
 *   (Kitchen cooking/pickup status progression is strictly exclusive to CHEF_KITCHEN.)
 * - SUPERVISOR: Floor & shift operations (POS, table/tab management, read-only KDS monitoring,
 *   void/refund approvals & PIN overrides, shift discounts, stock receiving & low-stock edits,
 *   shift/staff sales reports, view audit trail; NO kitchen cooking/pickup status updates,
 *   NO Manager user management, NO sync root config, NO cost/net-profit secrets).
 * - WAITER: Front-of-house service (POS order taking, table/tab open & settle, send tickets to
 *   Bar/Kitchen, print/share receipts, read-only Kitchen ready alerts, view own shift sales,
 *   view menu/stock availability; NO voids/discounts without Supervisor/Manager PIN override,
 *   NO kitchen status updates, NO price/stock edits, NO financial reports, NO user management, NO sync settings).
 * - CHEF_KITCHEN: Exclusive Kitchen Display System operations (view incoming food/grill orders,
 *   ONLY role permitted to update ticket status PENDING -> PREPARING [In Process Cooking] ->
 *   READY [Approved for Pick Up] -> SERVED, mark food items 86'd / out-of-stock or low kitchen stock;
 *   NO POS order taking/checkout/cash drawer, NO sales/profit reports, NO voids, NO user management, NO sync settings).
 */
enum class UserRole(
  val displayName: String,
  val badgeLabel: String,
  val inactivityTimeoutMinutes: Int
) {
  MANAGER("Manager", "MGR", 15),
  SUPERVISOR("Supervisor", "SUP", 10),
  WAITER("Waiter / Server", "WTR", 5),
  CHEF_KITCHEN("Chef / Kitchen", "KDS", 30);

  /** Only Managers and Supervisors may authorize Waiter PIN overrides (voids / discounts). */
  val canAuthorizeOverrides: Boolean
    get() = this == MANAGER || this == SUPERVISOR

  companion object {
    fun fromString(value: String?): UserRole {
      val normalized = value?.trim()?.uppercase() ?: return WAITER
      return when (normalized) {
        "MANAGER", "ADMIN", "OWNER" -> MANAGER
        "SUPERVISOR", "FLOOR_SUPERVISOR", "SHIFT_LEAD" -> SUPERVISOR
        "WAITER", "SERVER", "BARTENDER", "CASHIER" -> WAITER
        "CHEF_KITCHEN", "CHEF", "KITCHEN", "KDS" -> CHEF_KITCHEN
        else -> entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) } ?: WAITER
      }
    }
  }
}

enum class Permission(val label: String) {
  // Front-of-House POS & Table Service
  TAKE_ORDERS("Take Orders & Manage Tables/Tabs"),
  PROCESS_PAYMENT("Settle Tabs & Process Payments"),
  PRINT_RECEIPT("Print & Share Thermal Receipts"),
  VIEW_MENU_AND_STOCK("View Menu & Stock Availability"),

  // Kitchen Display System (KDS)
  VIEW_KITCHEN_QUEUE("View Kitchen Display Queue"),
  UPDATE_KITCHEN_STATUS("In Process Cooking / Approval for Pick Up (Chef Only)"),
  TOGGLE_ITEM_AVAILABILITY("86 / Mark Items Out-of-Stock or Low Kitchen Stock"),

  // Floor & Shift Operations (Supervisor + Manager; Waiter requires PIN override for voids/discounts)
  APPROVE_VOID_OR_REFUND("Void / Cancel Sales & Approve Overrides"),
  APPLY_DISCOUNT("Apply Order / Shift Discounts"),
  RECEIVE_AND_ADJUST_STOCK("Receive Stock & Edit Low-Stock Levels"),
  MANAGE_MENU_ITEMS("Add / Edit Bar & Restaurant Menu Items"),
  RECORD_EXPENSE("Record Bar / Kitchen Petty Cash Expenses"),

  // Reporting & Financial Visibility
  VIEW_OWN_SHIFT_SALES("View Own Shift Sales"),
  VIEW_SHIFT_REPORTS("View Shift & Staff Sales Reports"),
  VIEW_FINANCIAL_PROFIT_REPORTS("View Full Financial, Cost & Net Profit Reports"),
  VIEW_COST_PRICES("View Buying Cost & Margin Secrets"),

  // Audit, Pricing, Staff & Cloud Sync Administration
  VIEW_AUDIT_TRAIL("View Tamper-Evident Audit Trail"),
  ADJUST_PRICES("Adjust Selling & Cost Prices"),
  MANAGE_USERS("Manage Staff Accounts & Roles"),
  MANAGE_BRANCH_AND_SYNC("Configure Branch, Google Drive/Sheets Sync & CSV Backup")
}

/**
 * Granular task toggles persisted on staff accounts.
 * Hard role boundaries in [AuthorizationGuard] always override these flags so lower roles
 * can never exceed their role security ceiling.
 */
data class TaskPermissions(
  val canReceiveStock: Boolean = false,
  val canAdjustPrices: Boolean = false,
  val canVoidSales: Boolean = false,
  val canApplyDiscounts: Boolean = false,
  val canManageMenu: Boolean = false,
  val canRecordExpenses: Boolean = false,
  val canToggleKitchenAvailability: Boolean = false
) {
  companion object {
    fun defaultFor(role: UserRole): TaskPermissions = when (role) {
      UserRole.MANAGER -> TaskPermissions(
        canReceiveStock = true,
        canAdjustPrices = true,
        canVoidSales = true,
        canApplyDiscounts = true,
        canManageMenu = true,
        canRecordExpenses = true,
        canToggleKitchenAvailability = true
      )
      UserRole.SUPERVISOR -> TaskPermissions(
        canReceiveStock = true,
        canAdjustPrices = false,
        canVoidSales = true,
        canApplyDiscounts = true,
        canManageMenu = true,
        canRecordExpenses = true,
        canToggleKitchenAvailability = true
      )
      UserRole.WAITER -> TaskPermissions(
        canReceiveStock = false,
        canAdjustPrices = false,
        canVoidSales = false,
        canApplyDiscounts = false,
        canManageMenu = false,
        canRecordExpenses = false,
        canToggleKitchenAvailability = false
      )
      UserRole.CHEF_KITCHEN -> TaskPermissions(
        canReceiveStock = false,
        canAdjustPrices = false,
        canVoidSales = false,
        canApplyDiscounts = false,
        canManageMenu = false,
        canRecordExpenses = false,
        canToggleKitchenAvailability = true
      )
    }
  }
}

data class AuthenticatedUser(
  val id: String,
  val fullName: String,
  val role: UserRole,
  val permissions: TaskPermissions = TaskPermissions.defaultFor(role),
  val isActive: Boolean = true
) {
  val isManager: Boolean get() = role == UserRole.MANAGER
  val isSupervisor: Boolean get() = role == UserRole.SUPERVISOR
  val isWaiter: Boolean get() = role == UserRole.WAITER
  val isChefKitchen: Boolean get() = role == UserRole.CHEF_KITCHEN
  val canAuthorizeOverrides: Boolean get() = isActive && role.canAuthorizeOverrides
}

/**
 * Lightweight credential pair passed into [AuthorizationGuard.verifyOverridePin]
 * so security verification remains decoupled from Room entities.
 */
data class PinCandidate(
  val user: AuthenticatedUser,
  val pinHash: String
)

/**
 * Cryptographically verified Supervisor/Manager PIN override record attached to
 * Waiter-initiated voids, refunds, or discounts and persisted in the audit trail.
 */
data class OverrideApproval(
  val approverId: String,
  val approverName: String,
  val approverRole: UserRole,
  val permission: Permission,
  val reason: String,
  val approvedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Tracks failed PIN attempts and exponential backoff lockout state for shared POS terminals.
 */
data class LockoutState(
  val failedAttempts: Int = 0,
  val lockedUntilMillis: Long = 0L,
  val maxAttemptsBeforeLockout: Int = 5
) {
  fun isLocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
    lockedUntilMillis > nowMillis

  fun remainingLockSeconds(nowMillis: Long = System.currentTimeMillis()): Long =
    if (lockedUntilMillis > nowMillis) ((lockedUntilMillis - nowMillis) + 999L) / 1000L else 0L
}

class UnauthorizedActionException(
  val actorName: String,
  val actorRole: UserRole,
  val permission: Permission
) : SecurityException(
  "Access denied: $actorName (${actorRole.displayName}) is not permitted to perform '${permission.label}'."
)
