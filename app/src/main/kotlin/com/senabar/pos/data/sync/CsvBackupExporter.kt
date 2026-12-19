package com.senabar.pos.data.sync

import android.content.Context
import androidx.core.content.FileProvider
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.SenaBarDatabase
import java.io.File

/**
 * Exports all SENA-BAR v1.2 branch tables (including Voided Orders, Kitchen Status,
 * Menu/Bar Stock & Human-Readable Tamper-Evident Audit Logs) to a single multi-section
 * CSV backup file shareable via Google Drive, WhatsApp, or Email.
 */
class CsvBackupExporter(
  private val context: Context,
  private val db: SenaBarDatabase
) {

  suspend fun exportFullBranchBackupCsv(): File {
    val branch = db.branchConfigDao().getBranch()
    val safeBranch = (branch?.branchName ?: "Branch").replace(Regex("[^A-Za-z0-9_-]"), "_")
    val dateTag = KesFormatter.todayDateKey()

    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, "SenaBarPOS_${safeBranch}_$dateTag.csv")

    val products = db.productDao().getAllProducts()
    val sales = db.saleDao().getAllSales()
    val saleItems = db.saleDao().getAllSaleItems()
    val movements = db.stockMovementDao().getAll()
    val priceHistory = db.priceHistoryDao().getAll()
    val expenses = db.expenseDao().getAll()
    val auditEntries = db.auditTrailDao().getAllAscending()

    fun csvRow(cols: List<String>): String = cols.joinToString(",") { cell ->
      val escaped = cell.replace("\"", "\"\"")
      "\"$escaped\""
    }

    val content = buildString {
      appendLine("=== SENA-BAR v1.2 BRANCH SUMMARY ===")
      if (branch != null) {
        appendLine(csvRow(SheetsRowMapper.BRANCH_SUMMARY_TAB.headers))
        appendLine(csvRow(SheetsRowMapper.toRow(branch)))
      }
      appendLine()

      appendLine("=== SALES & ORDERS (COMPLETED & VOIDED) ===")
      appendLine(csvRow(SheetsRowMapper.SALES_TAB.headers))
      sales.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
      appendLine()

      appendLine("=== SALE ITEMS (BAR & KITCHEN) ===")
      appendLine(csvRow(SheetsRowMapper.SALE_ITEMS_TAB.headers))
      saleItems.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
      appendLine()

      appendLine("=== MENU & BAR INVENTORY ===")
      appendLine(csvRow(SheetsRowMapper.PRODUCTS_TAB.headers))
      products.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
      appendLine()

      appendLine("=== STOCK MOVEMENTS ===")
      appendLine(csvRow(SheetsRowMapper.STOCK_MOVEMENTS_TAB.headers))
      movements.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
      appendLine()

      appendLine("=== PRICE HISTORY ===")
      appendLine(csvRow(SheetsRowMapper.PRICE_HISTORY_TAB.headers))
      priceHistory.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
      appendLine()

      appendLine("=== EXPENSES ===")
      appendLine(csvRow(SheetsRowMapper.EXPENSES_TAB.headers))
      expenses.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
      appendLine()

      appendLine("=== IMMUTABLE AUDIT LOGS (HUMAN-READABLE) ===")
      appendLine(csvRow(SheetsRowMapper.AUDIT_LOGS_TAB.headers))
      auditEntries.forEach { appendLine(csvRow(SheetsRowMapper.toRow(it))) }
    }

    outFile.writeText(content, Charsets.UTF_8)
    return outFile
  }

  fun getShareableUri(file: File) = FileProvider.getUriForFile(
    context,
    "${context.packageName}.fileprovider",
    file
  )
}
