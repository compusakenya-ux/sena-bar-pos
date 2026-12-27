package com.senabar.pos.ui.screens.kitchen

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.entity.KitchenStatus
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.domain.repository.KitchenOrderTicket
import com.senabar.pos.ui.theme.SenaBarTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KitchenDisplayScreen(
  user: AuthenticatedUser,
  tickets: List<KitchenOrderTicket>,
  products: List<ProductEntity>,
  onUpdateTicketStatus: (saleId: String, newStatus: String) -> Unit,
  onToggleItemAvailability: (productId: String, isAvailable: Boolean, reason: String) -> Unit
) {
  val semantic = SenaBarTheme.colors
  // STRICT RULE: ONLY CHEF_KITCHEN can execute "In Process Cooking" / "Approval for Pick Up"
  val canUpdateStatus =
    user.role == UserRole.CHEF_KITCHEN && AuthorizationGuard.hasPermission(user, Permission.UPDATE_KITCHEN_STATUS)
  val canToggle86 = AuthorizationGuard.hasPermission(user, Permission.TOGGLE_ITEM_AVAILABILITY)

  var selectedSection by remember(canToggle86) { mutableIntStateOf(0) }
  var statusFilter by remember { mutableStateOf("ACTIVE") }

  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(30_000L)
      nowMillis = System.currentTimeMillis()
    }
  }

  val pendingCount = tickets.count { it.sale.kitchenStatus == KitchenStatus.PENDING }
  val preparingCount = tickets.count { it.sale.kitchenStatus == KitchenStatus.PREPARING }
  val readyCount = tickets.count { it.sale.kitchenStatus == KitchenStatus.READY }

  val filteredTickets = remember(tickets, statusFilter) {
    when (statusFilter) {
      "ACTIVE" -> tickets.filter { it.sale.kitchenStatus in KitchenStatus.ACTIVE_TICKET_STATUSES }
      else -> tickets.filter { it.sale.kitchenStatus == statusFilter }
    }
  }

  val kitchenProducts = remember(products) {
    products.filter { it.station.equals(ProductStation.KITCHEN, ignoreCase = true) }
      .sortedWith(compareBy<ProductEntity> { it.isAvailable }.thenBy { it.category }.thenBy { it.name })
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    if (canToggle86) {
      PrimaryTabRow(selectedTabIndex = selectedSection) {
        Tab(
          selected = selectedSection == 0,
          onClick = { selectedSection = 0 },
          text = {
            Text(
              "Queue (${pendingCount + preparingCount + readyCount})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        )
        val count86d = kitchenProducts.count { !it.isAvailable }
        Tab(
          selected = selectedSection == 1,
          onClick = { selectedSection = 1 },
          text = {
            Text(
              "Menu 86${if (count86d > 0) " ($count86d)" else ""}",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        )
      }
    }

    if (!canToggle86 || selectedSection == 0) {
      if (!canUpdateStatus) {
        Surface(
          color = if (readyCount > 0) semantic.successBg else MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              if (readyCount > 0) Icons.Default.NotificationsActive else Icons.Default.Lock,
              contentDescription = null,
              tint = if (readyCount > 0) semantic.successFg else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (readyCount > 0) {
                  "$readyCount Order(s) Approved for Pick Up!"
                } else {
                  "Kitchen Queue (Read-Only View)"
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (readyCount > 0) semantic.successFg else MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "Read-Only: Log in with Chef / Kitchen credentials to update Cooking or Pick-Up Approval status.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 12.dp, vertical = 8.dp)
      ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          item {
            FilterChip(
              selected = statusFilter == "ACTIVE",
              onClick = { statusFilter = "ACTIVE" },
              label = { Text("Active (${pendingCount + preparingCount + readyCount})", maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = statusFilter == KitchenStatus.PENDING,
              onClick = { statusFilter = KitchenStatus.PENDING },
              label = { Text("Pending ($pendingCount)", maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = statusFilter == KitchenStatus.PREPARING,
              onClick = { statusFilter = KitchenStatus.PREPARING },
              label = { Text("In Process ($preparingCount)", maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = statusFilter == KitchenStatus.READY,
              onClick = { statusFilter = KitchenStatus.READY },
              label = { Text("Pick Up ($readyCount)", maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = statusFilter == KitchenStatus.SERVED,
              onClick = { statusFilter = KitchenStatus.SERVED },
              label = { Text("Picked Up", maxLines = 1, softWrap = false) }
            )
          }
        }
      }

      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (filteredTickets.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  Icons.Default.Restaurant,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(36.dp)
                )
                Text("Kitchen queue is clear!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  "New Nyama Choma, Fish & Food orders from POS will appear here live.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        items(filteredTickets, key = { it.sale.id }) { ticket ->
          KitchenTicketCard(
            ticket = ticket,
            nowMillis = nowMillis,
            canUpdateStatus = canUpdateStatus,
            onAdvanceStatus = { next -> onUpdateTicketStatus(ticket.sale.id, next) }
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        item {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              "Toggle any dish OFF to immediately 86 (Out of Stock) it across all POS screens. Every change is logged to the Audit Trail.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(10.dp)
            )
          }
        }

        items(kitchenProducts, key = { it.id }) { item ->
          Card(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 68.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
              1.dp,
              if (!item.isAvailable) semantic.dangerFg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
            ),
            shape = RoundedCornerShape(12.dp)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  item.name,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  "${item.category} • ${item.unit} • Stock: ${KesFormatter.formatQty(item.stockQty)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Surface(
                    color = if (item.isAvailable) semantic.successBg else semantic.dangerBg,
                    shape = RoundedCornerShape(6.dp)
                  ) {
                    Text(
                      text = if (item.isAvailable) "AVAILABLE ON MENU" else "86'd / OUT OF STOCK",
                      color = if (item.isAvailable) semantic.successFg else semantic.dangerFg,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      softWrap = false,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                }
              }
              Switch(
                checked = item.isAvailable,
                onCheckedChange = { available ->
                  val reason = if (available) "Restocked in Kitchen" else "86'd by Kitchen"
                  onToggleItemAvailability(item.id, available, reason)
                }
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KitchenTicketCard(
  ticket: KitchenOrderTicket,
  nowMillis: Long,
  canUpdateStatus: Boolean,
  onAdvanceStatus: (String) -> Unit
) {
  val semantic = SenaBarTheme.colors
  val sale = ticket.sale
  val status = sale.kitchenStatus
  val (badgeBg, badgeFg, borderColor) = when (status) {
    KitchenStatus.PENDING -> Triple(semantic.warningBg, semantic.warningFg, semantic.warningFg)
    KitchenStatus.PREPARING -> Triple(semantic.infoBg, semantic.infoFg, semantic.infoFg)
    KitchenStatus.READY -> Triple(semantic.successBg, semantic.successFg, semantic.successFg)
    else -> Triple(
      MaterialTheme.colorScheme.surfaceVariant,
      MaterialTheme.colorScheme.onSurfaceVariant,
      MaterialTheme.colorScheme.outline
    )
  }

  val statusBadgeLabel = when (status) {
    KitchenStatus.PENDING -> "PENDING"
    KitchenStatus.PREPARING -> "IN PROCESS COOKING"
    KitchenStatus.READY -> "APPROVED FOR PICK UP"
    KitchenStatus.SERVED -> "PICKED UP"
    else -> KitchenStatus.displayLabel(status).uppercase()
  }

  val nextStatus = KitchenStatus.nextStatus(status)
  val nextActionLabel = when (nextStatus) {
    KitchenStatus.PREPARING -> "In Process Cooking"
    KitchenStatus.READY -> "Approve for Pick Up"
    KitchenStatus.SERVED -> "Mark Picked Up"
    else -> null
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.65f)),
    shape = RoundedCornerShape(14.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            sale.tableOrTab.ifBlank { "Bar Counter" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            "${sale.receiptNo} • ${sale.waiterName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Default.Schedule,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(Modifier.width(3.dp))
          Text(
            KesFormatter.formatElapsedMinutes(sale.createdAt, nowMillis),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
          )
        }
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = statusBadgeLabel,
            color = badgeFg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }

      HorizontalDivider()

      ticket.kitchenItems.forEach { item ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(color = semantic.kitchenBg, shape = RoundedCornerShape(6.dp)) {
            Text(
              "${KesFormatter.formatQty(item.quantity)}x",
              color = semantic.kitchenFg,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              item.productName,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              item.unit,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      if (sale.orderNotes.isNotBlank()) {
        Surface(
          color = semantic.warningBg,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "CHEF NOTE: ${sale.orderNotes}",
            color = semantic.warningFg,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(8.dp)
          )
        }
      }

      if (canUpdateStatus && nextStatus != null && nextActionLabel != null) {
        val btnBg = when (nextStatus) {
          KitchenStatus.PREPARING -> MaterialTheme.colorScheme.secondary
          KitchenStatus.READY -> MaterialTheme.colorScheme.primary
          else -> MaterialTheme.colorScheme.primary
        }
        val btnFg = when (nextStatus) {
          KitchenStatus.PREPARING -> MaterialTheme.colorScheme.onSecondary
          else -> MaterialTheme.colorScheme.onPrimary
        }
        Button(
          onClick = { onAdvanceStatus(nextStatus) },
          colors = ButtonDefaults.buttonColors(containerColor = btnBg, contentColor = btnFg),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
        ) {
          Icon(
            if (nextStatus == KitchenStatus.PREPARING) Icons.Default.LocalFireDepartment else Icons.Default.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(
            nextActionLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}
