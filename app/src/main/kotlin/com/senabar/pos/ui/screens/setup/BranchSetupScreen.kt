package com.senabar.pos.ui.screens.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.R
import com.senabar.pos.core.security.PinHasher
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.SenaBarCatalogSeed
import com.senabar.pos.domain.repository.DefaultStaffSetup

@Composable
fun BranchSetupScreen(
  onCompleteSetup: (
    businessName: String,
    businessType: String,
    branchName: String,
    branchCode: String,
    location: String,
    phone: String,
    tillOrPaybill: String,
    kraPin: String,
    managerName: String,
    managerPin: String,
    seedStarterCatalog: Boolean,
    defaultStaff: DefaultStaffSetup?
  ) -> Unit
) {
  var businessName by remember { mutableStateOf("") }
  var businessType by remember { mutableStateOf(SenaBarCatalogSeed.BUSINESS_TYPES.first()) }
  var branchName by remember { mutableStateOf("") }
  var branchCode by remember { mutableStateOf("") }
  var location by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var tillOrPaybill by remember { mutableStateOf("") }
  var kraPin by remember { mutableStateOf("") }

  var managerName by remember { mutableStateOf("") }
  var managerPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }

  var includeQuickTeam by remember { mutableStateOf(false) }
  var supervisorName by remember { mutableStateOf("Floor Supervisor") }
  var supervisorPin by remember { mutableStateOf("") }
  var waiterName by remember { mutableStateOf("Head Waiter") }
  var waiterPin by remember { mutableStateOf("") }
  var chefName by remember { mutableStateOf("Head Chef") }
  var chefPin by remember { mutableStateOf("") }

  var seedStarterCatalog by remember { mutableStateOf(true) }
  var validationError by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Image(
      painter = painterResource(id = R.drawable.brand_logo),
      contentDescription = "SENA-BAR Logo",
      modifier = Modifier
        .size(68.dp)
        .clip(RoundedCornerShape(16.dp))
    )
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(20.dp)) {
      Text(
        text = "SENA-BAR v1.2",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
      )
    }
    Text(
      text = "Bar & Restaurant POS Setup",
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )
    Text(
      text = "Configure your bar, lounge, or restaurant terminal in KES. Offline-first with 4-role staff PINs, Kitchen Display (KDS), and Google Drive/Sheets backup.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth()
    )

    // 1. Venue & Branch Profile
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          "1. Venue & Branch Details",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary
        )
        OutlinedTextField(
          value = businessName,
          onValueChange = { businessName = it },
          label = { Text("Business / Venue Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. Sena Lounge & Grill") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Text("Business Type", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(SenaBarCatalogSeed.BUSINESS_TYPES) { type ->
            FilterChip(
              selected = businessType == type,
              onClick = { businessType = type },
              label = { Text(type, maxLines = 1, softWrap = false) }
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = branchName,
            onValueChange = { branchName = it },
            label = { Text("Branch Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("Westlands Main") },
            singleLine = true,
            modifier = Modifier.weight(1.4f)
          )
          OutlinedTextField(
            value = branchCode,
            onValueChange = { if (it.length <= 6) branchCode = it.uppercase() },
            label = { Text("Code", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("WST") },
            singleLine = true,
            modifier = Modifier.weight(0.7f)
          )
        }
        OutlinedTextField(
          value = location,
          onValueChange = { location = it },
          label = { Text("Location / Town", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. Woodvale Grove, Westlands") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("07XX XXX XXX") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = tillOrPaybill,
            onValueChange = { tillOrPaybill = it },
            label = { Text("M-Pesa Till", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("884210") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
        OutlinedTextField(
          value = kraPin,
          onValueChange = { kraPin = it.uppercase() },
          label = { Text("KRA PIN (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. P051234567X") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }

    // 2. Manager Account & Starter Menu
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          "2. Initial Manager Account",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary
        )
        OutlinedTextField(
          value = managerName,
          onValueChange = { managerName = it },
          label = { Text("Manager Full Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. Grace Wanjiku") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = managerPin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) managerPin = it },
            label = { Text("PIN (4-6) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = confirmPin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
            label = { Text("Confirm *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Checkbox(
            checked = seedStarterCatalog,
            onCheckedChange = { seedStarterCatalog = it }
          )
          Spacer(Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Load Kenyan Beers & Restaurant Menu",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold
            )
            Text(
              "Pre-loads 81 authentic Kenyan beers, spirits, cocktails, Nyama Choma, Tilapia, Ugali & sides in KES.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    // 3. Optional Quick Setup for Supervisor, Waiter & Chef PINs
    Card(
      modifier = Modifier.fillMaxWidth(),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "3. Quick Staff PINs (Optional)",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary
            )
            Text(
              "Create Supervisor, Waiter & Chef/Kitchen accounts now (or add later under Staff).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Spacer(Modifier.width(8.dp))
          Switch(checked = includeQuickTeam, onCheckedChange = { includeQuickTeam = it })
        }

        if (includeQuickTeam) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = supervisorName,
              onValueChange = { supervisorName = it },
              label = { Text("Supervisor", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              singleLine = true,
              modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
              value = supervisorPin,
              onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) supervisorPin = it },
              label = { Text("PIN", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(0.8f)
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = waiterName,
              onValueChange = { waiterName = it },
              label = { Text("Waiter", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              singleLine = true,
              modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
              value = waiterPin,
              onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) waiterPin = it },
              label = { Text("PIN", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(0.8f)
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = chefName,
              onValueChange = { chefName = it },
              label = { Text("Chef / KDS", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              singleLine = true,
              modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
              value = chefPin,
              onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) chefPin = it },
              label = { Text("PIN", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.weight(0.8f)
            )
          }
        }
      }
    }

    if (validationError != null) {
      Text(
        text = validationError!!,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth()
      )
    }

    Button(
      onClick = {
        validationError = when {
          businessName.isBlank() -> "Please enter your Bar / Restaurant Name."
          branchName.isBlank() -> "Please enter the Branch Name."
          managerName.isBlank() -> "Please enter the Manager Name."
          !PinHasher.isValidPinFormat(managerPin) -> "Manager PIN must be 4 to 6 digits."
          managerPin != confirmPin -> "Manager PINs do not match."
          includeQuickTeam && supervisorPin.isNotBlank() && !PinHasher.isValidPinFormat(supervisorPin) ->
            "Supervisor PIN must be 4 to 6 digits."
          includeQuickTeam && waiterPin.isNotBlank() && !PinHasher.isValidPinFormat(waiterPin) ->
            "Waiter PIN must be 4 to 6 digits."
          includeQuickTeam && chefPin.isNotBlank() && !PinHasher.isValidPinFormat(chefPin) ->
            "Chef/Kitchen PIN must be 4 to 6 digits."
          else -> null
        }
        if (validationError == null) {
          val staff = if (includeQuickTeam) {
            DefaultStaffSetup(
              supervisorName = supervisorName,
              supervisorPin = supervisorPin,
              waiterName = waiterName,
              waiterPin = waiterPin,
              chefName = chefName,
              chefPin = chefPin
            )
          } else null
          onCompleteSetup(
            businessName, businessType, branchName, branchCode,
            location, phone, tillOrPaybill, kraPin,
            managerName, managerPin, seedStarterCatalog, staff
          )
        }
      },
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp),
      shape = RoundedCornerShape(12.dp)
    ) {
      Text(
        "Save Venue & Launch POS",
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Text(
      text = ReceiptFormatter.MANDATORY_RECEIPT_FOOTER,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp)
    )
    Spacer(Modifier.height(4.dp))
  }
}
