package com.senabar.pos.ui.components

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.R
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.ui.theme.SenaBarTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptPreviewDialog(
  receipt: ReceiptFormatter.ReceiptData,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val semantic = SenaBarTheme.colors
  val hasKitchenItems = receipt.lines.any { it.station.equals("KITCHEN", ignoreCase = true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Image(
          painter = painterResource(id = R.drawable.brand_logo),
          contentDescription = "SENA-BAR Logo",
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = receipt.businessName,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.fillMaxWidth()
        )
        if (receipt.businessType.isNotBlank()) {
          Text(
            text = receipt.businessType,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
          )
        }
        Text(
          text = receipt.branchName,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (
          receipt.branchLocation.isNotBlank() ||
          receipt.branchPhone.isNotBlank() ||
          receipt.tillOrPaybill.isNotBlank() ||
          receipt.kraPin.isNotBlank()
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            if (receipt.branchLocation.isNotBlank()) {
              Text(receipt.branchLocation, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            if (receipt.branchPhone.isNotBlank()) {
              Text("Tel: ${receipt.branchPhone}", style = MaterialTheme.typography.bodySmall)
            }
            if (receipt.kraPin.isNotBlank()) {
              Text("KRA PIN: ${receipt.kraPin}", style = MaterialTheme.typography.labelSmall)
            }
            if (receipt.tillOrPaybill.isNotBlank()) {
              Text(
                "M-Pesa Till/Paybill: ${receipt.tillOrPaybill}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
              )
            }
          }
        }

        if (receipt.isVoided) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(semantic.dangerBg, RoundedCornerShape(8.dp))
              .border(1.dp, semantic.dangerFg, RoundedCornerShape(8.dp))
              .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              "VOIDED / CANCELLED ORDER",
              color = semantic.dangerFg,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.titleSmall
            )
            if (!receipt.voidedBy.isNullOrBlank()) {
              Text("By: ${receipt.voidedBy}", style = MaterialTheme.typography.bodySmall, color = semantic.dangerFg)
            }
            if (!receipt.voidReason.isNullOrBlank()) {
              Text("Reason: ${receipt.voidReason}", style = MaterialTheme.typography.bodySmall, color = semantic.dangerFg)
            }
          }
        }

        HorizontalDivider()
        ReceiptMetaRow("Receipt #", receipt.receiptNo)
        ReceiptMetaRow("Date", KesFormatter.formatTimestamp(receipt.timestampMillis))
        ReceiptMetaRow("Table / Tab", receipt.tableOrTab.ifBlank { "Bar Counter" })
        ReceiptMetaRow("Waiter", receipt.waiterName)
        ReceiptMetaRow("Payment", receipt.paymentMethod)
        if (receipt.paymentRef.isNotBlank()) ReceiptMetaRow("M-Pesa / Ref", receipt.paymentRef)
        if (receipt.splitPaymentDetails.isNotBlank()) ReceiptMetaRow("Split Details", receipt.splitPaymentDetails)
        if (receipt.kitchenStatus.isNotBlank() && receipt.kitchenStatus != "NONE") {
          ReceiptMetaRow("Kitchen Status", receipt.kitchenStatus, valueColor = semantic.kitchenFg)
        }
        if (receipt.customerName.isNotBlank()) {
          ReceiptMetaRow(
            "Guest",
            "${receipt.customerName}${if (receipt.customerPhone.isNotBlank()) " (${receipt.customerPhone})" else ""}"
          )
        }

        if (receipt.orderNotes.isNotBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "Order Note: ${receipt.orderNotes}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(8.dp)
            )
          }
        }

        HorizontalDivider()

        receipt.lines.forEach { line ->
          val isKitchen = line.station.equals("KITCHEN", ignoreCase = true)
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top
            ) {
              Text(
                text = line.productName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = KesFormatter.formatCompact(line.lineTotalKes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
              )
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Surface(
                color = if (isKitchen) semantic.kitchenBg else semantic.barBg,
                shape = RoundedCornerShape(4.dp)
              ) {
                Text(
                  text = if (isKitchen) "KITCHEN" else "BAR",
                  color = if (isKitchen) semantic.kitchenFg else semantic.barFg,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
              }
              Text(
                text = "${KesFormatter.formatQty(line.quantity)} ${line.unit} x ${KesFormatter.formatCompact(line.unitPriceKes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        HorizontalDivider()
        ReceiptMetaRow("Subtotal", KesFormatter.format(receipt.subtotalKes))
        if (receipt.discountKes > 0.0) {
          ReceiptMetaRow("Discount", "-${KesFormatter.format(receipt.discountKes)}")
          if (!receipt.overrideApprovedBy.isNullOrBlank()) {
            ReceiptMetaRow("Approved By", receipt.overrideApprovedBy)
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("TOTAL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            KesFormatter.format(receipt.totalKes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false
          )
        }
        ReceiptMetaRow("Amount Paid", KesFormatter.format(receipt.amountPaidKes))
        if (receipt.balanceDueKes > 0.0) {
          ReceiptMetaRow("Tab Balance Due", KesFormatter.format(receipt.balanceDueKes), valueColor = semantic.dangerFg)
        } else if (receipt.amountPaidKes > receipt.totalKes) {
          ReceiptMetaRow("Change", KesFormatter.format(receipt.amountPaidKes - receipt.totalKes))
        }

        if (hasKitchenItems) {
          OutlinedButton(
            onClick = { shareKitchenTicketText(context, receipt) },
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share Kitchen Ticket (KOT)", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        HorizontalDivider()
        if (receipt.customBranchNote.isNotBlank()) {
          Text(
            receipt.customBranchNote,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall
          )
        }
        Text(
          text = ReceiptFormatter.MANDATORY_RECEIPT_FOOTER,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          textAlign = TextAlign.Center,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary
        )
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = { printReceiptHtml(context, receipt) },
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
          Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Print", maxLines = 1, softWrap = false)
        }
        Button(
          onClick = { shareReceiptText(context, receipt) },
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Share", maxLines = 1, softWrap = false)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}

@Composable
private fun ReceiptMetaRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.44f)
    )
    Spacer(Modifier.width(6.dp))
    Text(
      value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.Medium,
      color = valueColor,
      textAlign = TextAlign.End,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.56f)
    )
  }
}

private fun shareReceiptText(context: Context, receipt: ReceiptFormatter.ReceiptData) {
  val text = ReceiptFormatter.formatPlainText(receipt)
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "Receipt ${receipt.receiptNo} - ${receipt.businessName}")
    putExtra(Intent.EXTRA_TEXT, text)
  }
  context.startActivity(Intent.createChooser(intent, "Share Receipt via WhatsApp / Apps"))
}

private fun shareKitchenTicketText(context: Context, receipt: ReceiptFormatter.ReceiptData) {
  val kot = ReceiptFormatter.formatKitchenTicketPlainText(receipt)
  if (kot.isBlank()) return
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "KOT ${receipt.receiptNo} (${receipt.tableOrTab})")
    putExtra(Intent.EXTRA_TEXT, kot)
  }
  context.startActivity(Intent.createChooser(intent, "Send Kitchen Order Ticket"))
}

private fun printReceiptHtml(context: Context, receipt: ReceiptFormatter.ReceiptData) {
  val webView = WebView(context)
  webView.webViewClient = object : WebViewClient() {
    override fun onPageFinished(view: WebView, url: String?) {
      val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
      val adapter = view.createPrintDocumentAdapter("Receipt_${receipt.receiptNo}")
      printManager.print("Receipt_${receipt.receiptNo}", adapter, PrintAttributes.Builder().build())
    }
  }
  webView.loadDataWithBaseURL(null, ReceiptFormatter.formatHtml(receipt), "text/HTML", "UTF-8", null)
}
