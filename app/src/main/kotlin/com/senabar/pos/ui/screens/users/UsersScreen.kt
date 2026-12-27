package com.senabar.pos.ui.screens.users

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.security.PinHasher
import com.senabar.pos.core.security.TaskPermissions
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.data.local.entity.UserEntity
import com.senabar.pos.ui.theme.SenaBarTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsersScreen(
  users: List<UserEntity>,
  onCreateUser: (fullName: String, role: UserRole, pin: String, permissions: TaskPermissions) -> Unit,
  onUpdateUser: (userId: String, fullName: String, role: UserRole, permissions: TaskPermissions, isActive: Boolean, newPin: String?) -> Unit
) {
  val semantic = SenaBarTheme.colors
  var showAddDialog by remember { mutableStateOf(false) }
  var editingUser by remember { mutableStateOf<UserEntity?>(null) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "Staff & 4-Role Security",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            "Manager • Supervisor • Waiter • Chef / Kitchen (KDS).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = { showAddDialog = true },
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
          Text("+ Staff", maxLines = 1, softWrap = false)
        }
      }
    }

    items(users, key = { it.id }) { user ->
      val role = UserRole.fromString(user.role)
      val (badgeBg, badgeFg) = when (role) {
        UserRole.MANAGER -> semantic.successBg to semantic.successFg
        UserRole.SUPERVISOR -> semantic.barBg to semantic.barFg
        UserRole.WAITER -> semantic.warningBg to semantic.warningFg
        UserRole.CHEF_KITCHEN -> semantic.kitchenBg to semantic.kitchenFg
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(12.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                user.fullName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                  Text(
                    "${role.badgeLabel} • ${role.displayName}",
                    color = badgeFg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                  )
                }
                if (!user.isActive) {
                  Surface(color = semantic.dangerBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                      "INACTIVE",
                      color = semantic.dangerFg,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      softWrap = false,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                  }
                }
              }
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
              onClick = { editingUser = user },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
              Text("Edit", maxLines = 1, softWrap = false)
            }
          }

          val summary = when (role) {
            UserRole.MANAGER -> "Full Access: POS Orders, Pricing/Margins, Staff, Audit Trail, Google Sync & Read-Only KDS Tracking"
            UserRole.SUPERVISOR -> "Floor Lead: POS Orders, Approve Void/Discount PIN Overrides, Stock Receiving, Shift Reports, Audit & Read-Only KDS"
            UserRole.WAITER -> "Service: POS Orders & Tabs, Send KOT to Kitchen, Print Receipts, Own Shift Sales & Read-Only Pick-Up Alerts"
            UserRole.CHEF_KITCHEN -> "Kitchen Exclusive: In Process Cooking & Pick-Up Approval Controls + Real-time Menu 86 Toggle"
          }
          Text(
            summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }
  }

  if (showAddDialog) {
    StaffEditorDialog(
      title = "Add Venue Staff Member",
      initialName = "",
      initialRole = UserRole.WAITER,
      initialPermissions = TaskPermissions.defaultFor(UserRole.WAITER),
      initialActive = true,
      requirePin = true,
      onDismiss = { showAddDialog = false },
      onSave = { name, role, perms, _, pin ->
        onCreateUser(name, role, pin!!, perms)
        showAddDialog = false
      }
    )
  }

  editingUser?.let { target ->
    val role = UserRole.fromString(target.role)
    StaffEditorDialog(
      title = "Edit ${target.fullName}",
      initialName = target.fullName,
      initialRole = role,
      initialPermissions = target.toAuthenticatedUser().permissions,
      initialActive = target.isActive,
      requirePin = false,
      onDismiss = { editingUser = null },
      onSave = { name, newRole, perms, active, newPin ->
        onUpdateUser(target.id, name, newRole, perms, active, newPin?.takeIf { it.isNotBlank() })
        editingUser = null
      }
    )
  }
}

@Composable
private fun StaffEditorDialog(
  title: String,
  initialName: String,
  initialRole: UserRole,
  initialPermissions: TaskPermissions,
  initialActive: Boolean,
  requirePin: Boolean,
  onDismiss: () -> Unit,
  onSave: (String, UserRole, TaskPermissions, Boolean, String?) -> Unit
) {
  var name by remember { mutableStateOf(initialName) }
  var role by remember { mutableStateOf(initialRole) }
  var perms by remember { mutableStateOf(initialPermissions) }
  var isActive by remember { mutableStateOf(initialActive) }
  var pin by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Staff Full Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = pin,
          onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
          label = {
            Text(
              if (requirePin) "Login PIN (4-6 digits) *" else "Reset PIN (optional)",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Text("Hospitality Role (4 Roles)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(UserRole.entries) { option ->
            FilterChip(
              selected = role == option,
              onClick = {
                role = option
                perms = TaskPermissions.defaultFor(option)
              },
              label = { Text(option.displayName, maxLines = 1, softWrap = false) }
            )
          }
        }

        if (role == UserRole.SUPERVISOR) {
          HorizontalDivider()
          Text("Supervisor Task Controls", style = MaterialTheme.typography.labelLarge)
          PermissionSwitch("Receive & Adjust Stock", perms.canReceiveStock) { perms = perms.copy(canReceiveStock = it) }
          PermissionSwitch("Approve Voids & Overrides", perms.canVoidSales) { perms = perms.copy(canVoidSales = it) }
          PermissionSwitch("Approve Discounts", perms.canApplyDiscounts) { perms = perms.copy(canApplyDiscounts = it) }
          PermissionSwitch("Manage Menu Items", perms.canManageMenu) { perms = perms.copy(canManageMenu = it) }
          PermissionSwitch("Record Shift Expenses", perms.canRecordExpenses) { perms = perms.copy(canRecordExpenses = it) }
          PermissionSwitch("Toggle Menu 86 Availability", perms.canToggleKitchenAvailability) {
            perms = perms.copy(canToggleKitchenAvailability = it)
          }
        } else {
          val roleDesc = when (role) {
            UserRole.MANAGER -> "Full access to POS orders, profit reports, staff roles, audit trail, and Google Sheets sync. Kitchen cooking/pick-up controls remain Chef-only."
            UserRole.WAITER -> "POS orders, table/tab management, receipts, and own shift sales. Voids & discounts require Supervisor/Manager PIN override."
            UserRole.CHEF_KITCHEN -> "Exclusive control over Kitchen Display (In Process Cooking & Approval for Pick Up) plus real-time Menu 86 toggle."
            else -> ""
          }
          Text(roleDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        if (!requirePin) {
          HorizontalDivider()
          PermissionSwitch("Account Active (Can Sign In)", isActive) { isActive = it }
        }
      }
    },
    confirmButton = {
      val pinOk = if (requirePin) PinHasher.isValidPinFormat(pin) else (pin.isEmpty() || PinHasher.isValidPinFormat(pin))
      Button(
        onClick = { onSave(name, role, perms, isActive, pin) },
        enabled = name.isNotBlank() && pinOk
      ) { Text("Save Staff") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )
}

@Composable
private fun PermissionSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Spacer(Modifier.width(8.dp))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
