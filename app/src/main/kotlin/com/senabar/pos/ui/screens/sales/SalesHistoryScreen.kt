package com.senabar.pos.ui.screens.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.entity.KitchenStatus
import com.senabar.pos.data.local.entity.PaymentMethod
import com.senabar.pos.data.local.entity.SaleEntity
import com.senabar.pos.data.local.entity.SaleStatus
import com.senabar.pos.ui.components.PinOverrideDialog
import com.senabar.pos.ui.theme.SenaBarTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalesHistoryScreen(
  user: AuthenticatedUser,
  sales: List<SaleEntity>,
  onViewReceipt: (String) -> Unit,
  onVoidSale: (saleId: String, reason: String, overridePin: String?, onDone: (Boolean, String?) -> Unit) -> Unit,
  onRecordTabPayment: (saleId: String, amountKes: Double, method: String, ref: String, note: String) -> Unit
) {
  val semantic = SenaBarTheme.colors
  val canDirectVoid = AuthorizationGuard.hasPermission(user, Permission.APPROVE_VOID_OR_REFUND)
  val needsOverrideToVoid = AuthorizationGuard.requiresOverrideFor(user, Permission.APPROVE_VOID_OR_REFUND)
  val todayKey = KesFormatter.todayDateKey()

  val visiblePool = remember(sales, user.id, user.isWaiter, todayKey) {
    if (user.isWaiter) {
      sales.filter { it.dateKey == todayKey && it.waiterId == user.id }
    } else {
      sales
    }
  }

  var filter by remember { mutableStateOf("All") }
  var saleToVoid by remember { mutableStateOf<SaleEntity?>(null) }
  var voidError by remember { mutableStateOf<String?>(null) }
  var saleToSettleTab by remember { mutableStateOf<SaleEntity?>(null) }

  val filteredSales = remember(visiblePool, filter) {
    when (filter) {
      "Completed" -> visiblePool.filter { it.status == SaleStatus.COMPLETED }
      "Voided" -> visiblePool.filter { it.status == SaleStatus.VOIDED }
      "Open Tabs" -> visiblePool.filter { it.balanceDueKes > 0.0 && it.status == SaleStatus.COMPLETED }
      else -> visiblePool
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Text(
        text = if (user.isWaiter) "My Shift Orders (${KesFormatter.displayDate(todayKey)})"
        else "Venue Orders & Tabs Ledger",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth()
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf("All", "Completed", "Voided", "Open Tabs")) { chip ->
          FilterChip(
            selected = filter == chip,
            onClick = { filter = chip },
            label = { Text(chip, maxLines = 1, softWrap = false) }
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (filteredSales.isEmpty()) {
        item {
          Text(
            "No orders recorded for this filter yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(24.dp)
          )
        }
      }

      items(filteredSales, key = { it.id }) { sale ->
        val isVoided = sale.status == SaleStatus.VOIDED
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(
            1.dp,
            if (isVoided) semantic.dangerFg.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
          ),
          shape = RoundedCornerShape(12.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              "${sale.tableOrTab.ifBlank { "Bar Counter" }} • ${sale.receiptNo}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )
            Text(
              "${KesFormatter.formatTimestamp(sale.createdAt)} • ${sale.waiterName}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )

            // Status & Payment Badges wrap gracefully
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Surface(
                color = if (isVoided) semantic.dangerBg else semantic.successBg,
                shape = RoundedCornerShape(6.dp)
              ) {
                Text(
                  if (isVoided) "VOIDED" else PaymentMethod.displayLabel(sale.paymentMethod),
                  color = if (isVoided) semantic.dangerFg else semantic.successFg,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
              }
              if (sale.kitchenStatus != KitchenStatus.NONE) {
                val kdsLabel = when (sale.kitchenStatus) {
                  KitchenStatus.PREPARING -> "Cooking"
                  KitchenStatus.READY -> "Pick Up Ready"
                  KitchenStatus.SERVED -> "Picked Up"
                  else -> KitchenStatus.displayLabel(sale.kitchenStatus)
                }
                Surface(color = semantic.kitchenBg, shape = RoundedCornerShape(6.dp)) {
                  Text(
                    "KDS: $kdsLabel",
                    color = semantic.kitchenFg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                  )
                }
              }
            }

            // Total on its own full-width line
            Text(
              KesFormatter.format(sale.totalKes),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = if (isVoided) semantic.dangerFg else MaterialTheme.colorScheme.onSurface,
              textDecoration = if (isVoided) TextDecoration.LineThrough else TextDecoration.None,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.fillMaxWidth()
            )

            if (sale.paymentRef.isNotBlank()) {
              Text(
                "Ref: ${sale.paymentRef}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            if (sale.balanceDueKes > 0.0 && !isVoided) {
              Surface(color = semantic.warningBg, shape = RoundedCornerShape(6.dp)) {
                Text(
                  "Open Tab Due: ${KesFormatter.format(sale.balanceDueKes)}" +
                    if (sale.customerName.isNotBlank()) " (${sale.customerName})" else "",
                  color = semantic.warningFg,
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }

            if (isVoided) {
              Text(
                "Voided by ${sale.voidedByName.orEmpty()}" +
                  (if (!sale.overrideApprovedBy.isNullOrBlank()) " (Approved: ${sale.overrideApprovedBy})" else "") +
                  " — Reason: ${sale.voidReason.orEmpty()}",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.dangerFg
              )
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              OutlinedButton(
                onClick = { onViewReceipt(sale.id) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
              ) {
                Text("Receipt", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
              }
              if (!isVoided && sale.balanceDueKes > 0.0) {
                OutlinedButton(
                  onClick = { saleToSettleTab = sale },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  Text("Settle Tab", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
              }
              if (!isVoided && (canDirectVoid || needsOverrideToVoid)) {
                OutlinedButton(
                  onClick = { voidError = null; saleToVoid = sale },
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.dangerFg),
                  border = BorderStroke(1.dp, semantic.dangerFg.copy(alpha = 0.6f)),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  Text(
                    if (needsOverrideToVoid) "Void (PIN)" else "Void Order",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  saleToVoid?.let { sale ->
    if (needsOverrideToVoid) {
      PinOverrideDialog(
        title = "Supervisor Void Approval",
        description = "Voiding ${sale.receiptNo} (${sale.tableOrTab} — ${KesFormatter.format(sale.totalKes)}) requires a Supervisor or Manager PIN. Stock will be restored and logged permanently.",
        confirmLabel = "Approve Void",
        isDestructive = true,
        errorMessage = voidError,
        onDismiss = { saleToVoid = null; voidError = null },
        onSubmit = { pin, reason ->
          onVoidSale(sale.id, reason, pin) { ok, err ->
            if (ok) {
              saleToVoid = null
              voidError = null
            } else {
              voidError = err ?: "Override failed."
            }
          }
        }
      )
    } else {
      var reason by remember(sale.id) { mutableStateOf("") }
      AlertDialog(
        onDismissRequest = { saleToVoid = null },
        title = { Text("Void Order ${sale.receiptNo}?") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              "This order (${KesFormatter.format(sale.totalKes)}) will NOT be deleted. Its status changes to VOIDED, stock is restored, and your action is permanently recorded in the Audit Trail.",
              style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
              value = reason,
              onValueChange = { reason = it },
              label = { Text("Mandatory Void Reason *") },
              placeholder = { Text("e.g. Guest changed drink / kitchen error") },
              modifier = Modifier.fillMaxWidth()
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (reason.trim().length >= 3) {
                onVoidSale(sale.id, reason.trim(), null) { ok, _ ->
                  if (ok) saleToVoid = null
                }
              }
            },
            enabled = reason.trim().length >= 3,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError
            )
          ) {
            Text("Confirm Void")
          }
        },
        dismissButton = {
          TextButton(onClick = { saleToVoid = null }) { Text("Back") }
        }
      )
    }
  }

  saleToSettleTab?.let { sale ->
    var amountStr by remember(sale.id) { mutableStateOf(sale.balanceDueKes.toString()) }
    var method by remember(sale.id) { mutableStateOf(PaymentMethod.MPESA) }
    var ref by remember(sale.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { saleToSettleTab = null },
      title = { Text("Settle Tab — ${sale.tableOrTab}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Outstanding Tab: ${KesFormatter.format(sale.balanceDueKes)}", fontWeight = FontWeight.Bold)
          OutlinedTextField(
            value = amountStr,
            onValueChange = { amountStr = it },
            label = { Text("Amount Paid (KES)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(PaymentMethod.CASH, PaymentMethod.MPESA, PaymentMethod.CARD)) { m ->
              FilterChip(
                selected = method == m,
                onClick = { method = m },
                label = { Text(PaymentMethod.displayLabel(m), maxLines = 1, softWrap = false) }
              )
            }
          }
          if (method != PaymentMethod.CASH) {
            OutlinedTextField(
              value = ref,
              onValueChange = { ref = it.uppercase() },
              label = { Text("M-Pesa / Card Ref") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          val amt = amountStr.toDoubleOrNull() ?: 0.0
          if (amt > 0.0) {
            onRecordTabPayment(sale.id, amt, method, ref.trim(), "Tab settlement (${sale.tableOrTab})")
            saleToSettleTab = null
          }
        }) {
          Text("Save Payment")
        }
      },
      dismissButton = {
        TextButton(onClick = { saleToSettleTab = null }) { Text("Cancel") }
      }
    )
  }
}
