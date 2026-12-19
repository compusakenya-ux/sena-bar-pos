package com.senabar.pos.domain.usecase

import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.SenaBarDatabase
import com.senabar.pos.data.local.entity.ExpenseStatus
import com.senabar.pos.data.local.entity.PaymentMethod
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.data.local.entity.SaleEntity
import com.senabar.pos.data.local.entity.SaleStatus

data class DailySalesReport(
  val dateKey: String,
  val displayDate: String,
  val isOwnShiftOnly: Boolean,
  val waiterFilterName: String?,
  val completedCount: Int,
  val voidedCount: Int,
  val grossSalesKes: Double,
  val voidedSalesKes: Double,
  val netSalesKes: Double,
  val totalDiscountsKes: Double,
  val barRevenueKes: Double,
  val kitchenRevenueKes: Double,
  val cashTotalKes: Double,
  val mpesaTotalKes: Double,
  val cardTotalKes: Double,
  val splitTotalKes: Double,
  val openTabBalanceKes: Double,
  val sales: List<SaleEntity> // Includes BOTH completed & voided for full transparency
)

data class TopSellingProduct(
  val productName: String,
  val station: String,
  val unit: String,
  val quantitySold: Double,
  val revenueKes: Double,
  val grossProfitKes: Double
)

data class TopSellingItemSummary(
  val productName: String,
  val station: String,
  val unit: String,
  val quantitySold: Double,
  val revenueKes: Double
)

data class StaffPerformance(
  val waiterName: String,
  val completedSalesCount: Int,
  val voidedSalesCount: Int,
  val netSalesKes: Double
)

/**
 * Shift & Floor Operations report for Supervisors & Managers — intentionally omits buying cost
 * and net profit margin secrets so Supervisors stay within their security boundary.
 */
data class ShiftOperationsReport(
  val startDateKey: String,
  val endDateKey: String,
  val completedSalesCount: Int,
  val voidedSalesCount: Int,
  val netRevenueKes: Double,
  val voidedTotalKes: Double,
  val totalDiscountsKes: Double,
  val barRevenueKes: Double,
  val kitchenRevenueKes: Double,
  val cashKes: Double,
  val mpesaKes: Double,
  val cardKes: Double,
  val splitKes: Double,
  val outstandingTabsKes: Double,
  val lowStockProducts: List<ProductEntity>,
  val unavailableItems86d: List<ProductEntity>,
  val topItems: List<TopSellingItemSummary>,
  val staffPerformance: List<StaffPerformance>
)

/**
 * Full Financial, Cost, Gross Margin & Net Profit Analytics Report — strictly MANAGER only.
 */
data class ManagerAnalyticsReport(
  val startDateKey: String,
  val endDateKey: String,
  val completedSalesCount: Int,
  val voidedSalesCount: Int,
  val netRevenueKes: Double,
  val voidedTotalKes: Double,
  val totalDiscountsKes: Double,
  val barRevenueKes: Double,
  val kitchenRevenueKes: Double,
  val barGrossProfitKes: Double,
  val kitchenGrossProfitKes: Double,
  val costOfGoodsSoldKes: Double,
  val grossProfitKes: Double,
  val grossMarginPercent: Double,
  val totalExpensesKes: Double,
  val netOperatingProfitKes: Double,
  val cashKes: Double,
  val mpesaKes: Double,
  val cardKes: Double,
  val splitKes: Double,
  val outstandingTabsKes: Double,
  val inventoryCostValueKes: Double,
  val inventoryRetailValueKes: Double,
  val lowStockProducts: List<ProductEntity>,
  val unavailableItems86d: List<ProductEntity>,
  val topProducts: List<TopSellingProduct>,
  val staffPerformance: List<StaffPerformance>
)

/**
 * 4-Role Gated Reports Engine for SENA-BAR v1.2:
 * - CHEF_KITCHEN: Blocked from all sales & financial reports.
 * - WAITER: Strictly scoped to TODAY's own shift sales only.
 * - SUPERVISOR: Shift & Staff Operations Report (no buying costs / net profit secrets).
 * - MANAGER: Full Financial, COGS, Bar vs Kitchen Margin, Valuation, Expenses & Staff reports.
 */
class ReportsEngine(private val db: SenaBarDatabase) {

  suspend fun getDailySalesReport(
    actor: AuthenticatedUser,
    requestedDateKey: String = KesFormatter.todayDateKey()
  ): DailySalesReport {
    val isWaiterScoped = actor.role == UserRole.WAITER
    if (isWaiterScoped) {
      AuthorizationGuard.requirePermission(actor, Permission.VIEW_OWN_SHIFT_SALES)
    } else {
      AuthorizationGuard.requirePermission(actor, Permission.VIEW_SHIFT_REPORTS)
    }

    val effectiveDateKey = if (isWaiterScoped) KesFormatter.todayDateKey() else requestedDateKey
    val sales = if (isWaiterScoped) {
      db.saleDao().getSalesForDateAndWaiter(effectiveDateKey, actor.id)
    } else {
      db.saleDao().getSalesForDate(effectiveDateKey)
    }

    val completed = sales.filter { it.status == SaleStatus.COMPLETED }
    val voided = sales.filter { it.status == SaleStatus.VOIDED }

    val completedIds = completed.map { it.id }
    val completedItems = if (completedIds.isEmpty()) {
      emptyList()
    } else {
      db.saleDao().getItemsForSales(completedIds)
    }

    val barRev = completedItems
      .filter { it.station.equals(ProductStation.BAR, ignoreCase = true) }
      .sumOf { it.lineTotalKes }
    val kitchenRev = completedItems
      .filter { it.station.equals(ProductStation.KITCHEN, ignoreCase = true) }
      .sumOf { it.lineTotalKes }

    val netSales = completed.sumOf { it.totalKes }
    val voidedTotal = voided.sumOf { it.totalKes }

    return DailySalesReport(
      dateKey = effectiveDateKey,
      displayDate = KesFormatter.displayDate(effectiveDateKey),
      isOwnShiftOnly = isWaiterScoped,
      waiterFilterName = if (isWaiterScoped) actor.fullName else null,
      completedCount = completed.size,
      voidedCount = voided.size,
      grossSalesKes = netSales + voidedTotal,
      voidedSalesKes = voidedTotal,
      netSalesKes = netSales,
      totalDiscountsKes = completed.sumOf { it.discountKes },
      barRevenueKes = barRev,
      kitchenRevenueKes = kitchenRev,
      cashTotalKes = completed.filter { it.paymentMethod == PaymentMethod.CASH }.sumOf { it.totalKes },
      mpesaTotalKes = completed.filter { it.paymentMethod == PaymentMethod.MPESA }.sumOf { it.totalKes },
      cardTotalKes = completed.filter { it.paymentMethod == PaymentMethod.CARD }.sumOf { it.totalKes },
      splitTotalKes = completed.filter { it.paymentMethod == PaymentMethod.SPLIT }.sumOf { it.totalKes },
      openTabBalanceKes = completed.sumOf { it.balanceDueKes },
      sales = sales
    )
  }

  suspend fun getShiftOperationsReport(
    actor: AuthenticatedUser,
    startDateKey: String = KesFormatter.todayDateKey(),
    endDateKey: String = startDateKey
  ): ShiftOperationsReport {
    AuthorizationGuard.requirePermission(actor, Permission.VIEW_SHIFT_REPORTS)

    val startMillis = KesFormatter.startOfDayMillis(startDateKey)
    val endMillis = KesFormatter.endOfDayMillis(endDateKey)

    val sales = db.saleDao().getSalesInRange(startMillis, endMillis)
    val completed = sales.filter { it.status == SaleStatus.COMPLETED }
    val voided = sales.filter { it.status == SaleStatus.VOIDED }

    val completedSaleIds = completed.map { it.id }
    val completedItems = if (completedSaleIds.isEmpty()) {
      emptyList()
    } else {
      db.saleDao().getItemsForSales(completedSaleIds)
    }

    val barRev = completedItems
      .filter { it.station.equals(ProductStation.BAR, ignoreCase = true) }
      .sumOf { it.lineTotalKes }
    val kitchenRev = completedItems
      .filter { it.station.equals(ProductStation.KITCHEN, ignoreCase = true) }
      .sumOf { it.lineTotalKes }

    val activeProducts = db.productDao().getAllProducts().filter { it.isActive }
    val lowStock = activeProducts.filter { it.stockQty <= it.lowStockThreshold }.sortedBy { it.stockQty }
    val unavailable86d = activeProducts.filter { !it.isAvailable }.sortedBy { it.name }

    val topItems = completedItems
      .groupBy { it.productId }
      .values
      .map { group ->
        val first = group.first()
        TopSellingItemSummary(
          productName = first.productName,
          station = first.station,
          unit = first.unit,
          quantitySold = group.sumOf { it.quantity },
          revenueKes = group.sumOf { it.lineTotalKes }
        )
      }
      .sortedByDescending { it.revenueKes }
      .take(10)

    val staff = buildStaffPerformance(sales)
    val outstandingTabs = db.saleDao().getAllSales()
      .filter { it.status == SaleStatus.COMPLETED && it.balanceDueKes > 0.0 }
      .sumOf { it.balanceDueKes }

    return ShiftOperationsReport(
      startDateKey = startDateKey,
      endDateKey = endDateKey,
      completedSalesCount = completed.size,
      voidedSalesCount = voided.size,
      netRevenueKes = completed.sumOf { it.totalKes },
      voidedTotalKes = voided.sumOf { it.totalKes },
      totalDiscountsKes = completed.sumOf { it.discountKes },
      barRevenueKes = barRev,
      kitchenRevenueKes = kitchenRev,
      cashKes = completed.filter { it.paymentMethod == PaymentMethod.CASH }.sumOf { it.totalKes },
      mpesaKes = completed.filter { it.paymentMethod == PaymentMethod.MPESA }.sumOf { it.totalKes },
      cardKes = completed.filter { it.paymentMethod == PaymentMethod.CARD }.sumOf { it.totalKes },
      splitKes = completed.filter { it.paymentMethod == PaymentMethod.SPLIT }.sumOf { it.totalKes },
      outstandingTabsKes = outstandingTabs,
      lowStockProducts = lowStock,
      unavailableItems86d = unavailable86d,
      topItems = topItems,
      staffPerformance = staff
    )
  }

  suspend fun getManagerAnalyticsReport(
    actor: AuthenticatedUser,
    startDateKey: String,
    endDateKey: String
  ): ManagerAnalyticsReport {
    AuthorizationGuard.requirePermission(actor, Permission.VIEW_FINANCIAL_PROFIT_REPORTS)

    val startMillis = KesFormatter.startOfDayMillis(startDateKey)
    val endMillis = KesFormatter.endOfDayMillis(endDateKey)

    val sales = db.saleDao().getSalesInRange(startMillis, endMillis)
    val completed = sales.filter { it.status == SaleStatus.COMPLETED }
    val voided = sales.filter { it.status == SaleStatus.VOIDED }

    val completedSaleIds = completed.map { it.id }
    val completedItems = if (completedSaleIds.isEmpty()) {
      emptyList()
    } else {
      db.saleDao().getItemsForSales(completedSaleIds)
    }

    val barItems = completedItems.filter { it.station.equals(ProductStation.BAR, ignoreCase = true) }
    val kitchenItems = completedItems.filter { it.station.equals(ProductStation.KITCHEN, ignoreCase = true) }

    val barRev = barItems.sumOf { it.lineTotalKes }
    val kitchenRev = kitchenItems.sumOf { it.lineTotalKes }
    val barCogs = barItems.sumOf { it.buyingPriceSnapshotKes * it.quantity }
    val kitchenCogs = kitchenItems.sumOf { it.buyingPriceSnapshotKes * it.quantity }

    val netRevenue = completed.sumOf { it.totalKes }
    val cogs = completedItems.sumOf { it.buyingPriceSnapshotKes * it.quantity }
    val grossProfit = netRevenue - cogs
    val marginPct = if (netRevenue > 0.0) (grossProfit / netRevenue) * 100.0 else 0.0

    val expenses = db.expenseDao().getInRange(startMillis, endMillis)
      .filter { it.status == ExpenseStatus.RECORDED }
    val totalExpenses = expenses.sumOf { it.amountKes }

    val activeProducts = db.productDao().getAllProducts().filter { it.isActive }
    val inventoryCost = activeProducts.sumOf { it.buyingPriceKes * it.stockQty }
    val inventoryRetail = activeProducts.sumOf { it.sellingPriceKes * it.stockQty }
    val lowStock = activeProducts.filter { it.stockQty <= it.lowStockThreshold }.sortedBy { it.stockQty }
    val unavailable86d = activeProducts.filter { !it.isAvailable }.sortedBy { it.name }

    val topProducts = completedItems
      .groupBy { it.productId }
      .values
      .map { group ->
        val first = group.first()
        val qty = group.sumOf { it.quantity }
        val rev = group.sumOf { it.lineTotalKes }
        val cost = group.sumOf { it.buyingPriceSnapshotKes * it.quantity }
        TopSellingProduct(
          productName = first.productName,
          station = first.station,
          unit = first.unit,
          quantitySold = qty,
          revenueKes = rev,
          grossProfitKes = rev - cost
        )
      }
      .sortedByDescending { it.revenueKes }
      .take(10)

    val staff = buildStaffPerformance(sales)
    val outstandingTabs = db.saleDao().getAllSales()
      .filter { it.status == SaleStatus.COMPLETED && it.balanceDueKes > 0.0 }
      .sumOf { it.balanceDueKes }

    return ManagerAnalyticsReport(
      startDateKey = startDateKey,
      endDateKey = endDateKey,
      completedSalesCount = completed.size,
      voidedSalesCount = voided.size,
      netRevenueKes = netRevenue,
      voidedTotalKes = voided.sumOf { it.totalKes },
      totalDiscountsKes = completed.sumOf { it.discountKes },
      barRevenueKes = barRev,
      kitchenRevenueKes = kitchenRev,
      barGrossProfitKes = barRev - barCogs,
      kitchenGrossProfitKes = kitchenRev - kitchenCogs,
      costOfGoodsSoldKes = cogs,
      grossProfitKes = grossProfit,
      grossMarginPercent = marginPct,
      totalExpensesKes = totalExpenses,
      netOperatingProfitKes = grossProfit - totalExpenses,
      cashKes = completed.filter { it.paymentMethod == PaymentMethod.CASH }.sumOf { it.totalKes },
      mpesaKes = completed.filter { it.paymentMethod == PaymentMethod.MPESA }.sumOf { it.totalKes },
      cardKes = completed.filter { it.paymentMethod == PaymentMethod.CARD }.sumOf { it.totalKes },
      splitKes = completed.filter { it.paymentMethod == PaymentMethod.SPLIT }.sumOf { it.totalKes },
      outstandingTabsKes = outstandingTabs,
      inventoryCostValueKes = inventoryCost,
      inventoryRetailValueKes = inventoryRetail,
      lowStockProducts = lowStock,
      unavailableItems86d = unavailable86d,
      topProducts = topProducts,
      staffPerformance = staff
    )
  }

  private fun buildStaffPerformance(sales: List<SaleEntity>): List<StaffPerformance> =
    sales.groupBy { it.waiterName }
      .map { (name, list) ->
        val comp = list.filter { it.status == SaleStatus.COMPLETED }
        val voided = list.filter { it.status == SaleStatus.VOIDED }
        StaffPerformance(
          waiterName = name,
          completedSalesCount = comp.size,
          voidedSalesCount = voided.size,
          netSalesKes = comp.sumOf { it.totalKes }
        )
      }
      .sortedByDescending { it.netSalesKes }
}
