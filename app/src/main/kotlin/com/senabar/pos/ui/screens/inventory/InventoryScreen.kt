package com.senabar.pos.ui.screens.inventory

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.SenaBarCatalogSeed
import com.senabar.pos.data.local.entity.PriceHistoryEntity
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.data.local.entity.StockMovementEntity
import com.senabar.pos.data.local.entity.StockMovementType
import com.senabar.pos.ui.theme.SenaBarTheme
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
  user: AuthenticatedUser,
  products: List<ProductEntity>,
  observeStockHistory: (String) -> Flow<List<StockMovementEntity>>,
  observePriceHistory: (String) -> Flow<List<PriceHistoryEntity>>,
  onCreateProduct: (String, String, String, String, String, Double, Double, Double, Double) -> Unit,
  onAddStock: (String, Double, Double?, String) -> Unit,
  onAdjustPrice: (String, Double, Double?, String) -> Unit,
  onStockAdjustment: (String, Double, String, String) -> Unit,
  onToggleAvailability: (String, Boolean, String) -> Unit
) {
  val semantic = SenaBarTheme.colors
  val canAddStock = AuthorizationGuard.hasPermission(user, Permission.RECEIVE_AND_ADJUST_STOCK)
  val canAdjustPrices = AuthorizationGuard.hasPermission(user, Permission.ADJUST_PRICES)
  val canManageMenu = AuthorizationGuard.hasPermission(user, Permission.MANAGE_MENU_ITEMS)
  val canViewCosts = AuthorizationGuard.hasPermission(user, Permission.VIEW_COST_PRICES)
  val canToggle86 = AuthorizationGuard.hasPermission(user, Permission.TOGGLE_ITEM_AVAILABILITY)

  var stationFilter by remember(user.role) {
    mutableStateOf(if (user.isChefKitchen) ProductStation.KITCHEN else "ALL")
  }
  var search by remember { mutableStateOf("") }
  var stockFilter by remember { mutableStateOf("ALL") }

  var showCreateDialog by remember { mutableStateOf(false) }
  var addStockTarget by remember { mutableStateOf<ProductEntity?>(null) }
  var adjustPriceTarget by remember { mutableStateOf<ProductEntity?>(null) }
  var stockAdjustTarget by remember { mutableStateOf<ProductEntity?>(null) }
  var historyTarget by remember { mutableStateOf<ProductEntity?>(null) }

  val baseList = remember(products, stationFilter) {
    if (stationFilter == "ALL") products
    else products.filter { it.station.equals(stationFilter, ignoreCase = true) }
  }

  val filtered = remember(baseList, search, stockFilter) {
    baseList.filter { p ->
      val statusOk = when (stockFilter) {
        "LOW" -> p.stockQty <= p.lowStockThreshold
        "86D" -> !p.isAvailable
        else -> true
      }
      val queryOk = search.isBlank() ||
        p.name.contains(search, ignoreCase = true) ||
        p.sku.contains(search, ignoreCase = true) ||
        p.category.contains(search, ignoreCase = true)
      statusOk && queryOk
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = search,
          onValueChange = { search = it },
          placeholder = {
            Text(
              "Search beers, spirits, grill...",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.bodyMedium
            )
          },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f)
        )
        if (canManageMenu) {
          Button(
            onClick = { showCreateDialog = true },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(2.dp))
            Text("Item", maxLines = 1, softWrap = false)
          }
        }
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!user.isChefKitchen) {
          item {
            FilterChip(
              selected = stationFilter == "ALL",
              onClick = { stationFilter = "ALL" },
              label = { Text("All (${products.size})", maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = stationFilter == ProductStation.BAR,
              onClick = { stationFilter = ProductStation.BAR },
              label = { Text("Bar", maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = stationFilter == ProductStation.KITCHEN,
              onClick = { stationFilter = ProductStation.KITCHEN },
              label = { Text("Kitchen", maxLines = 1, softWrap = false) }
            )
          }
        }
        val lowCount = baseList.count { it.stockQty <= it.lowStockThreshold }
        val count86d = baseList.count { !it.isAvailable }
        item {
          FilterChip(
            selected = stockFilter == "LOW",
            onClick = { stockFilter = if (stockFilter == "LOW") "ALL" else "LOW" },
            label = { Text("Low ($lowCount)", maxLines = 1, softWrap = false) }
          )
        }
        item {
          FilterChip(
            selected = stockFilter == "86D",
            onClick = { stockFilter = if (stockFilter == "86D") "ALL" else "86D" },
            label = { Text("86'd ($count86d)", maxLines = 1, softWrap = false) }
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(filtered, key = { it.id }) { product ->
        val isLow = product.stockQty <= product.lowStockThreshold
        val isKitchen = product.station.equals(ProductStation.KITCHEN, ignoreCase = true)

        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(
            1.dp,
            if (!product.isAvailable) semantic.dangerFg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
          ),
          shape = RoundedCornerShape(12.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Badges wrap cleanly with FlowRow at any fontScale
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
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
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
              Surface(
                color = if (product.stockQty <= 0.0) semantic.dangerBg else if (isLow) semantic.warningBg else semantic.successBg,
                shape = RoundedCornerShape(6.dp)
              ) {
                Text(
                  text = "${KesFormatter.formatQty(product.stockQty)} ${product.unit}",
                  color = if (product.stockQty <= 0.0) semantic.dangerFg else if (isLow) semantic.warningFg else semantic.successFg,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
              }
              if (!product.isAvailable) {
                Surface(color = semantic.dangerBg, shape = RoundedCornerShape(4.dp)) {
                  Text(
                    "86'd",
                    color = semantic.dangerFg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }
            }

            Text(
              text = product.name,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )

            Text(
              text = "${product.category} • ${product.sku}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Sell: ${KesFormatter.formatCompact(product.sellingPriceKes)}",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false
                )
                if (canViewCosts) {
                  Text(
                    text = "Cost: ${KesFormatter.formatCompact(product.buyingPriceKes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                  )
                }
              }

              if (canToggle86) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text(
                    text = if (product.isAvailable) "On Menu" else "86'd",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (product.isAvailable) semantic.successFg else semantic.dangerFg,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                  )
                  Switch(
                    checked = product.isAvailable,
                    onCheckedChange = { avail ->
                      onToggleAvailability(product.id, avail, if (avail) "Back in stock" else "86'd from stock screen")
                    }
                  )
                }
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              if (canAddStock) {
                Button(
                  onClick = { addStockTarget = product },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  Text("+ Restock", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
              }
              if (canAdjustPrices) {
                OutlinedButton(
                  onClick = { adjustPriceTarget = product },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  Text("Price", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
              }
              if (canAddStock) {
                OutlinedButton(
                  onClick = { stockAdjustTarget = product },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                  Text("Stock Take", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
              }
              TextButton(onClick = { historyTarget = product }) {
                Text("History", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    CreateMenuItemDialog(
      onDismiss = { showCreateDialog = false },
      onSave = { sku, name, cat, station, unit, buy, sell, stock, threshold ->
        onCreateProduct(sku, name, cat, station, unit, buy, sell, stock, threshold)
        showCreateDialog = false
      }
    )
  }

  addStockTarget?.let { product ->
    var qtyStr by remember(product.id) { mutableStateOf("") }
    var costStr by remember(product.id) { mutableStateOf(product.buyingPriceKes.toString()) }
    var supplierNote by remember(product.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { addStockTarget = null },
      title = { Text("Restock: ${product.name}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Current Stock: ${KesFormatter.formatQty(product.stockQty)} ${product.unit}")
          OutlinedTextField(
            value = qtyStr,
            onValueChange = { qtyStr = it },
            label = { Text("Quantity Received (${product.unit}) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (canViewCosts) {
            OutlinedTextField(
              value = costStr,
              onValueChange = { costStr = it },
              label = { Text("Unit Wholesale Cost (KES)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
          OutlinedTextField(
            value = supplierNote,
            onValueChange = { supplierNote = it },
            label = { Text("Distributor / Delivery Note", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("e.g. EABL Crate Delivery / Butchery #12") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          val qty = qtyStr.toDoubleOrNull() ?: 0.0
          if (qty > 0.0) {
            onAddStock(product.id, qty, if (canViewCosts) costStr.toDoubleOrNull() else null, supplierNote)
            addStockTarget = null
          }
        }) { Text("Save Restock") }
      },
      dismissButton = { TextButton(onClick = { addStockTarget = null }) { Text("Cancel") } }
    )
  }

  adjustPriceTarget?.let { product ->
    var sellStr by remember(product.id) { mutableStateOf(product.sellingPriceKes.toString()) }
    var buyStr by remember(product.id) { mutableStateOf(product.buyingPriceKes.toString()) }
    var reason by remember(product.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { adjustPriceTarget = null },
      title = { Text("Adjust Menu Price: ${product.name}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Current Selling: ${KesFormatter.format(product.sellingPriceKes)}")
          OutlinedTextField(
            value = sellStr,
            onValueChange = { sellStr = it },
            label = { Text("New Selling Price (KES) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (canViewCosts) {
            OutlinedTextField(
              value = buyStr,
              onValueChange = { buyStr = it },
              label = { Text("New Wholesale Cost (KES)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Reason (Mandatory) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("e.g. Happy hour update / EABL price review") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val sell = sellStr.toDoubleOrNull() ?: 0.0
            if (sell > 0.0 && reason.trim().length >= 3) {
              onAdjustPrice(product.id, sell, if (canViewCosts) buyStr.toDoubleOrNull() else null, reason.trim())
              adjustPriceTarget = null
            }
          },
          enabled = (sellStr.toDoubleOrNull() ?: 0.0) > 0.0 && reason.trim().length >= 3
        ) { Text("Save Price") }
      },
      dismissButton = { TextButton(onClick = { adjustPriceTarget = null }) { Text("Cancel") } }
    )
  }

  stockAdjustTarget?.let { product ->
    var newQtyStr by remember(product.id) { mutableStateOf(KesFormatter.formatQty(product.stockQty)) }
    var type by remember(product.id) { mutableStateOf(StockMovementType.STOCK_TAKE) }
    var reason by remember(product.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { stockAdjustTarget = null },
      title = { Text("Stock Take / Breakage: ${product.name}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              FilterChip(
                selected = type == StockMovementType.STOCK_TAKE,
                onClick = { type = StockMovementType.STOCK_TAKE },
                label = { Text("Stock Take", maxLines = 1, softWrap = false) }
              )
            }
            item {
              FilterChip(
                selected = type == StockMovementType.DAMAGE_ADJUSTMENT,
                onClick = { type = StockMovementType.DAMAGE_ADJUSTMENT },
                label = { Text("Breakage", maxLines = 1, softWrap = false) }
              )
            }
          }
          OutlinedTextField(
            value = newQtyStr,
            onValueChange = { newQtyStr = it },
            label = { Text("Counted Stock (${product.unit}) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Reason (Mandatory) *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("e.g. 2 broken Tusker bottles / shift count") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val q = newQtyStr.toDoubleOrNull()
            if (q != null && q >= 0.0 && reason.trim().length >= 3) {
              onStockAdjustment(product.id, q, type, reason.trim())
              stockAdjustTarget = null
            }
          },
          enabled = (newQtyStr.toDoubleOrNull() ?: -1.0) >= 0.0 && reason.trim().length >= 3
        ) { Text("Record") }
      },
      dismissButton = { TextButton(onClick = { stockAdjustTarget = null }) { Text("Cancel") } }
    )
  }

  historyTarget?.let { product ->
    val movements by remember(product.id) { observeStockHistory(product.id) }.collectAsState(initial = emptyList())
    val prices by remember(product.id) { observePriceHistory(product.id) }.collectAsState(initial = emptyList())
    AlertDialog(
      onDismissRequest = { historyTarget = null },
      title = { Text("Ledger History: ${product.name}", maxLines = 2, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Recent Price Changes", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
          if (prices.isEmpty()) {
            Text("No price changes recorded.", style = MaterialTheme.typography.bodySmall)
          } else {
            prices.take(10).forEach { ph ->
              Text(
                "${KesFormatter.formatTimestamp(ph.createdAt)} • ${KesFormatter.format(ph.oldSellingKes)} → ${KesFormatter.format(ph.newSellingKes)} by ${ph.actorName} (${ph.reason})",
                style = MaterialTheme.typography.bodySmall
              )
            }
          }
          HorizontalDivider()
          Text("Recent Stock Movements", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
          if (movements.isEmpty()) {
            Text("No stock movements yet.", style = MaterialTheme.typography.bodySmall)
          } else {
            movements.take(15).forEach { m ->
              val sign = if (m.qtyDelta >= 0) "+" else ""
              Text(
                "${KesFormatter.formatTimestamp(m.createdAt)} • ${m.type}: $sign${KesFormatter.formatQty(m.qtyDelta)} (${KesFormatter.formatQty(m.stockBefore)} → ${KesFormatter.formatQty(m.stockAfter)}) by ${m.actorName} — ${m.note}",
                style = MaterialTheme.typography.bodySmall
              )
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { historyTarget = null }) { Text("Close") } }
    )
  }
}

@Composable
private fun CreateMenuItemDialog(
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String, Double, Double, Double, Double) -> Unit
) {
  var name by remember { mutableStateOf("") }
  var sku by remember { mutableStateOf("") }
  var category by remember { mutableStateOf(SenaBarCatalogSeed.CATEGORIES.first()) }
  var station by remember { mutableStateOf(SenaBarCatalogSeed.defaultStationForCategory(category)) }
  var unit by remember { mutableStateOf(SenaBarCatalogSeed.UNITS.first()) }
  var buyPrice by remember { mutableStateOf("") }
  var sellPrice by remember { mutableStateOf("") }
  var stock by remember { mutableStateOf("24") }
  var lowAlert by remember { mutableStateOf("6") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Bar / Restaurant Menu Item") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Menu Item Name *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. Tusker Lager 500ml / Mbuzi Choma 1Kg") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = sku,
          onValueChange = { sku = it },
          label = { Text("SKU / Code (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Text("Station (Routes Food to Kitchen KDS)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(ProductStation.ALL) { st ->
            FilterChip(
              selected = station == st,
              onClick = { station = st },
              label = { Text(ProductStation.displayLabel(st), maxLines = 1, softWrap = false) }
            )
          }
        }
        Text("Category", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(SenaBarCatalogSeed.CATEGORIES) { cat ->
            FilterChip(
              selected = category == cat,
              onClick = {
                category = cat
                station = SenaBarCatalogSeed.defaultStationForCategory(cat)
              },
              label = { Text(cat, maxLines = 1, softWrap = false) }
            )
          }
        }
        Text("Serving / Bottle Unit", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(SenaBarCatalogSeed.UNITS) { u ->
            FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u, maxLines = 1, softWrap = false) })
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = buyPrice,
            onValueChange = { buyPrice = it },
            label = { Text("Cost", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = sellPrice,
            onValueChange = { sellPrice = it },
            label = { Text("Sell *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = stock,
            onValueChange = { stock = it },
            label = { Text("Stock", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = lowAlert,
            onValueChange = { lowAlert = it },
            label = { Text("Low", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val sell = sellPrice.toDoubleOrNull() ?: 0.0
          if (name.isNotBlank() && sell > 0.0) {
            onSave(
              sku, name, category, station, unit,
              buyPrice.toDoubleOrNull() ?: 0.0,
              sell,
              stock.toDoubleOrNull() ?: 0.0,
              lowAlert.toDoubleOrNull() ?: 6.0
            )
          }
        },
        enabled = name.isNotBlank() && (sellPrice.toDoubleOrNull() ?: 0.0) > 0.0
      ) { Text("Save Item") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )
}
