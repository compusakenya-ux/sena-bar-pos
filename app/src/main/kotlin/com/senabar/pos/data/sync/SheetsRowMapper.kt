package com.senabar.pos.data.sync

import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.entity.AuditTrailEntity
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.data.local.entity.ExpenseEntity
import com.senabar.pos.data.local.entity.PriceHistoryEntity
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.data.local.entity.SaleEntity
import com.senabar.pos.data.local.entity.SaleItemEntity
import com.senabar.pos.data.local.entity.StockMovementEntity
import com.senabar.pos.data.local.entity.SyncEntityType
import com.senabar.pos.data.local.entity.UserEntity

/**
 * Maps local Room entities to and from Google Sheets rows across all SENA-BAR v1.2 workbook tabs:
 * BranchSummary, Users, Products, Sales, SaleItems, StockMovements, PriceHistory, Expenses, AuditLogs.
 * AuditLogs tab is strictly simplified human-readable text (no raw JSON).
 */
object SheetsRowMapper {

  data class TabSchema(
    val tabName: String,
    val headers: List<String>
  )

  val BRANCH_SUMMARY_TAB = TabSchema(
    SyncEntityType.BRANCH_SUMMARY,
    listOf(
      "Branch ID", "Business Name", "Business Type", "Branch Name", "Branch Code",
      "Location", "Phone", "Till / Paybill", "KRA PIN", "Currency", "Receipt Note", "Created At (EAT)"
    )
  )

  val USERS_TAB = TabSchema(
    SyncEntityType.USER,
    listOf(
      "User ID", "Full Name", "Role", "PIN Hash",
      "Can Receive Stock", "Can Adjust Prices", "Can Void Sales", "Can Discount",
      "Can Manage Menu", "Can Record Expenses", "Can 86 Kitchen Items",
      "Active", "Created At", "Updated At"
    )
  )

  val PRODUCTS_TAB = TabSchema(
    SyncEntityType.PRODUCT,
    listOf(
      "Product ID", "SKU", "Item Name", "Category", "Station", "Unit",
      "Buying Cost (KES)", "Selling Price (KES)", "Current Stock", "Low Stock Alert",
      "Available (Not 86d)", "Active", "Updated At"
    )
  )

  val SALES_TAB = TabSchema(
    SyncEntityType.SALE,
    listOf(
      "Sale ID", "Receipt #", "Date", "Timestamp (EAT)", "Waiter ID", "Waiter Name",
      "Table / Tab", "Order Notes", "Kitchen Status", "Kitchen Updated By",
      "Payment Method", "M-Pesa / Ref", "Split Details", "Guest Name", "Guest Phone",
      "Subtotal (KES)", "Discount (KES)", "Total (KES)", "Paid (KES)", "Balance Due (KES)",
      "Override Approved By", "Status", "Voided At", "Voided By", "Void Reason"
    )
  )

  val SALE_ITEMS_TAB = TabSchema(
    SyncEntityType.SALE_ITEM,
    listOf(
      "Sale Item ID", "Sale ID", "Product ID", "Item Name", "Station", "Unit",
      "Quantity", "Unit Price (KES)", "Cost Snapshot (KES)", "Line Total (KES)"
    )
  )

  val STOCK_MOVEMENTS_TAB = TabSchema(
    SyncEntityType.STOCK_MOVEMENT,
    listOf(
      "Movement ID", "Timestamp (EAT)", "Product ID", "Item Name", "Type",
      "Qty Delta", "Stock Before", "Stock After", "Unit Cost (KES)", "Supplier / Note",
      "Actor ID", "Actor Name"
    )
  )

  val PRICE_HISTORY_TAB = TabSchema(
    SyncEntityType.PRICE_HISTORY,
    listOf(
      "Change ID", "Timestamp (EAT)", "Product ID", "Item Name",
      "Old Buying (KES)", "New Buying (KES)", "Old Selling (KES)", "New Selling (KES)",
      "Reason", "Actor ID", "Actor Name"
    )
  )

  val EXPENSES_TAB = TabSchema(
    SyncEntityType.EXPENSE,
    listOf(
      "Expense ID", "Date", "Timestamp (EAT)", "Category", "Description",
      "Amount (KES)", "Payment Method", "Actor ID", "Actor Name",
      "Status", "Voided By", "Void Reason"
    )
  )

  val AUDIT_LOGS_TAB = TabSchema(
    SyncEntityType.AUDIT_LOG,
    listOf(
      "Audit ID", "Seq #", "Timestamp (EAT)", "Action", "Record Type", "Record ID",
      "Staff Name", "Role", "Summary", "Details", "Reason", "Device", "Integrity Hash"
    )
  )

  val ALL_TABS: List<TabSchema> = listOf(
    BRANCH_SUMMARY_TAB,
    USERS_TAB,
    PRODUCTS_TAB,
    SALES_TAB,
    SALE_ITEMS_TAB,
    STOCK_MOVEMENTS_TAB,
    PRICE_HISTORY_TAB,
    EXPENSES_TAB,
    AUDIT_LOGS_TAB
  )

  fun toRow(b: BranchConfigEntity): List<String> = listOf(
    b.branchId, b.businessName, b.businessType, b.branchName, b.branchCode,
    b.location, b.phone, b.tillOrPaybill, b.kraPin, b.currency,
    b.customReceiptNote, KesFormatter.formatIsoTimestamp(b.createdAt)
  )

  fun toRow(u: UserEntity): List<String> = listOf(
    u.id, u.fullName, u.role, u.pinHash,
    u.canReceiveStock.toString(), u.canAdjustPrices.toString(), u.canVoidSales.toString(),
    u.canApplyDiscounts.toString(), u.canManageMenu.toString(),
    u.canRecordExpenses.toString(), u.canToggleKitchenAvailability.toString(),
    u.isActive.toString(), u.createdAt.toString(), u.updatedAt.toString()
  )

  fun toRow(p: ProductEntity): List<String> = listOf(
    p.id, p.sku, p.name, p.category, p.station, p.unit,
    "%.2f".format(p.buyingPriceKes), "%.2f".format(p.sellingPriceKes),
    KesFormatter.formatQty(p.stockQty), KesFormatter.formatQty(p.lowStockThreshold),
    p.isAvailable.toString(), p.isActive.toString(), p.updatedAt.toString()
  )

  fun toRow(s: SaleEntity): List<String> = listOf(
    s.id, s.receiptNo, s.dateKey, KesFormatter.formatIsoTimestamp(s.createdAt),
    s.waiterId, s.waiterName, s.tableOrTab, s.orderNotes,
    s.kitchenStatus, s.kitchenUpdatedByName.orEmpty(),
    s.paymentMethod, s.paymentRef, s.splitPaymentDetails,
    s.customerName, s.customerPhone,
    "%.2f".format(s.subtotalKes), "%.2f".format(s.discountKes), "%.2f".format(s.totalKes),
    "%.2f".format(s.amountPaidKes), "%.2f".format(s.balanceDueKes),
    s.overrideApprovedBy.orEmpty(),
    s.status,
    s.voidedAt?.let { KesFormatter.formatIsoTimestamp(it) }.orEmpty(),
    s.voidedByName.orEmpty(),
    s.voidReason.orEmpty()
  )

  fun toRow(i: SaleItemEntity): List<String> = listOf(
    i.id, i.saleId, i.productId, i.productName, i.station, i.unit,
    KesFormatter.formatQty(i.quantity),
    "%.2f".format(i.unitPriceKes),
    "%.2f".format(i.buyingPriceSnapshotKes),
    "%.2f".format(i.lineTotalKes)
  )

  fun toRow(m: StockMovementEntity): List<String> = listOf(
    m.id, KesFormatter.formatIsoTimestamp(m.createdAt), m.productId, m.productName,
    m.type, KesFormatter.formatQty(m.qtyDelta),
    KesFormatter.formatQty(m.stockBefore), KesFormatter.formatQty(m.stockAfter),
    "%.2f".format(m.unitCostKes), m.note, m.actorId, m.actorName
  )

  fun toRow(p: PriceHistoryEntity): List<String> = listOf(
    p.id, KesFormatter.formatIsoTimestamp(p.createdAt), p.productId, p.productName,
    "%.2f".format(p.oldBuyingKes), "%.2f".format(p.newBuyingKes),
    "%.2f".format(p.oldSellingKes), "%.2f".format(p.newSellingKes),
    p.reason, p.actorId, p.actorName
  )

  fun toRow(e: ExpenseEntity): List<String> = listOf(
    e.id, e.dateKey, KesFormatter.formatIsoTimestamp(e.createdAt), e.category,
    e.description, "%.2f".format(e.amountKes), e.paymentMethod,
    e.actorId, e.actorName, e.status, e.voidedByName.orEmpty(), e.voidReason.orEmpty()
  )

  fun toRow(a: AuditTrailEntity): List<String> = listOf(
    a.id, a.seqNo.toString(), KesFormatter.formatIsoTimestamp(a.createdAt),
    a.actionType, a.entityType, a.entityId,
    a.actorName, a.actorRole, a.summary, a.details, a.reason,
    a.deviceId, a.entryHash
  )

  fun productFromRow(row: List<String>): ProductEntity? {
    if (row.size < 13 || row[0].isBlank()) return null
    return ProductEntity(
      id = row[0],
      sku = row[1],
      name = row[2],
      category = row[3],
      station = row[4].ifBlank { ProductStation.BAR },
      unit = row[5],
      buyingPriceKes = row[6].toDoubleOrNull() ?: 0.0,
      sellingPriceKes = row[7].toDoubleOrNull() ?: 0.0,
      stockQty = row[8].toDoubleOrNull() ?: 0.0,
      lowStockThreshold = row[9].toDoubleOrNull() ?: 0.0,
      isAvailable = row[10].equals("true", ignoreCase = true),
      isActive = row[11].equals("true", ignoreCase = true),
      updatedAt = row[12].toLongOrNull() ?: System.currentTimeMillis()
    )
  }

  fun userFromRow(row: List<String>): UserEntity? {
    if (row.size < 14 || row[0].isBlank()) return null
    return UserEntity(
      id = row[0],
      fullName = row[1],
      role = row[2],
      pinHash = row[3],
      canReceiveStock = row[4].equals("true", ignoreCase = true),
      canAdjustPrices = row[5].equals("true", ignoreCase = true),
      canVoidSales = row[6].equals("true", ignoreCase = true),
      canApplyDiscounts = row[7].equals("true", ignoreCase = true),
      canManageMenu = row[8].equals("true", ignoreCase = true),
      canRecordExpenses = row[9].equals("true", ignoreCase = true),
      canToggleKitchenAvailability = row[10].equals("true", ignoreCase = true),
      isActive = row[11].equals("true", ignoreCase = true),
      createdAt = row[12].toLongOrNull() ?: System.currentTimeMillis(),
      updatedAt = row[13].toLongOrNull() ?: System.currentTimeMillis()
    )
  }
}
