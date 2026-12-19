package com.senabar.pos.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.senabar.pos.R
import com.senabar.pos.core.security.LockoutState
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.ReceiptFormatter
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.data.local.entity.UserEntity
import com.senabar.pos.ui.theme.BarStationTeal
import com.senabar.pos.ui.theme.BarStationTealLight
import com.senabar.pos.ui.theme.SenaGreenDeep
import com.senabar.pos.ui.theme.SenaGreenPrimary
import com.senabar.pos.ui.theme.SenaMintContainer
import com.senabar.pos.ui.theme.StatusDanger
import com.senabar.pos.ui.theme.StatusDangerLight
import com.senabar.pos.ui.theme.StatusWarning
import com.senabar.pos.ui.theme.StatusWarningLight
import kotlinx.coroutines.delay

@Composable
fun PinLoginScreen(
  branch: BranchConfigEntity,
  users: List<UserEntity>,
  lockoutState: LockoutState,
  onLogin: (userId: String, pin: String, onResult: (Boolean, String?) -> Unit) -> Unit
) {
  var selectedRoleFilter by remember { mutableStateOf<UserRole?>(null) }
  val visibleUsers = remember(users, selectedRoleFilter) {
    if (selectedRoleFilter == null) users
    else users.filter { UserRole.fromString(it.role) == selectedRoleFilter }
  }

  var selectedUserId by remember(visibleUsers) { mutableStateOf(visibleUsers.firstOrNull()?.id.orEmpty()) }
  var pin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val isLocked = lockoutState.isLocked(nowMillis)
  val remainingSeconds = lockoutState.remainingLockSeconds(nowMillis)

  LaunchedEffect(lockoutState.lockedUntilMillis) {
    while (lockoutState.isLocked(System.currentTimeMillis())) {
      nowMillis = System.currentTimeMillis()
      delay(1_000L)
    }
    nowMillis = System.currentTimeMillis()
  }

  LaunchedEffect(visibleUsers) {
    if (visibleUsers.none { it.id == selectedUserId } && visibleUsers.isNotEmpty()) {
      selectedUserId = visibleUsers.first().id
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Crisp Green Branded Header Banner
    Surface(
      color = SenaGreenPrimary,
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Image(
          painter = painterResource(id = R.drawable.brand_logo),
          contentDescription = "SENA-BAR Logo",
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "SENA-BAR v1.2",
            style = MaterialTheme.typography.labelLarge,
            color = SenaMintContainer,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = branch.businessName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "${branch.branchName} • ${branch.businessType}",
            style = MaterialTheme.typography.labelSmall,
            color = SenaMintContainer
          )
        }
      }
    }

    // Quick Role Filter Chips (4 Roles)
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
      item {
        FilterChip(
          selected = selectedRoleFilter == null,
          onClick = { selectedRoleFilter = null },
          label = { Text("All Staff (${users.size})") }
        )
      }
      items(UserRole.entries) { role ->
        val count = users.count { UserRole.fromString(it.role) == role }
        if (count > 0) {
          FilterChip(
            selected = selectedRoleFilter == role,
            onClick = { selectedRoleFilter = if (selectedRoleFilter == role) null else role },
            label = { Text("${role.displayName} ($count)") }
          )
        }
      }
    }

    Text("Select Staff Account", style = MaterialTheme.typography.titleMedium)

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
      items(visibleUsers, key = { it.id }) { user ->
        val selected = user.id == selectedUserId
        val role = UserRole.fromString(user.role)
        val (badgeBg, badgeFg) = roleBadgeColors(role)

        Card(
          modifier = Modifier.clickable {
            selectedUserId = user.id
            pin = ""
            errorText = null
          },
          colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
          ),
          border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
          ),
          shape = RoundedCornerShape(14.dp)
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(
              user.fullName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
            Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
              Text(
                "${role.badgeLabel} • ${role.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = badgeFg,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }
          }
        }
      }
    }

    if (isLocked) {
      Surface(
        color = StatusDangerLight,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StatusDanger),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Icon(Icons.Default.LockClock, contentDescription = null, tint = StatusDanger)
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Terminal locked due to failed PIN attempts. Retry in ${remainingSeconds}s.",
            color = StatusDanger,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
          )
        }
      }
    }

    // PIN dots indicator
    Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(vertical = 4.dp)
    ) {
      repeat(6) { idx ->
        val filled = idx < pin.length
        Box(
          modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(
              if (filled) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outline
            )
        )
      }
    }

    if (errorText != null && !isLocked) {
      Text(
        errorText!!,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center
      )
    }

    // Large counter-friendly numeric keypad
    val rows = listOf(
      listOf("1", "2", "3"),
      listOf("4", "5", "6"),
      listOf("7", "8", "9")
    )
    Column(
      modifier = Modifier.fillMaxWidth(0.85f),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      rows.forEach { row ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          row.forEach { digit ->
            Surface(
              modifier = Modifier
                .weight(1f)
                .height(58.dp)
                .clickable(enabled = !isLocked) {
                  if (pin.length < 6) {
                    pin += digit
                    errorText = null
                  }
                },
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(digit, style = MaterialTheme.typography.headlineSmall)
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        FilledTonalButton(
          onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
          enabled = !isLocked,
          modifier = Modifier
            .weight(1f)
            .height(58.dp),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
        }
        Surface(
          modifier = Modifier
            .weight(1f)
            .height(58.dp)
            .clickable(enabled = !isLocked) {
              if (pin.length < 6) {
                pin += "0"
                errorText = null
              }
            },
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text("0", style = MaterialTheme.typography.headlineSmall)
          }
        }
        Button(
          onClick = {
            if (selectedUserId.isBlank()) {
              errorText = "Select a staff account first."
            } else if (pin.length < 4) {
              errorText = "Enter your 4 to 6 digit PIN."
            } else {
              onLogin(selectedUserId, pin) { ok, err ->
                if (!ok) {
                  errorText = err ?: "Incorrect PIN. Attempt logged in Audit Trail."
                  pin = ""
                }
              }
            }
          },
          enabled = !isLocked,
          modifier = Modifier
            .weight(1f)
            .height(58.dp),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(Icons.Default.Check, contentDescription = "Sign In")
        }
      }
    }

    Spacer(Modifier.height(4.dp))
    Text(
      ReceiptFormatter.APP_BRAND_FOOTER,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

private fun roleBadgeColors(role: UserRole) = when (role) {
  UserRole.MANAGER -> SenaMintContainer to SenaGreenDeep
  UserRole.SUPERVISOR -> BarStationTealLight to BarStationTeal
  UserRole.WAITER -> StatusWarningLight to StatusWarning
  UserRole.CHEF_KITCHEN -> SenaMintContainer to SenaGreenPrimary
}
