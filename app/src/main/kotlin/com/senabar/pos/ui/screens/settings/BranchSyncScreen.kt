package com.senabar.pos.ui.screens.settings

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.SenaBarCatalogSeed
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.ui.theme.SenaBarTheme
import java.io.File

@Composable
fun BranchSyncScreen(
  branch: BranchConfigEntity,
  pendingSyncCount: Int,
  isSyncing: Boolean,
  onCreateGoogleSheet: () -> Unit,
  onLinkExistingSheet: (String) -> Unit,
  onSyncNow: () -> Unit,
  onExportCsv: (onReady: (File) -> Unit) -> Unit,
  onShareableUri: (File) -> android.net.Uri,
  onSaveBranchInfo: (
    businessName: String,
    businessType: String,
    branchName: String,
    branchCode: String,
    location: String,
    phone: String,
    tillOrPaybill: String,
    kraPin: String,
    customReceiptNote: String
  ) -> Unit
) {
  val context = LocalContext.current
  val semantic = SenaBarTheme.colors
  var existingSheetId by remember { mutableStateOf(branch.googleSpreadsheetId) }

  var businessName by remember(branch.branchId) { mutableStateOf(branch.businessName) }
  var businessType by remember(branch.branchId) { mutableStateOf(branch.businessType) }
  var branchName by remember(branch.branchId) { mutableStateOf(branch.branchName) }
  var branchCode by remember(branch.branchId) { mutableStateOf(branch.branchCode) }
  var location by remember(branch.branchId) { mutableStateOf(branch.location) }
  var phone by remember(branch.branchId) { mutableStateOf(branch.phone) }
  var tillOrPaybill by remember(branch.branchId) { mutableStateOf(branch.tillOrPaybill) }
  var kraPin by remember(branch.branchId) { mutableStateOf(branch.kraPin) }
  var customReceiptNote by remember(branch.branchId) { mutableStateOf(branch.customReceiptNote) }

  val isConnected = branch.googleSpreadsheetId.isNotBlank()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // Google Drive / Sheets Database Sync Card
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      shape = RoundedCornerShape(14.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            if (isConnected) Icons.Default.CloudDone else Icons.Default.CloudSync,
            contentDescription = null,
            tint = if (isConnected) semantic.successFg else MaterialTheme.colorScheme.primary
          )
          Text(
            "Google Drive & Sheets Sync",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
        }

        Surface(
          color = if (isConnected) semantic.successBg else semantic.warningBg,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              if (isConnected) "Linked: ${branch.googleSpreadsheetName.ifBlank { branch.googleSpreadsheetId }}"
              else "Offline Local Mode (Connect Owner's Google Account to sync)",
              color = if (isConnected) semantic.successFg else semantic.warningFg,
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.bodyMedium
            )
            if (branch.googleAccountEmail.isNotBlank()) {
              Text(
                "Google Account: ${branch.googleAccountEmail}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Text(
              "Drive Folder: SENA-BAR POS Backups/${branch.branchName}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              "Pending records in queue: $pendingSyncCount",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface
            )
            if (branch.lastSyncedAt > 0L) {
              Text(
                "Last synced: ${KesFormatter.formatTimestamp(branch.lastSyncedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Text(
              branch.lastSyncMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = onCreateGoogleSheet,
            enabled = !isSyncing,
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
              )
              Spacer(Modifier.width(6.dp))
            }
            Text(
              if (isConnected) "Create New Sheet" else "Connect & Create",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          if (isConnected) {
            OutlinedButton(
              onClick = onSyncNow,
              enabled = !isSyncing,
              modifier = Modifier.heightIn(min = 44.dp)
            ) {
              Text("Sync Now", maxLines = 1, softWrap = false)
            }
          }
        }

        HorizontalDivider()
        Text(
          "Multi-Terminal Venue Sync (Optional): Paste an existing Branch Google Sheet ID to link Bar, Waiter, and Kitchen KDS devices.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = existingSheetId,
            onValueChange = { existingSheetId = it },
            label = { Text("Google Sheet ID", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedButton(
            onClick = { onLinkExistingSheet(existingSheetId) },
            enabled = !isSyncing && existingSheetId.isNotBlank(),
            modifier = Modifier.heightIn(min = 48.dp)
          ) { Text("Link", maxLines = 1, softWrap = false) }
        }

        HorizontalDivider()
        OutlinedButton(
          onClick = {
            onExportCsv { file ->
              val uri = onShareableUri(file)
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SENA-BAR v1.2 Backup - ${branch.branchName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              context.startActivity(Intent.createChooser(shareIntent, "Export CSV Backup to Drive / Email / WhatsApp"))
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Export Offline CSV Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }

    // Venue Profile & Receipt Settings Card
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      shape = RoundedCornerShape(14.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text("Venue Profile & Receipt Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
          value = businessName,
          onValueChange = { businessName = it },
          label = { Text("Business Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Text("Business Type", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(SenaBarCatalogSeed.BUSINESS_TYPES) { type ->
            FilterChip(
              selected = businessType == type,
              onClick = { businessType = type },
              label = { Text(type, maxLines = 1, softWrap = false) }
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = branchName,
            onValueChange = { branchName = it },
            label = { Text("Branch Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.weight(1.4f)
          )
          OutlinedTextField(
            value = branchCode,
            onValueChange = { if (it.length <= 6) branchCode = it.uppercase() },
            label = { Text("Code", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.weight(0.7f)
          )
        }
        OutlinedTextField(
          value = location,
          onValueChange = { location = it },
          label = { Text("Location", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = tillOrPaybill,
            onValueChange = { tillOrPaybill = it },
            label = { Text("M-Pesa Till", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
        OutlinedTextField(
          value = kraPin,
          onValueChange = { kraPin = it.uppercase() },
          label = { Text("KRA PIN (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = customReceiptNote,
          onValueChange = { customReceiptNote = it },
          label = { Text("Receipt Message (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. Live Rhumba every Friday! Drink responsibly.") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Text(
          "Permanent Receipt Footer: \"${ReceiptFormatter.MANDATORY_RECEIPT_FOOTER}\"",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(2.dp))
        Button(
          onClick = {
            onSaveBranchInfo(
              businessName, businessType, branchName, branchCode,
              location, phone, tillOrPaybill, kraPin, customReceiptNote
            )
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
        ) {
          Text("Save Venue Details", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}
