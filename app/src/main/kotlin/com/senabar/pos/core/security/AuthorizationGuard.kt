package com.senabar.pos.core.security

/**
 * Single source of truth for enforcing the 4-role Bar & Restaurant RBAC boundary
 * and Supervisor/Manager PIN override verification across UI and repository layers.
 */
object AuthorizationGuard {

  /**
   * Permissions that a Waiter cannot perform directly, but may execute when accompanied
   * by a verified Supervisor or Manager PIN [OverrideApproval].
   */
  val OVERRIDEABLE_PERMISSIONS: Set<Permission> = setOf(
    Permission.APPROVE_VOID_OR_REFUND,
    Permission.APPLY_DISCOUNT
  )

  fun hasPermission(user: AuthenticatedUser?, permission: Permission): Boolean {
    if (user == null || !user.isActive) return false

    return when (user.role) {
      // Manager has full business control EXCEPT Kitchen cooking/pickup progression (Chef/Kitchen exclusive)
      UserRole.MANAGER -> permission != Permission.UPDATE_KITCHEN_STATUS

      UserRole.SUPERVISOR -> when (permission) {
        // Core floor, read-only KDS monitoring & shift supervision
        Permission.TAKE_ORDERS,
        Permission.PROCESS_PAYMENT,
        Permission.PRINT_RECEIPT,
        Permission.VIEW_MENU_AND_STOCK,
        Permission.VIEW_KITCHEN_QUEUE,
        Permission.TOGGLE_ITEM_AVAILABILITY,
        Permission.VIEW_OWN_SHIFT_SALES,
        Permission.VIEW_SHIFT_REPORTS,
        Permission.VIEW_AUDIT_TRAIL -> true

        // Floor operational permissions (ON by default for Supervisors, Manager-configurable)
        Permission.APPROVE_VOID_OR_REFUND -> user.permissions.canVoidSales
        Permission.APPLY_DISCOUNT -> user.permissions.canApplyDiscounts
        Permission.RECEIVE_AND_ADJUST_STOCK -> user.permissions.canReceiveStock
        Permission.MANAGE_MENU_ITEMS -> user.permissions.canManageMenu
        Permission.RECORD_EXPENSE -> user.permissions.canRecordExpenses

        // Hard security boundary: Chef-only KDS status progression & Manager-only secrets/config
        Permission.UPDATE_KITCHEN_STATUS,
        Permission.ADJUST_PRICES,
        Permission.VIEW_FINANCIAL_PROFIT_REPORTS,
        Permission.VIEW_COST_PRICES,
        Permission.MANAGE_USERS,
        Permission.MANAGE_BRANCH_AND_SYNC -> false
      }

      UserRole.WAITER -> when (permission) {
        // Front-of-house service & read-only kitchen ready alerts
        Permission.TAKE_ORDERS,
        Permission.PROCESS_PAYMENT,
        Permission.PRINT_RECEIPT,
        Permission.VIEW_MENU_AND_STOCK,
        Permission.VIEW_KITCHEN_QUEUE,
        Permission.VIEW_OWN_SHIFT_SALES -> true

        // Strictly blocked for Waiter (voids/discounts require Supervisor/Manager PIN override)
        Permission.UPDATE_KITCHEN_STATUS,
        Permission.TOGGLE_ITEM_AVAILABILITY,
        Permission.APPROVE_VOID_OR_REFUND,
        Permission.APPLY_DISCOUNT,
        Permission.RECEIVE_AND_ADJUST_STOCK,
        Permission.MANAGE_MENU_ITEMS,
        Permission.RECORD_EXPENSE,
        Permission.VIEW_SHIFT_REPORTS,
        Permission.VIEW_FINANCIAL_PROFIT_REPORTS,
        Permission.VIEW_COST_PRICES,
        Permission.VIEW_AUDIT_TRAIL,
        Permission.ADJUST_PRICES,
        Permission.MANAGE_USERS,
        Permission.MANAGE_BRANCH_AND_SYNC -> false
      }

      UserRole.CHEF_KITCHEN -> when (permission) {
        // Kitchen Display System & 86'ing food items
        Permission.VIEW_KITCHEN_QUEUE,
        Permission.UPDATE_KITCHEN_STATUS,
        Permission.TOGGLE_ITEM_AVAILABILITY,
        Permission.VIEW_MENU_AND_STOCK -> true

        // Strictly blocked: no POS checkout, no cash/reports, no voids, no admin/sync
        Permission.TAKE_ORDERS,
        Permission.PROCESS_PAYMENT,
        Permission.PRINT_RECEIPT,
        Permission.APPROVE_VOID_OR_REFUND,
        Permission.APPLY_DISCOUNT,
        Permission.RECEIVE_AND_ADJUST_STOCK,
        Permission.MANAGE_MENU_ITEMS,
        Permission.RECORD_EXPENSE,
        Permission.VIEW_OWN_SHIFT_SALES,
        Permission.VIEW_SHIFT_REPORTS,
        Permission.VIEW_FINANCIAL_PROFIT_REPORTS,
        Permission.VIEW_COST_PRICES,
        Permission.VIEW_AUDIT_TRAIL,
        Permission.ADJUST_PRICES,
        Permission.MANAGE_USERS,
        Permission.MANAGE_BRANCH_AND_SYNC -> false
      }
    }
  }

  fun allowedPermissionsFor(user: AuthenticatedUser?): Set<Permission> =
    Permission.entries.filterTo(linkedSetOf()) { hasPermission(user, it) }

  fun requirePermission(user: AuthenticatedUser?, permission: Permission) {
    if (user == null) {
      throw SecurityException("No active staff session. Please sign in with your PIN.")
    }
    if (!hasPermission(user, permission)) {
      throw UnauthorizedActionException(user.fullName, user.role, permission)
    }
  }

  /**
   * Returns true when [user] is active, lacks [permission] directly (e.g., a Waiter),
   * and the action supports a Supervisor/Manager PIN override dialog.
   */
  fun requiresOverrideFor(user: AuthenticatedUser?, permission: Permission): Boolean {
    if (user == null || !user.isActive) return false
    if (user.role == UserRole.CHEF_KITCHEN) return false
    return !hasPermission(user, permission) && permission in OVERRIDEABLE_PERMISSIONS
  }

  /**
   * Verifies a Supervisor or Manager PIN for an overrideable action (void/refund or discount).
   * Returns an [OverrideApproval] when a matching active Supervisor/Manager with [permission]
   * is verified, or null otherwise.
   */
  fun verifyOverridePin(
    pin: String,
    permission: Permission,
    candidates: List<PinCandidate>,
    reason: String,
    nowMillis: Long = System.currentTimeMillis()
  ): OverrideApproval? {
    if (permission !in OVERRIDEABLE_PERMISSIONS) return null
    if (!PinHasher.isValidPinFormat(pin)) return null

    val trimmedReason = reason.trim()
    val matched = candidates.firstOrNull { candidate ->
      candidate.user.canAuthorizeOverrides &&
        hasPermission(candidate.user, permission) &&
        PinHasher.verifyPin(pin, candidate.pinHash)
    } ?: return null

    return OverrideApproval(
      approverId = matched.user.id,
      approverName = matched.user.fullName,
      approverRole = matched.user.role,
      permission = permission,
      reason = trimmedReason,
      approvedAtMillis = nowMillis
    )
  }

  /**
   * Allows execution if [actor] directly holds [permission], OR if [actor] is an active Waiter
   * presenting a valid Supervisor/Manager [overrideApproval] for an overrideable permission.
   */
  fun requirePermissionOrOverride(
    actor: AuthenticatedUser?,
    permission: Permission,
    overrideApproval: OverrideApproval?
  ) {
    if (actor == null) {
      throw SecurityException("No active staff session. Please sign in with your PIN.")
    }
    if (hasPermission(actor, permission)) return

    val validOverride = actor.isActive &&
      actor.role != UserRole.CHEF_KITCHEN &&
      permission in OVERRIDEABLE_PERMISSIONS &&
      overrideApproval != null &&
      overrideApproval.permission == permission &&
      overrideApproval.approverRole.canAuthorizeOverrides &&
      overrideApproval.approverId.isNotBlank()

    if (!validOverride) {
      throw UnauthorizedActionException(actor.fullName, actor.role, permission)
    }
  }

  /**
   * Enforces strict user-management role protection:
   * - Only active Managers may create, edit, or deactivate staff accounts.
   * - Prevents non-Managers from creating, modifying, or deleting Manager accounts.
   */
  fun canModifyTargetUser(
    actor: AuthenticatedUser?,
    targetCurrentRole: UserRole?,
    targetNewRole: UserRole
  ): Boolean {
    if (!hasPermission(actor, Permission.MANAGE_USERS)) return false
    if (actor?.role != UserRole.MANAGER) {
      if (targetCurrentRole == UserRole.MANAGER || targetNewRole == UserRole.MANAGER) {
        return false
      }
    }
    return true
  }

  fun requireCanModifyTargetUser(
    actor: AuthenticatedUser?,
    targetCurrentRole: UserRole?,
    targetNewRole: UserRole
  ) {
    if (actor == null) {
      throw SecurityException("No active staff session. Please sign in with your PIN.")
    }
    if (!canModifyTargetUser(actor, targetCurrentRole, targetNewRole)) {
      throw UnauthorizedActionException(actor.fullName, actor.role, Permission.MANAGE_USERS)
    }
  }
}
