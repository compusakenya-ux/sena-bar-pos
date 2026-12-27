package com.senabar.pos.ui.screens.audit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.AuditHashChain
import com.senabar.pos.data.local.entity.AuditActionType
import com.senabar.pos.data.local.entity.AuditTrailEntity
import com.senabar.pos.ui.theme.SenaBarTheme
import com.senabar.pos.ui.theme.SenaSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditTrailScreen(
  entries: List<AuditTrailEntity>,
  ledgerCheck: AuditHashChain.VerificationResult?,
  onVerifyLedger: () -> Unit
) {
  val semantic = SenaBarTheme.colors
  var search by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf("All") }

  val filtered = remember(entries, search, filter) {
    entries.filter { e ->
      val catOk = when (filter) {
        "Voids & Overrides" -> e.actionType in setOf(
          AuditActionType.SALE_VOIDED,
          AuditActionType.OVERRIDE_APPROVED,
          AuditActionType.OVERRIDE_DENIED,
          AuditActionType.EXPENSE_VOIDED
        )
        "Sales" -> e.actionType in setOf(
          AuditActionType.SALE_COMPLETED,
          AuditActionType.SALE_VOIDED,
          AuditActionType.CREDIT_PAYMENT
        )
        "Kitchen & 86" -> e.actionType in setOf(
          AuditActionType.KITCHEN_STATUS_CHANGED,
          AuditActionType.ITEM_AVAILABILITY_CHANGED
        )
        "Stock & Prices" -> e.actionType in setOf(
          AuditActionType.STOCK_ADDED,
          AuditActionType.STOCK_ADJUSTED,
          AuditActionType.PRICE_ADJUSTED,
          AuditActionType.PRODUCT_CREATED,
          AuditActionType.PRODUCT_UPDATED
        )
        "Staff & Security" -> e.actionType in setOf(
          AuditActionType.USER_CREATED,
          AuditActionType.USER_UPDATED,
          AuditActionType.USER_ROLE_CHANGED,
          AuditActionType.USER_LOGIN,
          AuditActionType.LOGIN_FAILED,
          AuditActionType.LOGIN_LOCKED_OUT,
          AuditActionType.SECURITY_DENIED
        )
        else -> true
      }
      val qOk = search.isBlank() ||
        e.summary.contains(search, ignoreCase = true) ||
        e.details.contains(search, ignoreCase = true) ||
        e.actorName.contains(search, ignoreCase = true) ||
        e.reason.contains(search, ignoreCase = true)
      catOk && qOk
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
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "Immutable Audit Trail",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            "SHA-256 hash-chained ledger of orders, voids, overrides, kitchen 86, stock & logins.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
          onClick = onVerifyLedger,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
          Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Verify", maxLines = 1, softWrap = false)
        }
      }

      ledgerCheck?.let { check ->
        Surface(
          color = if (check.isValid) semantic.successBg else semantic.dangerBg,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = if (check.isValid) {
              "SHA-256 Ledger Verified: All ${check.totalChecked} immutable records intact."
            } else {
              "WARNING: Hash chain mismatch at record #${check.brokenAtSeqNo} (${check.failureReason})."
            },
            color = if (check.isValid) semantic.successFg else semantic.dangerFg,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(8.dp)
          )
        }
      }

      OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        placeholder = { Text("Search table, receipt, staff, dish...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      )

      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf("All", "Voids & Overrides", "Sales", "Kitchen & 86", "Stock & Prices", "Staff & Security")) { chip ->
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
      if (filtered.isEmpty()) {
        item {
          Text("No audit records match this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      items(filtered, key = { it.id }) { entry ->
        val (badgeBg, badgeFg, badgeLabel) = badgeStyleFor(entry.actionType, semantic)
        val isAlert = entry.actionType in setOf(
          AuditActionType.SALE_VOIDED,
          AuditActionType.OVERRIDE_DENIED,
          AuditActionType.LOGIN_FAILED,
          AuditActionType.LOGIN_LOCKED_OUT,
          AuditActionType.SECURITY_DENIED
        )
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(
            1.dp,
            if (isAlert) semantic.dangerFg.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
          ),
          shape = RoundedCornerShape(12.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            // Badge + seq/timestamp wrap gracefully at fontScale 1.3
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                Text(
                  badgeLabel,
                  color = badgeFg,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
              }
              Text(
                "#${entry.seqNo} • ${KesFormatter.formatTimestamp(entry.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
              )
            }

            Text(
              entry.summary,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.fillMaxWidth()
            )

            if (entry.details.isNotBlank()) {
              Text(
                entry.details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
              )
            }

            if (entry.reason.isNotBlank()) {
              Text(
                "Reason: ${entry.reason}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (isAlert) semantic.dangerFg else MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
              )
            }

            Text(
              "By: ${entry.actorName} (${entry.actorRole}) • Device: ${entry.deviceId}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }
    }
  }
}

private fun badgeStyleFor(actionType: String, semantic: SenaSemanticColors) = when (actionType) {
  AuditActionType.SALE_VOIDED,
  AuditActionType.EXPENSE_VOIDED,
  AuditActionType.SECURITY_DENIED,
  AuditActionType.OVERRIDE_DENIED,
  AuditActionType.LOGIN_FAILED,
  AuditActionType.LOGIN_LOCKED_OUT -> Triple(semantic.dangerBg, semantic.dangerFg, actionType.replace("_", " "))

  AuditActionType.PRICE_ADJUSTED,
  AuditActionType.STOCK_ADJUSTED,
  AuditActionType.OVERRIDE_APPROVED -> Triple(semantic.warningBg, semantic.warningFg, actionType.replace("_", " "))

  AuditActionType.KITCHEN_STATUS_CHANGED,
  AuditActionType.ITEM_AVAILABILITY_CHANGED -> Triple(semantic.kitchenBg, semantic.kitchenFg, actionType.replace("_", " "))

  AuditActionType.SALE_COMPLETED,
  AuditActionType.STOCK_ADDED,
  AuditActionType.CREDIT_PAYMENT -> Triple(semantic.successBg, semantic.successFg, actionType.replace("_", " "))

  else -> Triple(semantic.infoBg, semantic.infoFg, actionType.replace("_", " "))
}
