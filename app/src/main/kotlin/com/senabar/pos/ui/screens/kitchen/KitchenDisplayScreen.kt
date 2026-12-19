package com.senabar.pos.ui.screens.kitchen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.unit.sp
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.entity.KitchenStatus
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.domain.repository.KitchenOrderTicket
import com.senabar.pos.ui.theme.KitchenStationForest
import com.senabar.pos.ui.theme.KitchenStationForestLight
import com.senabar.pos.ui.theme.SenaGreenDeep
import com.senabar.pos.ui.theme.SenaGreenPrimary
import com.senabar.pos.ui.theme.SenaMintContainer
import com.senabar.pos.ui.theme.SenaSurfaceVariant
import com.senabar.pos.ui.theme.StatusDanger
import com.senabar.pos.ui.theme.StatusDangerLight
import com.senabar.pos.ui.theme.StatusInfo
import com.senabar.pos.ui.theme.StatusInfoLight
import com.senabar.pos.ui.theme.StatusSuccess
import com.senabar.pos.ui.theme.StatusSuccessLight
import com.senabar.pos.ui.theme.StatusWarning
import com.senabar.pos.ui.theme.StatusWarningLight
import kotlinx.coroutines.delay

@Composable
fun KitchenDisplayScreen(
  user: AuthenticatedUser,
  tickets: List<KitchenOrderTicket>,
  products: List<ProductEntity>,
  onUpdateTicketStatus: (saleId: String, newStatus: String) -> Unit,
  onToggleItemAvailability: (productId: String, isAvailable: Boolean, reason: String) -> Unit
) {
  // STRICT RULE: ONLY CHEF_KITCHEN can execute "In Process Cooking" / "Approval for Pick Up"
  val canUpdateStatus =
    user.role == UserRole.CHEF_KITCHEN && AuthorizationGuard.hasPermission(user, Permission.UPDATE_KITCHEN_STATUS)
  val canToggle86 = AuthorizationGuard.hasPermission(user, Permission.TOGGLE_ITEM_AVAILABILITY)

  var selectedSection by remember(canToggle86) { mutableIntStateOf(0) }
  var statusFilter by remember { mutableStateOf("ACTIVE") }

  // Live ticker every 30s so elapsed kitchen minutes stay fresh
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

  Column(modifier = Modifier.fillMaxSize()) {
    if (canToggle86) {
      PrimaryTabRow(selectedTabIndex = selectedSection) {
        Tab(
          selected = selectedSection == 0,
          onClick = { selectedSection = 0 },
          text = {
            Text(
              "Order Queue (${pendingCount + preparingCount + readyCount})",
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
      // Read-only banner for Manager, Supervisor, and Waiter (ONLY Chef/Kitchen can update status)
      if (!canUpdateStatus) {
        Surface(
          color = if (readyCount > 0) StatusSuccessLight else SenaMintContainer,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              if (readyCount > 0) Icons.Default.NotificationsActive else Icons.Default.Lock,
              contentDescription = null,
              tint = if (readyCount > 0) StatusSuccess else SenaGreenDeep,
              modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (readyCount > 0) {
                  "$readyCount Order(s) Approved for Pick Up!"
                } else {
                  "Kitchen Queue (Read-Only View)"
                },
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = if (readyCount > 0) StatusSuccess else SenaGreenDeep,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "Read-Only: Log in with Chef / Kitchen credentials to update Cooking or Pick-Up Approval status.",
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      // Status Filter Strip
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surface)
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
      // Menu 86 / Availability Section
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        item {
          Surface(
            color = SenaMintContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              "Toggle any dish OFF to immediately 86 (Out of Stock) it across all POS screens. Every change is logged to the Audit Trail.",
              style = MaterialTheme.typography.labelSmall,
              color = SenaGreenDeep,
              modifier = Modifier.padding(10.dp)
            )
          }
        }

        items(kitchenProducts, key = { it.id }) { item ->
          Card(
            modifier = Modifier
              .fillMaxWidth()
              .wrapContentHeight(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
              1.dp,
              if (!item.isAvailable) StatusDanger.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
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
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  item.name,
                  fontSize = 14.sp,
                  lineHeight = 19.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  "${item.category} • ${item.unit} • Stock: ${KesFormatter.formatQty(item.stockQty)}",
                  fontSize = 11.sp,
                  lineHeight = 14.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Surface(
                  color = if (item.isAvailable) StatusSuccessLight else StatusDangerLight,
                  shape = RoundedCornerShape(6.dp)
                ) {
                  Text(
                    text = if (item.isAvailable) "AVAILABLE ON MENU" else "86'd / OUT OF STOCK",
                    color = if (item.isAvailable) StatusSuccess else StatusDanger,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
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

@Composable
private fun KitchenTicketCard(
  ticket: KitchenOrderTicket,
  nowMillis: Long,
  canUpdateStatus: Boolean,
  onAdvanceStatus: (String) -> Unit
) {
  val sale = ticket.sale
  val status = sale.kitchenStatus
  val (badgeBg, badgeFg, borderColor) = when (status) {
    KitchenStatus.PENDING -> Triple(StatusWarningLight, StatusWarning, StatusWarning)
    KitchenStatus.PREPARING -> Triple(StatusInfoLight, StatusInfo, StatusInfo)
    KitchenStatus.READY -> Triple(StatusSuccessLight, StatusSuccess, StatusSuccess)
    else -> Triple(SenaSurfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outline)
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
    modifier = Modifier
      .fillMaxWidth()
      .wrapContentHeight(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.65f)),
    shape = RoundedCornerShape(14.dp)
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // Top row: Table/Waiter (weight 1f) + Elapsed time on right
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            sale.tableOrTab.ifBlank { "Bar Counter" },
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            "${sale.receiptNo} • ${sale.waiterName}",
            fontSize = 11.sp,
            lineHeight = 14.sp,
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
            modifier = Modifier.size(13.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(Modifier.width(3.dp))
          Text(
            KesFormatter.formatElapsedMinutes(sale.createdAt, nowMillis),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
          )
        }
      }

      // Dedicated Status Badge row so long hospitality status never collides with table name
      Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
        Text(
          text = statusBadgeLabel,
          color = badgeFg,
          fontSize = 11.sp,
          lineHeight = 14.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
      }

      HorizontalDivider()

      // Kitchen Food Items
      ticket.kitchenItems.forEach { item ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(color = KitchenStationForestLight, shape = RoundedCornerShape(6.dp)) {
            Text(
              "${KesFormatter.formatQty(item.quantity)}x",
              color = KitchenStationForest,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              item.productName,
              fontSize = 14.sp,
              lineHeight = 18.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              item.unit,
              fontSize = 11.sp,
              lineHeight = 14.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      if (sale.orderNotes.isNotBlank()) {
        Surface(
          color = StatusWarningLight,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "CHEF NOTE: ${sale.orderNotes}",
            color = StatusWarning,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(8.dp)
          )
        }
      }

      // Chef/Kitchen-ONLY Action Button
      if (canUpdateStatus && nextStatus != null && nextActionLabel != null) {
        val btnColor = when (nextStatus) {
          KitchenStatus.PREPARING -> StatusInfo
          KitchenStatus.READY -> StatusSuccess
          else -> SenaGreenPrimary
        }
        Button(
          onClick = { onAdvanceStatus(nextStatus) },
          colors = ButtonDefaults.buttonColors(containerColor = btnColor),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Icon(
            if (nextStatus == KitchenStatus.PREPARING) Icons.Default.LocalFireDepartment else Icons.Default.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(nextActionLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
      }
    }
  }
}
