package com.senabar.pos.core.util

/**
 * Generates clean Kenyan Bar & Restaurant thermal receipts (plain text for 58mm/80mm
 * Bluetooth thermal printers & WhatsApp share, HTML for Android Print/PDF) as well as
 * dedicated Kitchen Order Tickets (KOT) for kitchen/grill items.
 */
object ReceiptFormatter {
  const val MANDATORY_RECEIPT_FOOTER = "Poughkeepsie Limited-All Rights Reserved"
  const val APP_BRAND_FOOTER = MANDATORY_RECEIPT_FOOTER

  data class ReceiptLine(
    val productName: String,
    val unit: String,
    val quantity: Double,
    val unitPriceKes: Double,
    val lineTotalKes: Double,
    val station: String = "BAR" // "BAR" or "KITCHEN"
  )

  data class ReceiptData(
    val businessName: String,
    val businessType: String = "Bar & Restaurant",
    val branchName: String,
    val branchLocation: String = "",
    val branchPhone: String = "",
    val tillOrPaybill: String = "",
    val kraPin: String = "",
    val customBranchNote: String = "",
    val receiptNo: String,
    val timestampMillis: Long,
    val tableOrTab: String = "Bar Counter",
    val waiterName: String,
    val paymentMethod: String, // Cash, M-Pesa, Card, Split
    val paymentRef: String = "",
    val splitPaymentDetails: String = "",
    val orderNotes: String = "",
    val kitchenStatus: String = "NONE",
    val customerName: String = "",
    val customerPhone: String = "",
    val lines: List<ReceiptLine>,
    val subtotalKes: Double,
    val discountKes: Double = 0.0,
    val totalKes: Double,
    val amountPaidKes: Double,
    val balanceDueKes: Double = 0.0,
    val isVoided: Boolean = false,
    val voidedBy: String? = null,
    val voidReason: String? = null,
    val overrideApprovedBy: String? = null
  )

  fun formatPlainText(data: ReceiptData): String = buildString {
    val divider = "--------------------------------"
    appendLine(data.businessName.uppercase())
    if (data.businessType.isNotBlank()) appendLine(data.businessType)
    appendLine(data.branchName)
    if (data.branchLocation.isNotBlank()) appendLine(data.branchLocation)
    if (data.branchPhone.isNotBlank()) appendLine("Tel: ${data.branchPhone}")
    if (data.kraPin.isNotBlank()) appendLine("KRA PIN: ${data.kraPin}")
    if (data.tillOrPaybill.isNotBlank()) appendLine("M-Pesa Till/Paybill: ${data.tillOrPaybill}")
    appendLine(divider)
    if (data.isVoided) {
      appendLine("*** VOIDED / CANCELLED ORDER ***")
      if (!data.voidedBy.isNullOrBlank()) appendLine("Voided By: ${data.voidedBy}")
      if (!data.voidReason.isNullOrBlank()) appendLine("Reason:    ${data.voidReason}")
      appendLine(divider)
    }
    appendLine("Receipt #: ${data.receiptNo}")
    appendLine("Date:      ${KesFormatter.formatTimestamp(data.timestampMillis)}")
    appendLine("Table/Tab: ${data.tableOrTab.ifBlank { "Bar Counter" }}")
    appendLine("Waiter:    ${data.waiterName}")
    appendLine("Payment:   ${data.paymentMethod}")
    if (data.paymentRef.isNotBlank()) appendLine("M-Pesa/Ref: ${data.paymentRef}")
    if (data.splitPaymentDetails.isNotBlank()) appendLine("Split:     ${data.splitPaymentDetails}")
    if (data.customerName.isNotBlank()) {
      appendLine("Guest:     ${data.customerName}${if (data.customerPhone.isNotBlank()) " (${data.customerPhone})" else ""}")
    }
    if (data.orderNotes.isNotBlank()) {
      appendLine("Order Note: ${data.orderNotes}")
    }
    appendLine(divider)
    val hasMixedStations = data.lines.map { it.station.uppercase() }.distinct().size > 1
    for (line in data.lines) {
      val stationTag = if (hasMixedStations) "[${line.station.uppercase()}] " else ""
      appendLine("$stationTag${line.productName}")
      appendLine("  ${KesFormatter.formatQty(line.quantity)} ${line.unit} x ${KesFormatter.format(line.unitPriceKes)} = ${KesFormatter.format(line.lineTotalKes)}")
    }
    appendLine(divider)
    appendLine("Subtotal:  ${KesFormatter.format(data.subtotalKes)}")
    if (data.discountKes > 0.0) {
      appendLine("Discount: -${KesFormatter.format(data.discountKes)}")
      if (!data.overrideApprovedBy.isNullOrBlank()) {
        appendLine("Approved:  ${data.overrideApprovedBy}")
      }
    }
    appendLine("TOTAL:     ${KesFormatter.format(data.totalKes)}")
    appendLine("Paid:      ${KesFormatter.format(data.amountPaidKes)}")
    if (data.balanceDueKes > 0.0) {
      appendLine("Tab Due:   ${KesFormatter.format(data.balanceDueKes)}")
    } else if (data.amountPaidKes > data.totalKes) {
      appendLine("Change:    ${KesFormatter.format(data.amountPaidKes - data.totalKes)}")
    }
    appendLine(divider)
    if (data.customBranchNote.isNotBlank()) {
      appendLine(data.customBranchNote)
    }
    appendLine("Asante! Karibu tena.")
    appendLine(APP_BRAND_FOOTER)
  }

  /**
   * Formats a compact Kitchen Order Ticket (KOT) containing only KITCHEN station items
   * for kitchen printers or quick sharing. Returns empty string if no kitchen items exist.
   */
  fun formatKitchenTicketPlainText(data: ReceiptData): String {
    val kitchenLines = data.lines.filter { it.station.equals("KITCHEN", ignoreCase = true) }
    if (kitchenLines.isEmpty()) return ""
    return buildString {
      val divider = "================================"
      appendLine(divider)
      appendLine("   KITCHEN ORDER TICKET (KOT)   ")
      appendLine(divider)
      appendLine("Order #:   ${data.receiptNo}")
      appendLine("Time:      ${KesFormatter.formatTimeOnly(data.timestampMillis)}")
      appendLine("Table/Tab: ${data.tableOrTab.ifBlank { "Bar Counter" }}")
      appendLine("Waiter:    ${data.waiterName}")
      if (data.kitchenStatus.isNotBlank() && data.kitchenStatus != "NONE") {
        appendLine("Status:    ${data.kitchenStatus}")
      }
      appendLine("--------------------------------")
      for (line in kitchenLines) {
        appendLine("${KesFormatter.formatQty(line.quantity)}x ${line.productName} (${line.unit})")
      }
      if (data.orderNotes.isNotBlank()) {
        appendLine("--------------------------------")
        appendLine("CHEF NOTE: ${data.orderNotes}")
      }
      appendLine(divider)
      appendLine(APP_BRAND_FOOTER)
    }
  }

  fun formatHtml(data: ReceiptData): String {
    fun esc(s: String): String = s
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")

    val hasMixedStations = data.lines.map { it.station.uppercase() }.distinct().size > 1
    val rowsHtml = data.lines.joinToString("\n") { line ->
      val stationBadge = if (hasMixedStations) {
        val isKitchen = line.station.equals("KITCHEN", ignoreCase = true)
        val bg = if (isKitchen) "#DCFCE7" else "#CCFBF1"
        val fg = if (isKitchen) "#14532D" else "#0F766E"
        "<span style='background:$bg;color:$fg;font-size:10px;padding:1px 5px;border-radius:4px;font-weight:600;margin-right:4px;'>${esc(line.station.uppercase())}</span>"
      } else ""
      """
      <tr>
        <td>$stationBadge${esc(line.productName)}<br/><small>${KesFormatter.formatQty(line.quantity)} ${esc(line.unit)} &times; ${KesFormatter.format(line.unitPriceKes)}</small></td>
        <td style="text-align:right;white-space:nowrap;">${KesFormatter.format(line.lineTotalKes)}</td>
      </tr>
      """.trimIndent()
    }

    val voidedBanner = if (data.isVoided) {
      """
      <div style="border:2px solid #DC2626;color:#DC2626;padding:8px;text-align:center;font-weight:bold;margin:8px 0;border-radius:6px;">
        VOIDED / CANCELLED ORDER<br/>
        <small>By: ${esc(data.voidedBy.orEmpty())} &mdash; ${esc(data.voidReason.orEmpty())}</small>
      </div>
      """.trimIndent()
    } else ""

    return """
      <!DOCTYPE html>
      <html>
      <head>
        <meta charset="utf-8" />
        <style>
          body { font-family: sans-serif; color: #0F172A; max-width: 380px; margin: 0 auto; padding: 16px; background: #FFFFFF; }
          h2 { margin: 2px 0; text-align: center; color: #15803D; }
          p { margin: 2px 0; text-align: center; }
          hr { border: none; border-top: 1px dashed #94A3B8; margin: 10px 0; }
          table { width: 100%; border-collapse: collapse; font-size: 13px; }
          td { padding: 4px 0; vertical-align: top; }
          .meta { font-size: 12px; color: #334155; }
          .note { background: #F4F8F5; border-left: 3px solid #15803D; padding: 6px 8px; margin: 8px 0; font-size: 12px; }
          .total { font-size: 16px; font-weight: bold; color: #14532D; }
          .footer { text-align: center; font-size: 11px; color: #475569; margin-top: 14px; font-weight: 600; }
        </style>
      </head>
      <body>
        <h2>${esc(data.businessName)}</h2>
        ${if (data.businessType.isNotBlank()) "<p class='meta'>${esc(data.businessType)}</p>" else ""}
        <p><strong>${esc(data.branchName)}</strong></p>
        ${if (data.branchLocation.isNotBlank()) "<p class='meta'>${esc(data.branchLocation)}</p>" else ""}
        ${if (data.branchPhone.isNotBlank()) "<p class='meta'>Tel: ${esc(data.branchPhone)}</p>" else ""}
        ${if (data.kraPin.isNotBlank()) "<p class='meta'>KRA PIN: ${esc(data.kraPin)}</p>" else ""}
        ${if (data.tillOrPaybill.isNotBlank()) "<p class='meta'>M-Pesa Till/Paybill: ${esc(data.tillOrPaybill)}</p>" else ""}
        <hr />
        $voidedBanner
        <div class="meta">
          <div><strong>Receipt #:</strong> ${esc(data.receiptNo)}</div>
          <div><strong>Date:</strong> ${esc(KesFormatter.formatTimestamp(data.timestampMillis))}</div>
          <div><strong>Table / Tab:</strong> ${esc(data.tableOrTab.ifBlank { "Bar Counter" })}</div>
          <div><strong>Waiter:</strong> ${esc(data.waiterName)}</div>
          <div><strong>Payment:</strong> ${esc(data.paymentMethod)}${if (data.paymentRef.isNotBlank()) " (${esc(data.paymentRef)})" else ""}</div>
          ${if (data.splitPaymentDetails.isNotBlank()) "<div><strong>Split:</strong> ${esc(data.splitPaymentDetails)}</div>" else ""}
          ${if (data.customerName.isNotBlank()) "<div><strong>Guest:</strong> ${esc(data.customerName)} ${esc(data.customerPhone)}</div>" else ""}
        </div>
        ${if (data.orderNotes.isNotBlank()) "<div class='note'><strong>Order / Kitchen Note:</strong> ${esc(data.orderNotes)}</div>" else ""}
        <hr />
        <table>
          $rowsHtml
        </table>
        <hr />
        <table>
          <tr><td>Subtotal</td><td style="text-align:right;">${KesFormatter.format(data.subtotalKes)}</td></tr>
          ${if (data.discountKes > 0.0) "<tr><td>Discount</td><td style='text-align:right;'>-${KesFormatter.format(data.discountKes)}</td></tr>" else ""}
          ${if (!data.overrideApprovedBy.isNullOrBlank()) "<tr><td><small>Approved By</small></td><td style='text-align:right;'><small>${esc(data.overrideApprovedBy)}</small></td></tr>" else ""}
          <tr class="total"><td>TOTAL</td><td style="text-align:right;">${KesFormatter.format(data.totalKes)}</td></tr>
          <tr><td>Paid</td><td style="text-align:right;">${KesFormatter.format(data.amountPaidKes)}</td></tr>
          ${if (data.balanceDueKes > 0.0) "<tr><td><strong>Tab Due</strong></td><td style='text-align:right;color:#DC2626;'><strong>${KesFormatter.format(data.balanceDueKes)}</strong></td></tr>" else ""}
        </table>
        <hr />
        ${if (data.customBranchNote.isNotBlank()) "<p class='meta'>${esc(data.customBranchNote)}</p>" else ""}
        <p class="meta">Asante! Karibu tena.</p>
        <div class="footer">$APP_BRAND_FOOTER</div>
      </body>
      </html>
    """.trimIndent()
  }
}
