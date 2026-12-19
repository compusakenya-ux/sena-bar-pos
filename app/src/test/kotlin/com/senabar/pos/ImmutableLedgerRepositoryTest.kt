package com.senabar.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.TaskPermissions
import com.senabar.pos.core.security.UnauthorizedActionException
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.SenaBarCatalogSeed
import com.senabar.pos.data.local.SenaBarDatabase
import com.senabar.pos.data.local.entity.AuditActionType
import com.senabar.pos.data.local.entity.KitchenStatus
import com.senabar.pos.data.local.entity.PaymentMethod
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.data.local.entity.SaleStatus
import com.senabar.pos.data.local.entity.StockMovementType
import com.senabar.pos.data.local.entity.SyncEntityType
import com.senabar.pos.data.sync.SheetsRowMapper
import com.senabar.pos.domain.repository.CartLineInput
import com.senabar.pos.domain.repository.DefaultStaffSetup
import com.senabar.pos.domain.repository.PosRepository
import com.senabar.pos.domain.usecase.ReportsEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImmutableLedgerRepositoryTest {
  private lateinit var db: SenaBarDatabase
  private lateinit var repo: PosRepository
  private lateinit var reports: ReportsEngine

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, SenaBarDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repo = PosRepository(db, deviceId = "TEST-SENA-POS")
    reports = ReportsEngine(db)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun catalogSeedContainsAuthenticKenyanBeersSpiritsAndFoodItems() {
    val now = 1_750_000_000_000L
    val items = SenaBarCatalogSeed.starterProducts(now)

    assertTrue("Expected at least 60 curated bar & restaurant items, got ${items.size}", items.size >= 60)
    assertEquals("All starter SKUs must be unique", items.size, items.map { it.sku }.distinct().size)
    assertTrue("All starter items must have valid positive KES pricing", items.all { it.sellingPriceKes > it.buyingPriceKes && it.buyingPriceKes > 0.0 })
    assertTrue("All starter items must start available & active", items.all { it.isAvailable && it.isActive })

    val barItems = items.filter { it.station == ProductStation.BAR }
    val kitchenItems = items.filter { it.station == ProductStation.KITCHEN }
    assertTrue("Must have rich BAR catalog", barItems.size >= 35)
    assertTrue("Must have rich KITCHEN catalog", kitchenItems.size >= 25)

    // Verify iconic Kenyan beers, spirits, Nyama Choma & local restaurant dishes
    val names = items.map { it.name }
    listOf(
      "Tusker Lager 500ml",
      "White Cap Lager 500ml",
      "Balozi Lager 500ml",
      "Pilsner Lager 500ml",
      "Guinness Foreign Extra Stout 500ml",
      "Senator Keg (Mug 500ml)",
      "Manyatta Cider 330ml",
      "Chrome Vodka 750ml",
      "Kenya Cane Smooth 750ml",
      "Jameson Irish Whiskey (Tot)",
      "Dawa Cocktail (Kenyan Classic)",
      "Mbuzi Choma (1 Kg)",
      "Kuku Kienyeji (Full)",
      "Whole Tilapia Fry (Lake Victoria Style)",
      "Matumbo Fry & Ugali",
      "Chips Masala",
      "Mutura Platter"
    ).forEach { expected ->
      assertTrue("Missing expected Kenyan catalog item: $expected", names.any { it.contains(expected, ignoreCase = true) })
    }
  }

  @Test
  fun fullFourRoleHospitalityOrderKitchenVoidOverrideAndAuditWorkflow() = runTest {
    // 1. Setup Venue Branch with all 4 roles & authentic Kenyan catalog
    val manager = repo.setupBranchAndInitialManager(
      businessName = "Sena Lounge & Grill",
      businessType = "Bar & Grill",
      branchName = "Westlands Branch",
      branchCode = "WST",
      location = "Woodvale Grove, Nairobi",
      phone = "0712345678",
      tillOrPaybill = "554433",
      kraPin = "P051234567X",
      managerName = "Grace Wanjiku",
      managerPin = "2580",
      seedStarterCatalog = true,
      defaultStaff = DefaultStaffSetup(
        supervisorName = "Brian Otieno",
        supervisorPin = "3690",
        waiterName = "Faith Muthoni",
        waiterPin = "4826",
        chefName = "Chef Kamau",
        chefPin = "7410"
      )
    )

    val allUsers = db.userDao().getAllUsers()
    assertEquals(4, allUsers.size)

    val supervisorEntity = allUsers.first { it.role == UserRole.SUPERVISOR.name }
    val waiterEntity = allUsers.first { it.role == UserRole.WAITER.name }
    val chefEntity = allUsers.first { it.role == UserRole.CHEF_KITCHEN.name }

    val supervisor = repo.authenticateWithPin(supervisorEntity.id, "3690")!!
    val waiter = repo.authenticateWithPin(waiterEntity.id, "4826")!!
    val chef = repo.authenticateWithPin(chefEntity.id, "7410")!!

    assertEquals(UserRole.SUPERVISOR, supervisor.role)
    assertEquals(UserRole.WAITER, waiter.role)
    assertEquals(UserRole.CHEF_KITCHEN, chef.role)

    val tusker = db.productDao().getAllProducts().first { it.name == "Tusker Lager 500ml" }
    val mbuzi = db.productDao().getAllProducts().first { it.name == "Mbuzi Choma (1 Kg)" }
    val initialTuskerStock = tusker.stockQty
    val initialMbuziStock = mbuzi.stockQty

    // 2. Chef/Kitchen CANNOT take POS orders or view sales reports
    var chefPosBlocked = false
    try {
      repo.completeSale(chef, listOf(CartLineInput(tusker.id, 1.0)), PaymentMethod.CASH)
    } catch (_: UnauthorizedActionException) {
      chefPosBlocked = true
    }
    assertTrue("CHEF_KITCHEN must be blocked from taking POS sales", chefPosBlocked)

    var chefReportBlocked = false
    try {
      reports.getDailySalesReport(chef)
    } catch (_: UnauthorizedActionException) {
      chefReportBlocked = true
    }
    assertTrue("CHEF_KITCHEN must be blocked from sales reports", chefReportBlocked)

    // 3. Waiter places a mixed BAR + KITCHEN order for Table 4 via M-Pesa
    val order = repo.completeSale(
      actor = waiter,
      cartLines = listOf(
        CartLineInput(tusker.id, 2.0),
        CartLineInput(mbuzi.id, 1.0)
      ),
      paymentMethod = PaymentMethod.MPESA,
      tableOrTab = "Table 4",
      orderNotes = "Well done, extra kachumbari, cold Tusker",
      paymentRef = "SBA882199"
    )

    val expectedTotal = 2.0 * tusker.sellingPriceKes + mbuzi.sellingPriceKes
    assertEquals(SaleStatus.COMPLETED, order.sale.status)
    assertEquals(KitchenStatus.PENDING, order.sale.kitchenStatus)
    assertEquals("Table 4", order.sale.tableOrTab)
    assertEquals(expectedTotal, order.sale.totalKes, 0.001)
    assertEquals(initialTuskerStock - 2.0, db.productDao().getById(tusker.id)!!.stockQty, 0.001)
    assertEquals(initialMbuziStock - 1.0, db.productDao().getById(mbuzi.id)!!.stockQty, 0.001)

    // Verify receipt & KOT generation
    val receiptData = repo.buildReceiptData(order.sale.id)
    assertNotNull(receiptData)
    val plainReceipt = ReceiptFormatter.formatPlainText(receiptData!!)
    val kot = ReceiptFormatter.formatKitchenTicketPlainText(receiptData)
    assertTrue(plainReceipt.contains("Table 4"))
    assertTrue(plainReceipt.contains("SBA882199"))
    assertTrue(kot.contains("Mbuzi Choma"))
    assertFalse("KOT should only list KITCHEN items, not BAR beer", kot.contains("Tusker Lager"))

    // 4. Verify Kitchen Display System (KDS) feed & Chef-EXCLUSIVE lifecycle:
    //    PENDING -> PREPARING (In Process Cooking) -> READY (Approved for Pick Up) -> SERVED.
    //    Waiter, Supervisor, AND Manager must ALL be blocked from updating kitchen status!
    val kdsTickets = repo.observeKitchenOrders().first()
    assertEquals(1, kdsTickets.size)
    assertEquals(1, kdsTickets.first().kitchenItems.size)
    assertEquals(2, kdsTickets.first().allItems.size)

    for (nonChef in listOf(waiter, supervisor, manager)) {
      var nonChefKdsBlocked = false
      try {
        repo.updateKitchenOrderStatus(nonChef, order.sale.id, KitchenStatus.PREPARING)
      } catch (_: UnauthorizedActionException) {
        nonChefKdsBlocked = true
      }
      assertTrue("${nonChef.role} must be blocked from updating kitchen cooking/pickup status", nonChefKdsBlocked)
    }

    val preparing = repo.updateKitchenOrderStatus(chef, order.sale.id, KitchenStatus.PREPARING)
    assertEquals(KitchenStatus.PREPARING, preparing.kitchenStatus)
    val ready = repo.updateKitchenOrderStatus(chef, order.sale.id, KitchenStatus.READY)
    assertEquals(KitchenStatus.READY, ready.kitchenStatus)
    val served = repo.updateKitchenOrderStatus(chef, order.sale.id, KitchenStatus.SERVED)
    assertEquals(KitchenStatus.SERVED, served.kitchenStatus)

    // 5. Chef 86's (marks out of stock) Tilapia -> Waiter cannot order an 86'd dish
    val tilapia = db.productDao().getAllProducts().first { it.name.contains("Whole Tilapia Fry") }
    val eightySixed = repo.toggleItemAvailability(chef, tilapia.id, isAvailable = false, reason = "Fresh fish delivery delayed")
    assertFalse(eightySixed.isAvailable)

    var order86Blocked = false
    try {
      repo.completeSale(waiter, listOf(CartLineInput(tilapia.id, 1.0)), PaymentMethod.CASH)
    } catch (_: IllegalArgumentException) {
      order86Blocked = true
    }
    assertTrue("Ordering an 86'd menu item must be rejected", order86Blocked)

    // 6. Waiter CANNOT void directly, CAN void with verified Supervisor PIN override!
    var directVoidBlocked = false
    try {
      repo.voidSale(waiter, order.sale.id, "Guest changed mind")
    } catch (_: UnauthorizedActionException) {
      directVoidBlocked = true
    }
    assertTrue("WAITER direct void without PIN override must be blocked", directVoidBlocked)

    val overrideApproval = repo.verifySupervisorOrManagerOverride(
      actor = waiter,
      approverPin = "3690",
      permission = Permission.APPROVE_VOID_OR_REFUND,
      reason = "Duplicate table order entered by mistake"
    )
    assertNotNull("Supervisor PIN override must succeed", overrideApproval)

    val voided = repo.voidSale(
      actor = waiter,
      saleId = order.sale.id,
      reason = "Duplicate table order entered by mistake",
      overrideApproval = overrideApproval
    )
    assertEquals(SaleStatus.VOIDED, voided.status)
    assertEquals("Duplicate table order entered by mistake", voided.voidReason)
    assertTrue(voided.overrideApprovedBy!!.contains("Brian Otieno"))
    assertEquals(initialTuskerStock, db.productDao().getById(tusker.id)!!.stockQty, 0.001)
    assertEquals(initialMbuziStock, db.productDao().getById(mbuzi.id)!!.stockQty, 0.001)
    assertTrue(db.stockMovementDao().getAll().any { it.type == StockMovementType.SALE_VOID_RESTORE })

    // 7. Complete a bar-only order by Supervisor AND verify Manager can also initiate orders
    val barOrder = repo.completeSale(
      actor = supervisor,
      cartLines = listOf(CartLineInput(tusker.id, 3.0)),
      paymentMethod = PaymentMethod.CASH,
      tableOrTab = "Bar Counter"
    )
    assertEquals(KitchenStatus.NONE, barOrder.sale.kitchenStatus)

    val managerOrder = repo.completeSale(
      actor = manager,
      cartLines = listOf(CartLineInput(tusker.id, 1.0)),
      paymentMethod = PaymentMethod.CASH,
      tableOrTab = "VIP 1"
    )
    assertEquals(SaleStatus.COMPLETED, managerOrder.sale.status)
    assertEquals(KitchenStatus.NONE, managerOrder.sale.kitchenStatus)

    // Waiter sees ONLY their own shift order (the voided one), NOT Supervisor's or Manager's orders
    val waiterDaily = reports.getDailySalesReport(waiter)
    assertTrue(waiterDaily.isOwnShiftOnly)
    assertEquals(0, waiterDaily.completedCount)
    assertEquals(1, waiterDaily.voidedCount)
    assertEquals(1, waiterDaily.sales.size)

    // Supervisor sees full venue ShiftOperationsReport, but CANNOT access ManagerAnalyticsReport or adjustPrice
    val today = KesFormatter.todayDateKey()
    val shiftReport = reports.getShiftOperationsReport(supervisor, today, today)
    assertEquals(2, shiftReport.completedSalesCount)
    assertEquals(1, shiftReport.voidedSalesCount)
    assertEquals(4.0 * tusker.sellingPriceKes, shiftReport.barRevenueKes, 0.001)
    assertEquals(1, shiftReport.unavailableItems86d.size)

    var supervisorFinancialBlocked = false
    try {
      reports.getManagerAnalyticsReport(supervisor, today, today)
    } catch (_: UnauthorizedActionException) {
      supervisorFinancialBlocked = true
    }
    assertTrue("SUPERVISOR must be blocked from Manager financial/profit reports", supervisorFinancialBlocked)

    // Manager records expense, adjusts price, and views full ManagerAnalyticsReport
    repo.recordExpense(manager, "Bar Supplies", "Ice cubes & limes", 250.0, PaymentMethod.CASH)
    val repriced = repo.adjustPrice(
      actor = manager,
      productId = tusker.id,
      newSellingPriceKes = 320.0,
      newBuyingPriceKes = 215.0,
      reason = "EABL distributor price update"
    )
    assertEquals(320.0, repriced.sellingPriceKes, 0.001)

    val managerReport = reports.getManagerAnalyticsReport(manager, today, today)
    val expectedBarRev = 4.0 * tusker.sellingPriceKes
    val expectedBarCogs = 4.0 * tusker.buyingPriceKes
    assertEquals(expectedBarRev, managerReport.netRevenueKes, 0.001)
    assertEquals(expectedBarCogs, managerReport.costOfGoodsSoldKes, 0.001)
    assertEquals(expectedBarRev - expectedBarCogs, managerReport.grossProfitKes, 0.001)
    assertEquals(250.0, managerReport.totalExpensesKes, 0.001)
    assertEquals((expectedBarRev - expectedBarCogs) - 250.0, managerReport.netOperatingProfitKes, 0.001)

    // 8. Verify Append-Only Audit Log completeness, human readability & SHA-256 chain integrity
    val audit = db.auditTrailDao().getAllAscending()
    assertTrue(audit.any { it.actionType == AuditActionType.SALE_COMPLETED })
    assertTrue(audit.any { it.actionType == AuditActionType.KITCHEN_STATUS_CHANGED })
    assertTrue(audit.any { it.actionType == AuditActionType.ITEM_AVAILABILITY_CHANGED })
    assertTrue(audit.any { it.actionType == AuditActionType.OVERRIDE_APPROVED })
    assertTrue(audit.any { it.actionType == AuditActionType.SALE_VOIDED })
    assertTrue(audit.any { it.actionType == AuditActionType.SECURITY_DENIED })
    assertTrue(audit.any { it.actionType == AuditActionType.PRICE_ADJUSTED })
    assertTrue("Audit entries must be human-readable with no raw JSON", audit.none { it.details.contains("{\"") })

    val integrity = repo.verifyAuditLedgerIntegrity(manager)
    assertTrue("SHA-256 audit hash chain must verify cleanly", integrity.isValid)
    assertEquals(audit.size, integrity.totalChecked)
  }

  @Test
  fun sheetsRowMapperRoundTripsProductsAndUsersWithHospitalityFields() = runTest {
    val tabNames = SheetsRowMapper.ALL_TABS.map { it.tabName }
    listOf(
      SyncEntityType.BRANCH_SUMMARY,
      SyncEntityType.USER,
      SyncEntityType.PRODUCT,
      SyncEntityType.SALE,
      SyncEntityType.SALE_ITEM,
      SyncEntityType.STOCK_MOVEMENT,
      SyncEntityType.PRICE_HISTORY,
      SyncEntityType.EXPENSE,
      SyncEntityType.AUDIT_LOG
    ).forEach { expected ->
      assertTrue("Missing Google Sheets tab: $expected", expected in tabNames)
    }

    val sampleProduct = SenaBarCatalogSeed.starterProducts(1_750_000_000_000L)
      .first { it.station == ProductStation.KITCHEN }
      .copy(isAvailable = false)
    val roundTrippedProduct = SheetsRowMapper.productFromRow(SheetsRowMapper.toRow(sampleProduct))
    assertNotNull(roundTrippedProduct)
    assertEquals(sampleProduct.id, roundTrippedProduct!!.id)
    assertEquals(ProductStation.KITCHEN, roundTrippedProduct.station)
    assertFalse(roundTrippedProduct.isAvailable)
    assertEquals(sampleProduct.sellingPriceKes, roundTrippedProduct.sellingPriceKes, 0.001)

    val manager = repo.setupBranchAndInitialManager(
      businessName = "Sena Sports Bar",
      businessType = "Sports Bar",
      branchName = "Kisumu Pier",
      location = "Oginga Odinga St",
      phone = "0722000111",
      tillOrPaybill = "112233",
      managerName = "David Ochieng",
      managerPin = "8520",
      seedStarterCatalog = false
    )
    val chef = repo.createUser(
      actor = manager,
      fullName = "Chef Achieng",
      role = UserRole.CHEF_KITCHEN,
      pin = "9630",
      permissions = TaskPermissions.defaultFor(UserRole.CHEF_KITCHEN)
    )
    val roundTrippedChef = SheetsRowMapper.userFromRow(SheetsRowMapper.toRow(chef))
    assertNotNull(roundTrippedChef)
    assertEquals(UserRole.CHEF_KITCHEN.name, roundTrippedChef!!.role)
    assertTrue(roundTrippedChef.canToggleKitchenAvailability)
    assertFalse(roundTrippedChef.canVoidSales)
  }
}
