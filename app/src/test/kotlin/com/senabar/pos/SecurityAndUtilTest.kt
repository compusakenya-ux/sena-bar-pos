package com.senabar.pos

import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.OverrideApproval
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.PinCandidate
import com.senabar.pos.core.security.PinHasher
import com.senabar.pos.core.security.SessionManager
import com.senabar.pos.core.security.TaskPermissions
import com.senabar.pos.core.security.UnauthorizedActionException
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.AuditHashChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndUtilTest {

  private val manager = AuthenticatedUser(
    id = "u-mgr",
    fullName = "Samuel Njoroge",
    role = UserRole.MANAGER,
    permissions = TaskPermissions.defaultFor(UserRole.MANAGER),
    isActive = true
  )

  private val supervisor = AuthenticatedUser(
    id = "u-sup",
    fullName = "Faith Wambui",
    role = UserRole.SUPERVISOR,
    permissions = TaskPermissions.defaultFor(UserRole.SUPERVISOR),
    isActive = true
  )

  private val waiter = AuthenticatedUser(
    id = "u-wtr",
    fullName = "Kevin Otieno",
    role = UserRole.WAITER,
    permissions = TaskPermissions.defaultFor(UserRole.WAITER),
    isActive = true
  )

  private val chef = AuthenticatedUser(
    id = "u-kds",
    fullName = "Chef Hassan Ali",
    role = UserRole.CHEF_KITCHEN,
    permissions = TaskPermissions.defaultFor(UserRole.CHEF_KITCHEN),
    isActive = true
  )

  @Test
  fun fourBarAndRestaurantRolesExistAndParseCleanly() {
    assertEquals(4, UserRole.entries.size)
    assertEquals(
      listOf(UserRole.MANAGER, UserRole.SUPERVISOR, UserRole.WAITER, UserRole.CHEF_KITCHEN),
      UserRole.entries
    )
    assertEquals(UserRole.MANAGER, UserRole.fromString("manager"))
    assertEquals(UserRole.SUPERVISOR, UserRole.fromString("SUPERVISOR"))
    assertEquals(UserRole.WAITER, UserRole.fromString("waiter"))
    assertEquals(UserRole.CHEF_KITCHEN, UserRole.fromString("CHEF_KITCHEN"))
    assertEquals(UserRole.CHEF_KITCHEN, UserRole.fromString("chef"))
    assertEquals(UserRole.WAITER, UserRole.fromString("unknown_role"))
  }

  @Test
  fun managerHasAllBusinessPermissionsExceptChefOnlyKitchenStatusAndCanManageAnyRole() {
    Permission.entries.forEach { perm ->
      if (perm == Permission.UPDATE_KITCHEN_STATUS) {
        assertFalse("Manager must NOT have Chef-exclusive $perm", AuthorizationGuard.hasPermission(manager, perm))
      } else {
        assertTrue("Manager must have $perm", AuthorizationGuard.hasPermission(manager, perm))
      }
    }
    UserRole.entries.forEach { targetRole ->
      assertTrue(AuthorizationGuard.canModifyTargetUser(manager, targetRole, targetRole))
    }
    assertTrue(manager.canAuthorizeOverrides)
  }

  @Test
  fun supervisorPermissionsRespectFloorBoundary() {
    // Allowed floor & shift operations (KDS is read-only; Chef/Kitchen owns UPDATE_KITCHEN_STATUS)
    val allowed = listOf(
      Permission.TAKE_ORDERS,
      Permission.PROCESS_PAYMENT,
      Permission.PRINT_RECEIPT,
      Permission.VIEW_MENU_AND_STOCK,
      Permission.VIEW_KITCHEN_QUEUE,
      Permission.TOGGLE_ITEM_AVAILABILITY,
      Permission.APPROVE_VOID_OR_REFUND,
      Permission.APPLY_DISCOUNT,
      Permission.RECEIVE_AND_ADJUST_STOCK,
      Permission.MANAGE_MENU_ITEMS,
      Permission.RECORD_EXPENSE,
      Permission.VIEW_OWN_SHIFT_SALES,
      Permission.VIEW_SHIFT_REPORTS,
      Permission.VIEW_AUDIT_TRAIL
    )
    allowed.forEach { perm ->
      assertTrue("Supervisor should have $perm", AuthorizationGuard.hasPermission(supervisor, perm))
    }

    // Strictly blocked Chef-only KDS status & Manager-only secrets/config (even if task flags tampered)
    val escalatedSupervisor = supervisor.copy(
      permissions = TaskPermissions.defaultFor(UserRole.MANAGER)
    )
    val denied = listOf(
      Permission.UPDATE_KITCHEN_STATUS,
      Permission.ADJUST_PRICES,
      Permission.VIEW_FINANCIAL_PROFIT_REPORTS,
      Permission.VIEW_COST_PRICES,
      Permission.MANAGE_USERS,
      Permission.MANAGE_BRANCH_AND_SYNC
    )
    denied.forEach { perm ->
      assertFalse("Supervisor must NOT have $perm", AuthorizationGuard.hasPermission(supervisor, perm))
      assertFalse("Tampered Supervisor must NOT have $perm", AuthorizationGuard.hasPermission(escalatedSupervisor, perm))
    }
    assertFalse(AuthorizationGuard.canModifyTargetUser(supervisor, UserRole.MANAGER, UserRole.WAITER))
    assertFalse(AuthorizationGuard.canModifyTargetUser(supervisor, null, UserRole.MANAGER))
    assertTrue(supervisor.canAuthorizeOverrides)
  }

  @Test
  fun onlyChefKitchenCanUpdateKitchenStatusWhileOtherRolesTakeOrders() {
    // Chef / Kitchen is the ONLY role permitted to update cooking / pickup status and cannot take POS orders
    assertTrue(AuthorizationGuard.hasPermission(chef, Permission.UPDATE_KITCHEN_STATUS))
    assertTrue(AuthorizationGuard.hasPermission(chef, Permission.VIEW_KITCHEN_QUEUE))
    assertFalse(AuthorizationGuard.hasPermission(chef, Permission.TAKE_ORDERS))
    AuthorizationGuard.requirePermission(chef, Permission.UPDATE_KITCHEN_STATUS)

    var chefOrderDenied = false
    try {
      AuthorizationGuard.requirePermission(chef, Permission.TAKE_ORDERS)
    } catch (e: UnauthorizedActionException) {
      chefOrderDenied = true
      assertEquals(UserRole.CHEF_KITCHEN, e.actorRole)
      assertEquals(Permission.TAKE_ORDERS, e.permission)
    }
    assertTrue("Chef/Kitchen must be blocked from TAKE_ORDERS", chefOrderDenied)

    // Manager, Supervisor, and Waiter can ALL initiate orders & view KDS read-only,
    // and are ALL strictly denied UPDATE_KITCHEN_STATUS (no override bypass allowed either)
    listOf(manager, supervisor, waiter).forEach { nonChef ->
      assertTrue("${nonChef.role} must be able to TAKE_ORDERS", AuthorizationGuard.hasPermission(nonChef, Permission.TAKE_ORDERS))
      assertTrue("${nonChef.role} must have read-only VIEW_KITCHEN_QUEUE", AuthorizationGuard.hasPermission(nonChef, Permission.VIEW_KITCHEN_QUEUE))
      assertFalse("${nonChef.role} must be denied UPDATE_KITCHEN_STATUS", AuthorizationGuard.hasPermission(nonChef, Permission.UPDATE_KITCHEN_STATUS))
      assertFalse("${nonChef.role} cannot bypass UPDATE_KITCHEN_STATUS via override", AuthorizationGuard.requiresOverrideFor(nonChef, Permission.UPDATE_KITCHEN_STATUS))

      var thrown = false
      try {
        AuthorizationGuard.requirePermission(nonChef, Permission.UPDATE_KITCHEN_STATUS)
      } catch (e: UnauthorizedActionException) {
        thrown = true
        assertEquals(nonChef.role, e.actorRole)
        assertEquals(Permission.UPDATE_KITCHEN_STATUS, e.permission)
      }
      assertTrue("requirePermission(UPDATE_KITCHEN_STATUS) must throw for ${nonChef.role}", thrown)
    }
  }

  @Test
  fun waiterPermissionsEnforceFrontOfHouseBoundaryAndRequireOverrideForVoids() {
    val allowed = listOf(
      Permission.TAKE_ORDERS,
      Permission.PROCESS_PAYMENT,
      Permission.PRINT_RECEIPT,
      Permission.VIEW_MENU_AND_STOCK,
      Permission.VIEW_KITCHEN_QUEUE,
      Permission.VIEW_OWN_SHIFT_SALES
    )
    allowed.forEach { perm ->
      assertTrue("Waiter should have $perm", AuthorizationGuard.hasPermission(waiter, perm))
    }

    val denied = Permission.entries.filterNot { it in allowed }
    denied.forEach { perm ->
      assertFalse("Waiter must NOT have $perm", AuthorizationGuard.hasPermission(waiter, perm))
    }

    // Waiter needs Supervisor/Manager override for voids & discounts
    assertTrue(AuthorizationGuard.requiresOverrideFor(waiter, Permission.APPROVE_VOID_OR_REFUND))
    assertTrue(AuthorizationGuard.requiresOverrideFor(waiter, Permission.APPLY_DISCOUNT))
    assertFalse(AuthorizationGuard.requiresOverrideFor(waiter, Permission.MANAGE_USERS))
    assertFalse(waiter.canAuthorizeOverrides)

    var thrown = false
    try {
      AuthorizationGuard.requirePermission(waiter, Permission.APPROVE_VOID_OR_REFUND)
    } catch (e: UnauthorizedActionException) {
      thrown = true
      assertEquals(UserRole.WAITER, e.actorRole)
      assertEquals(Permission.APPROVE_VOID_OR_REFUND, e.permission)
    }
    assertTrue(thrown)
  }

  @Test
  fun chefKitchenPermissionsRestrictedStrictlyToKdsAndMenu86() {
    val allowed = listOf(
      Permission.VIEW_KITCHEN_QUEUE,
      Permission.UPDATE_KITCHEN_STATUS,
      Permission.TOGGLE_ITEM_AVAILABILITY,
      Permission.VIEW_MENU_AND_STOCK
    )
    allowed.forEach { perm ->
      assertTrue("Chef/Kitchen should have $perm", AuthorizationGuard.hasPermission(chef, perm))
    }

    val denied = Permission.entries.filterNot { it in allowed }
    denied.forEach { perm ->
      assertFalse("Chef/Kitchen must NOT have $perm", AuthorizationGuard.hasPermission(chef, perm))
    }
    assertFalse(chef.canAuthorizeOverrides)
    assertFalse(AuthorizationGuard.requiresOverrideFor(chef, Permission.APPROVE_VOID_OR_REFUND))
  }

  @Test
  fun inactiveUserDeniedAllPermissions() {
    val inactiveManager = manager.copy(isActive = false)
    Permission.entries.forEach { perm ->
      assertFalse(AuthorizationGuard.hasPermission(inactiveManager, perm))
    }
    assertFalse(inactiveManager.canAuthorizeOverrides)
  }

  @Test
  fun pinHasherSaltsVerifiesAndFlagsWeakPins() {
    val hash1 = PinHasher.hashPin("7492")
    val hash2 = PinHasher.hashPin("7492")
    assertNotEquals("Salted hashes must differ for same PIN", hash1, hash2)
    assertTrue(PinHasher.verifyPin("7492", hash1))
    assertTrue(PinHasher.verifyPin("7492", hash2))
    assertFalse(PinHasher.verifyPin("7493", hash1))
    assertFalse(PinHasher.verifyPin("0000", hash1))
    assertFalse(PinHasher.isValidPinFormat("123"))
    assertFalse(PinHasher.isValidPinFormat("1234567"))
    assertFalse(PinHasher.isValidPinFormat("12a4"))
    assertTrue(PinHasher.isValidPinFormat("482910"))
    assertTrue(PinHasher.isWeakPin("1234"))
    assertTrue(PinHasher.isWeakPin("0000"))
    assertFalse(PinHasher.isWeakPin("7492"))
  }

  @Test
  fun overridePinVerificationAllowsSupervisorAndManagerButRejectsWaiterAndChef() {
    val mgrHash = PinHasher.hashPin("8841")
    val supHash = PinHasher.hashPin("5529")
    val wtrHash = PinHasher.hashPin("3317")
    val chefHash = PinHasher.hashPin("6642")

    val candidates = listOf(
      PinCandidate(manager, mgrHash),
      PinCandidate(supervisor, supHash),
      PinCandidate(waiter, wtrHash),
      PinCandidate(chef, chefHash)
    )

    // Supervisor PIN approves Waiter void
    val supApproval = AuthorizationGuard.verifyOverridePin(
      pin = "5529",
      permission = Permission.APPROVE_VOID_OR_REFUND,
      candidates = candidates,
      reason = "Guest switched from Tusker to Guinness",
      nowMillis = 10_000L
    )
    assertNotNull(supApproval)
    assertEquals(supervisor.id, supApproval!!.approverId)
    assertEquals(UserRole.SUPERVISOR, supApproval.approverRole)
    AuthorizationGuard.requirePermissionOrOverride(waiter, Permission.APPROVE_VOID_OR_REFUND, supApproval)

    // Manager PIN approves Waiter discount
    val mgrApproval = AuthorizationGuard.verifyOverridePin(
      pin = "8841",
      permission = Permission.APPLY_DISCOUNT,
      candidates = candidates,
      reason = "VIP Lounge birthday comp"
    )
    assertNotNull(mgrApproval)
    assertEquals(UserRole.MANAGER, mgrApproval!!.approverRole)
    AuthorizationGuard.requirePermissionOrOverride(waiter, Permission.APPLY_DISCOUNT, mgrApproval)

    // Waiter & Chef PINs must NOT grant override
    assertNull(
      AuthorizationGuard.verifyOverridePin("3317", Permission.APPROVE_VOID_OR_REFUND, candidates, "Self void")
    )
    assertNull(
      AuthorizationGuard.verifyOverridePin("6642", Permission.APPROVE_VOID_OR_REFUND, candidates, "Chef void")
    )

    // Wrong permission in override must be rejected
    val wrongPermOverride = OverrideApproval(
      approverId = supervisor.id,
      approverName = supervisor.fullName,
      approverRole = UserRole.SUPERVISOR,
      permission = Permission.APPLY_DISCOUNT,
      reason = "Discount only"
    )
    var rejected = false
    try {
      AuthorizationGuard.requirePermissionOrOverride(waiter, Permission.APPROVE_VOID_OR_REFUND, wrongPermOverride)
    } catch (_: UnauthorizedActionException) {
      rejected = true
    }
    assertTrue(rejected)
  }

  @Test
  fun sessionManagerEnforcesLockoutBackoffAndRoleAwareInactivityTimeout() {
    var now = 1_000_000L
    val session = SessionManager(clock = { now }, maxAttemptsBeforeLockout = 5)

    // 4 failed attempts -> not locked yet
    repeat(4) {
      val state = session.recordFailedLoginAttempt()
      assertFalse(state.isLocked(now))
    }
    assertFalse(session.isLoginLocked())

    // 5th failed attempt -> 30s lockout
    val locked5 = session.recordFailedLoginAttempt()
    assertTrue(locked5.isLocked(now))
    assertEquals(30L, session.remainingLockoutSeconds())

    // Advance 31s -> unlocked
    now += 31_000L
    assertFalse(session.isLoginLocked())

    // 6th consecutive failure -> 60s exponential backoff
    val locked6 = session.recordFailedLoginAttempt()
    assertTrue(locked6.isLocked(now))
    assertEquals(60L, session.remainingLockoutSeconds())

    // Successful sign-in resets failed attempts
    now += 61_000L
    session.signIn(waiter)
    assertEquals(waiter, session.currentUser.value)
    assertEquals(0, session.lockoutState.value.failedAttempts)

    // Role-aware inactivity timeout: Waiter = 5 min
    now += 4 * 60_000L
    assertFalse(session.enforceInactivityTimeout())
    assertEquals(waiter, session.currentUser.value)

    now += 60_000L // total 5 min idle
    assertTrue(session.enforceInactivityTimeout())
    assertNull(session.currentUser.value)

    // Chef/Kitchen = 30 min timeout
    session.quickSwitchUser(chef)
    now += 20 * 60_000L
    assertFalse(session.enforceInactivityTimeout())
    assertEquals(chef, session.currentUser.value)

    now += 10 * 60_000L
    assertTrue(session.enforceInactivityTimeout())
    assertNull(session.currentUser.value)
  }

  @Test
  fun auditHashChainCoversHospitalityEventsAndDetectsTampering() {
    val events = listOf(
      Triple(AuditHashChain.EventCategory.USER_LOGIN, "Users", "Waiter Kevin logged in"),
      Triple(AuditHashChain.EventCategory.LOGIN_FAILED, "Users", "Invalid PIN attempt #1"),
      Triple(AuditHashChain.EventCategory.SALE_COMPLETED, "Sales", "Table 4 order KES 3,450.00"),
      Triple(AuditHashChain.EventCategory.KITCHEN_STATUS_CHANGED, "Sales", "Table 4 PENDING -> PREPARING"),
      Triple(AuditHashChain.EventCategory.ITEM_AVAILABILITY_CHANGED, "Products", "Mbuzi Choma marked 86'd"),
      Triple(AuditHashChain.EventCategory.OVERRIDE_APPROVED, "Sales", "Supervisor Faith approved void"),
      Triple(AuditHashChain.EventCategory.SALE_VOIDED, "Sales", "Table 4 order voided"),
      Triple(AuditHashChain.EventCategory.PRICE_ADJUSTED, "Products", "Tusker Lager 500ml KES 300 -> 320"),
      Triple(AuditHashChain.EventCategory.USER_ROLE_CHANGED, "Users", "Promoted Kevin to SUPERVISOR"),
      Triple(AuditHashChain.EventCategory.SYNC_COMPLETED, "Sync", "Synced 10 rows to Google Sheets")
    )

    val chain = mutableListOf<AuditHashChain.ChainRecord>()
    var prev = AuditHashChain.GENESIS_HASH
    events.forEachIndexed { idx, (action, entity, summary) ->
      val seq = (idx + 1).toLong()
      val ts = 1_797_666_963_000L + seq * 1_000L
      val hash = AuditHashChain.computeHash(
        seqNo = seq,
        createdAt = ts,
        actionType = action,
        entityType = entity,
        entityId = "ref-$seq",
        actorId = "u-mgr",
        actorName = "Samuel Njoroge",
        actorRole = UserRole.MANAGER.displayName,
        summary = summary,
        details = "Verified hospitality action #$seq",
        reason = if (action == AuditHashChain.EventCategory.SALE_VOIDED) "Wrong table" else "",
        prevHash = prev
      )
      chain += AuditHashChain.ChainRecord(
        seqNo = seq,
        createdAt = ts,
        actionType = action,
        entityType = entity,
        entityId = "ref-$seq",
        actorId = "u-mgr",
        actorName = "Samuel Njoroge",
        actorRole = UserRole.MANAGER.displayName,
        summary = summary,
        details = "Verified hospitality action #$seq",
        reason = if (action == AuditHashChain.EventCategory.SALE_VOIDED) "Wrong table" else "",
        prevHash = prev,
        entryHash = hash
      )
      prev = hash
    }

    val ok = AuditHashChain.verifyRecords(chain)
    assertTrue(ok.isValid)
    assertEquals(events.size, ok.totalChecked)
    assertNull(ok.brokenAtSeqNo)

    // Tamper payload at entry #5 -> detected at seqNo 5
    val tamperedPayload = chain.toMutableList()
    tamperedPayload[4] = tamperedPayload[4].copy(summary = "Tampered kitchen event")
    val payloadCheck = AuditHashChain.verifyRecords(tamperedPayload)
    assertFalse(payloadCheck.isValid)
    assertEquals(5L, payloadCheck.brokenAtSeqNo)

    // Delete entry #3 -> prevHash mismatch detected at seqNo 4
    val deletedEntry = chain.filterNot { it.seqNo == 3L }
    val deleteCheck = AuditHashChain.verifyRecords(deletedEntry)
    assertFalse(deleteCheck.isValid)
    assertEquals(4L, deleteCheck.brokenAtSeqNo)
  }

  @Test
  fun kesFormatterAndBarReceiptFormatterFormatHospitalityReceiptAndKot() {
    assertEquals("KES 4,850.00", KesFormatter.format(4850.0))
    assertEquals("KES 4,850", KesFormatter.formatCompact(4850.0))
    assertEquals("KES 350.50", KesFormatter.formatCompact(350.5))
    assertEquals("SEN", KesFormatter.generateBranchCode("Sena Westlands"))
    assertEquals("12m", KesFormatter.formatElapsedMinutes(0L, 12 * 60_000L))
    assertEquals("1h 15m", KesFormatter.formatElapsedMinutes(0L, 75 * 60_000L))

    val receipt = ReceiptFormatter.ReceiptData(
      businessName = "Sena Lounge & Grill",
      businessType = "Bar & Grill",
      branchName = "Westlands Main",
      branchLocation = "Woodvale Grove, Nairobi",
      branchPhone = "0712345678",
      tillOrPaybill = "845210",
      kraPin = "P051234567K",
      customBranchNote = "Drink responsibly — Over 18 only",
      receiptNo = "SEN-20261219-0014",
      timestampMillis = 1_797_666_963_000L,
      tableOrTab = "Table 4",
      waiterName = "Kevin Otieno",
      paymentMethod = "Split",
      paymentRef = "UBK9M44120",
      splitPaymentDetails = "M-Pesa KES 2,000.00 + Cash KES 850.00",
      orderNotes = "Mbuzi well done, extra kachumbari, Tusker ice cold",
      kitchenStatus = "PENDING",
      lines = listOf(
        ReceiptFormatter.ReceiptLine("Tusker Lager 500ml", "500ml Bottle", 4.0, 350.0, 1400.0, "BAR"),
        ReceiptFormatter.ReceiptLine("Mbuzi Choma (1 Kg)", "1 Kg", 1.0, 1450.0, 1450.0, "KITCHEN")
      ),
      subtotalKes = 2850.0,
      discountKes = 0.0,
      totalKes = 2850.0,
      amountPaidKes = 2850.0,
      balanceDueKes = 0.0,
      isVoided = false
    )

    val expectedFooter = "Poughkeepsie Limited-All Rights Reserved"

    val plain = ReceiptFormatter.formatPlainText(receipt)
    assertTrue(plain.contains("SENA LOUNGE & GRILL"))
    assertTrue(plain.contains("Table/Tab: Table 4"))
    assertTrue(plain.contains("Waiter:    Kevin Otieno"))
    assertTrue(plain.contains("Payment:   Split"))
    assertTrue(plain.contains("M-Pesa/Ref: UBK9M44120"))
    assertTrue(plain.contains("Order Note: Mbuzi well done, extra kachumbari, Tusker ice cold"))
    assertTrue(plain.contains("[BAR] Tusker Lager 500ml"))
    assertTrue(plain.contains("[KITCHEN] Mbuzi Choma (1 Kg)"))
    assertTrue(plain.contains("KES 2,850.00"))
    assertEquals(expectedFooter, ReceiptFormatter.APP_BRAND_FOOTER)
    assertTrue(plain.contains(expectedFooter))
    assertTrue(plain.trimEnd().endsWith(expectedFooter))
    assertFalse("Plain receipt must not contain 'Powered by'", plain.contains("Powered by", ignoreCase = true))

    val html = ReceiptFormatter.formatHtml(receipt)
    assertTrue(html.contains("#15803D"))
    assertTrue(html.contains("Table 4"))
    assertTrue(html.contains("Kevin Otieno"))
    assertTrue(html.contains(expectedFooter))
    assertFalse("HTML receipt must not contain 'Powered by'", html.contains("Powered by", ignoreCase = true))

    val kot = ReceiptFormatter.formatKitchenTicketPlainText(receipt)
    assertTrue(kot.contains("KITCHEN ORDER TICKET"))
    assertTrue(kot.contains("Mbuzi Choma (1 Kg)"))
    assertFalse("KOT should exclude BAR items", kot.contains("Tusker Lager"))
    assertTrue(kot.contains("CHEF NOTE: Mbuzi well done, extra kachumbari, Tusker ice cold"))
    assertTrue(kot.contains(expectedFooter))
    assertTrue(kot.trimEnd().endsWith(expectedFooter))
    assertFalse("KOT must not contain 'Powered by'", kot.contains("Powered by", ignoreCase = true))
  }
}
