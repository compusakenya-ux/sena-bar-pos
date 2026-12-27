package com.senabar.pos.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.entity.ExpenseEntity
import com.senabar.pos.data.local.entity.ExpenseStatus
import com.senabar.pos.data.local.entity.PaymentMethod
import com.senabar.pos.data.local.entity.SaleStatus
import com.senabar.pos.domain.usecase.DailySalesReport
import com.senabar.pos.domain.usecase.ManagerAnalyticsReport
import com.senabar.pos.domain.usecase.ShiftOperationsReport
import com.senabar.pos.ui.theme.SenaBarTheme
import java.time.LocalDate

@Composable
fun ReportsScreen(
  user: AuthenticatedUser,
  dailyReport: DailySalesReport?,
  shiftReport: ShiftOperationsReport?,
  managerReport: ManagerAnalyticsReport?,
  expenses: List<ExpenseEntity>,
  onRefresh: (dailyDateKey: String, rangeDaysBack: Long) -> Unit,
  onViewReceipt: (String) -> Unit,
  onRecordExpense: (category: String, description: String, amountKes: Double, paymentMethod: String) -> Unit,
  onVoidExpense: (expenseId: String, reason: String) -> Unit
) {
  val canViewProfit = AuthorizationGuard.hasPermission(user, Permission.VIEW_FINANCIAL_PROFIT_REPORTS)
  val canViewShift = AuthorizationGuard.hasPermission(user, Permission.VIEW_SHIFT_REPORTS)
  val canRecordExpense = AuthorizationGuard.hasPermission(user, Permission.RECORD_EXPENSE)

  var selectedTab by remember(user.role) { mutableIntStateOf(0) }
  var selectedDateKey by remember { mutableStateOf(KesFormatter.todayDateKey()) }
  var rangeDays by remember { mutableLongStateOf(30L) }
  var showAddExpenseDialog by remember { mutableStateOf(false) }
  var expenseToVoid by remember { mutableStateOf<ExpenseEntity?>(null) }

  LaunchedEffect(user.id, selectedDateKey, rangeDays) {
    val effectiveDate = if (canViewShift) selectedDateKey else KesFormatter.todayDateKey()
    onRefresh(effectiveDate, rangeDays)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    when {
      canViewProfit -> {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
          Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Daily", maxLines = 1, overflow = TextOverflow.Ellipsis) })
          Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Profit", maxLines = 1, overflow = TextOverflow.Ellipsis) })
          Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Expenses", maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }
      }
      canViewShift -> {
        PrimaryTabRow(selectedTabIndex = selectedTab.coerceAtMost(1)) {
          Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Daily Sales", maxLines = 1, overflow = TextOverflow.Ellipsis) })
          Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Shift & Staff", maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }
      }
      else -> {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
              "My Shift Summary (Today Only)",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.Bold
            )
            Text(
              "Waiter role: shows your personal shift sales today. Venue-wide & profit reports require Supervisor or Manager access.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          }
        }
      }
    }

    when {
      selectedTab == 0 || !canViewShift -> {
        DailySalesReportTab(
          canPickDate = canViewShift,
          selectedDateKey = selectedDateKey,
          onSelectDateKey = { selectedDateKey = it },
          report = dailyReport,
          onViewReceipt = onViewReceipt
        )
      }
      canViewProfit && selectedTab == 1 -> {
        ManagerAnalyticsTab(
          rangeDays = rangeDays,
          onRangeChange = { rangeDays = it },
          report = managerReport
        )
      }
      canViewProfit && selectedTab == 2 -> {
        ExpensesTab(
          expenses = expenses,
          canRecordExpense = canRecordExpense,
          onAddClick = { showAddExpenseDialog = true },
          onVoidClick = { expenseToVoid = it }
        )
      }
      else -> {
        ShiftOperationsTab(
          rangeDays = rangeDays,
          onRangeChange = { rangeDays = it },
          report = shiftReport
        )
      }
    }
  }

  if (showAddExpenseDialog) {
    var category by remember { mutableStateOf("Charcoal & Gas") }
    var description by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    AlertDialog(
      onDismissRequest = { showAddExpenseDialog = false },
      title = { Text("Record Venue Expense") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Charcoal & Gas", "Kitchen Market", "Ice & Supplies", "DJ / Entertainment", "Casual Wages", "Utilities / Rent", "Other")) { cat ->
              FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, maxLines = 1, softWrap = false) })
            }
          }
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description *") },
            placeholder = { Text("e.g. 2 sacks charcoal + onions & tomatoes") },
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = amountStr,
            onValueChange = { amountStr = it },
            label = { Text("Amount (KES) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(PaymentMethod.CASH, PaymentMethod.MPESA)) { m ->
              FilterChip(
                selected = method == m,
                onClick = { method = m },
                label = { Text(PaymentMethod.displayLabel(m), maxLines = 1, softWrap = false) }
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            if (description.isNotBlank() && amt > 0.0) {
              onRecordExpense(category, description, amt, method)
              showAddExpenseDialog = false
            }
          },
          enabled = description.isNotBlank() && (amountStr.toDoubleOrNull() ?: 0.0) > 0.0
        ) { Text("Save Expense") }
      },
      dismissButton = { TextButton(onClick = { showAddExpenseDialog = false }) { Text("Cancel") } }
    )
  }

  expenseToVoid?.let { exp ->
    var reason by remember(exp.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { expenseToVoid = null },
      title = { Text("Void Expense?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Voiding '${exp.description}' (${KesFormatter.format(exp.amountKes)}) keeps it permanently in the Audit Trail.")
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Reason (Mandatory) *") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (reason.trim().length >= 3) {
              onVoidExpense(exp.id, reason.trim())
              expenseToVoid = null
            }
          },
          enabled = reason.trim().length >= 3,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
          )
        ) { Text("Confirm Void") }
      },
      dismissButton = { TextButton(onClick = { expenseToVoid = null }) { Text("Cancel") } }
    )
  }
}

@Composable
private fun DailySalesReportTab(
  canPickDate: Boolean,
  selectedDateKey: String,
  onSelectDateKey: (String) -> Unit,
  report: DailySalesReport?,
  onViewReceipt: (String) -> Unit
) {
  val semantic = SenaBarTheme.colors
  val today = LocalDate.now(KesFormatter.KENYA_ZONE)
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    if (canPickDate) {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val options = listOf(
            "Today" to today.toString(),
            "Yesterday" to today.minusDays(1).toString(),
            "2 Days Ago" to today.minusDays(2).toString(),
            "3 Days Ago" to today.minusDays(3).toString()
          )
          items(options) { (label, key) ->
            FilterChip(
              selected = selectedDateKey == key,
              onClick = { onSelectDateKey(key) },
              label = { Text(label, maxLines = 1, softWrap = false) }
            )
          }
        }
      }
    }

    if (report == null) {
      item { Text("Loading daily report...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
      return@LazyColumn
    }

    item {
      Text(report.displayDate, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricCard(
          title = "Net Sales (${report.completedCount})",
          value = KesFormatter.formatCompact(report.netSalesKes),
          bg = semantic.successBg,
          fg = semantic.successFg,
          modifier = Modifier.weight(1f)
        )
        MetricCard(
          title = "Voided (${report.voidedCount})",
          value = KesFormatter.formatCompact(report.voidedSalesKes),
          bg = semantic.dangerBg,
          fg = semantic.dangerFg,
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricCard(
          title = "Bar Sales",
          value = KesFormatter.formatCompact(report.barRevenueKes),
          bg = semantic.barBg,
          fg = semantic.barFg,
          modifier = Modifier.weight(1f)
        )
        MetricCard(
          title = "Kitchen Sales",
          value = KesFormatter.formatCompact(report.kitchenRevenueKes),
          bg = semantic.kitchenBg,
          fg = semantic.kitchenFg,
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("KES Payment Breakdown", style = MaterialTheme.typography.titleMedium)
          SummaryLine("Gross Billed (incl. voided)", KesFormatter.format(report.grossSalesKes))
          SummaryLine("Cash Collected", KesFormatter.format(report.cashTotalKes))
          SummaryLine("M-Pesa Collected", KesFormatter.format(report.mpesaTotalKes))
          SummaryLine("Card / PDQ", KesFormatter.format(report.cardTotalKes))
          SummaryLine("Split Payments", KesFormatter.format(report.splitTotalKes))
          if (report.openTabBalanceKes > 0.0) {
            SummaryLine("Open Tab Balance Due", KesFormatter.format(report.openTabBalanceKes))
          }
          if (report.totalDiscountsKes > 0.0) {
            SummaryLine("Discounts Given", KesFormatter.format(report.totalDiscountsKes))
          }
        }
      }
    }

    item { Text("Orders (${report.sales.size})", style = MaterialTheme.typography.titleMedium) }

    items(report.sales, key = { it.id }) { sale ->
      val isVoided = sale.status == SaleStatus.VOIDED
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isVoided) semantic.dangerFg.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "${sale.tableOrTab} • ${sale.receiptNo}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              "${sale.waiterName} • ${PaymentMethod.displayLabel(sale.paymentMethod)}${if (isVoided) " • VOIDED" else ""}",
              style = MaterialTheme.typography.bodySmall,
              color = if (isVoided) semantic.dangerFg else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Spacer(Modifier.width(8.dp))
          Column(horizontalAlignment = Alignment.End) {
            Text(
              KesFormatter.formatCompact(sale.totalKes),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = if (isVoided) semantic.dangerFg else MaterialTheme.colorScheme.onSurface,
              textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None,
              maxLines = 1,
              softWrap = false
            )
            TextButton(onClick = { onViewReceipt(sale.id) }, contentPadding = PaddingValues(0.dp)) {
              Text("View", style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ShiftOperationsTab(
  rangeDays: Long,
  onRangeChange: (Long) -> Unit,
  report: ShiftOperationsReport?
) {
  val semantic = SenaBarTheme.colors
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("Last 7 Days" to 7L, "Last 30 Days" to 30L)) { (label, days) ->
          FilterChip(selected = rangeDays == days, onClick = { onRangeChange(days) }, label = { Text(label, maxLines = 1, softWrap = false) })
        }
      }
    }

    if (report == null) {
      item { Text("Loading shift operations...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
      return@LazyColumn
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        MetricCard(
          title = "Net Revenue (${report.completedSalesCount})",
          value = KesFormatter.formatCompact(report.netRevenueKes),
          bg = semantic.successBg,
          fg = semantic.successFg,
          modifier = Modifier.weight(1f)
        )
        MetricCard(
          title = "Voided (${report.voidedSalesCount})",
          value = KesFormatter.formatCompact(report.voidedTotalKes),
          bg = semantic.dangerBg,
          fg = semantic.dangerFg,
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Bar vs Kitchen & Floor Ops", style = MaterialTheme.typography.titleMedium)
          SummaryLine("Bar Revenue", KesFormatter.format(report.barRevenueKes))
          SummaryLine("Kitchen Revenue", KesFormatter.format(report.kitchenRevenueKes))
          SummaryLine("Open Tab Balances", KesFormatter.format(report.outstandingTabsKes))
          SummaryLine("Low Stock Alerts", "${report.lowStockProducts.size} items")
          SummaryLine("86'd / Unavailable Items", "${report.unavailableItems86d.size} items")
        }
      }
    }

    if (report.topItems.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Top Selling Beers & Dishes", style = MaterialTheme.typography.titleMedium)
            report.topItems.forEach { tp ->
              SummaryLine(
                "${tp.productName} (${KesFormatter.formatQty(tp.quantitySold)} ${tp.unit})",
                KesFormatter.formatCompact(tp.revenueKes)
              )
            }
          }
        }
      }
    }

    if (report.staffPerformance.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Waiter & Staff Performance", style = MaterialTheme.typography.titleMedium)
            report.staffPerformance.forEach { sp ->
              SummaryLine(
                "${sp.waiterName} (${sp.completedSalesCount} orders, ${sp.voidedSalesCount} voided)",
                KesFormatter.formatCompact(sp.netSalesKes)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ManagerAnalyticsTab(
  rangeDays: Long,
  onRangeChange: (Long) -> Unit,
  report: ManagerAnalyticsReport?
) {
  val semantic = SenaBarTheme.colors
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("Last 7 Days" to 7L, "Last 30 Days" to 30L, "Last 90 Days" to 90L)) { (label, days) ->
          FilterChip(selected = rangeDays == days, onClick = { onRangeChange(days) }, label = { Text(label, maxLines = 1, softWrap = false) })
        }
      }
    }

    if (report == null) {
      item { Text("Calculating manager financial analytics...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
      return@LazyColumn
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        MetricCard(
          title = "Net Revenue",
          value = KesFormatter.formatCompact(report.netRevenueKes),
          bg = semantic.successBg,
          fg = semantic.successFg,
          modifier = Modifier.weight(1f)
        )
        MetricCard(
          title = "Gross Profit (${"%.1f".format(report.grossMarginPercent)}%)",
          value = KesFormatter.formatCompact(report.grossProfitKes),
          bg = semantic.infoBg,
          fg = semantic.infoFg,
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Profit & Cash Flow (${report.startDateKey} to ${report.endDateKey})", style = MaterialTheme.typography.titleMedium)
          SummaryLine("Bar Revenue", KesFormatter.formatCompact(report.barRevenueKes))
          SummaryLine("Bar Gross Profit", KesFormatter.formatCompact(report.barGrossProfitKes))
          SummaryLine("Kitchen Revenue", KesFormatter.formatCompact(report.kitchenRevenueKes))
          SummaryLine("Kitchen Gross Profit", KesFormatter.formatCompact(report.kitchenGrossProfitKes))
          SummaryLine("Cost of Goods Sold (COGS)", KesFormatter.format(report.costOfGoodsSoldKes))
          SummaryLine("Operating Expenses", KesFormatter.format(report.totalExpensesKes))
          SummaryLine("Net Operating Profit", KesFormatter.format(report.netOperatingProfitKes), highlight = true)
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          SummaryLine("Voided Orders (${report.voidedSalesCount})", KesFormatter.format(report.voidedTotalKes))
          SummaryLine("Open Tab Balances", KesFormatter.format(report.outstandingTabsKes))
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Bar & Kitchen Stock Valuation", style = MaterialTheme.typography.titleMedium)
          SummaryLine("Stock at Wholesale Cost", KesFormatter.format(report.inventoryCostValueKes))
          SummaryLine("Stock at Retail Menu Price", KesFormatter.format(report.inventoryRetailValueKes), highlight = true)
          SummaryLine("Low Stock Alerts", "${report.lowStockProducts.size} items")
          SummaryLine("86'd / Unavailable Dishes", "${report.unavailableItems86d.size} items")
        }
      }
    }

    if (report.topProducts.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Top Selling Beers & Dishes", style = MaterialTheme.typography.titleMedium)
            report.topProducts.forEach { tp ->
              SummaryLine(
                "${tp.productName} (${KesFormatter.formatQty(tp.quantitySold)} ${tp.unit})",
                KesFormatter.formatCompact(tp.revenueKes)
              )
            }
          }
        }
      }
    }

    if (report.staffPerformance.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Staff Sales Summary", style = MaterialTheme.typography.titleMedium)
            report.staffPerformance.forEach { cp ->
              SummaryLine(
                "${cp.waiterName} (${cp.completedSalesCount} orders, ${cp.voidedSalesCount} voided)",
                KesFormatter.formatCompact(cp.netSalesKes)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ExpensesTab(
  expenses: List<ExpenseEntity>,
  canRecordExpense: Boolean,
  onAddClick: () -> Unit,
  onVoidClick: (ExpenseEntity) -> Unit
) {
  val semantic = SenaBarTheme.colors
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    if (canRecordExpense) {
      item {
        Button(
          onClick = onAddClick,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
        ) {
          Text("+ Record Venue Expense", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
    if (expenses.isEmpty()) {
      item { Text("No expenses recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    items(expenses, key = { it.id }) { exp ->
      val voided = exp.status == ExpenseStatus.VOIDED
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (voided) semantic.dangerFg.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "${exp.category}: ${exp.description}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              "${KesFormatter.formatTimestamp(exp.createdAt)} • ${exp.actorName} • ${PaymentMethod.displayLabel(exp.paymentMethod)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            if (voided) {
              Text(
                "VOIDED by ${exp.voidedByName.orEmpty()} (${exp.voidReason.orEmpty()})",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.dangerFg
              )
            }
          }
          Spacer(Modifier.width(8.dp))
          Column(horizontalAlignment = Alignment.End) {
            Text(
              KesFormatter.formatCompact(exp.amountKes),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = if (voided) semantic.dangerFg else MaterialTheme.colorScheme.onSurface,
              textDecoration = if (voided) TextDecoration.LineThrough else TextDecoration.None,
              maxLines = 1,
              softWrap = false
            )
            if (!voided && canRecordExpense) {
              TextButton(onClick = { onVoidClick(exp) }) {
                Text("Void", color = semantic.dangerFg, style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricCard(
  title: String,
  value: String,
  bg: Color,
  fg: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier.heightIn(min = 64.dp),
    color = bg,
    shape = RoundedCornerShape(12.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(Modifier.height(4.dp))
      Text(
        value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = fg,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun SummaryLine(label: String, value: String, highlight: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = if (highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )
    Spacer(Modifier.width(8.dp))
    Text(
      value,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
      color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      softWrap = false
    )
  }
}
