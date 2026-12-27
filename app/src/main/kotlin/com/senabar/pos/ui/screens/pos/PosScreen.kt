package com.senabar.pos.ui.screens.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.senabar.pos.core.security.AuthenticatedUser
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.PinHasher
import com.senabar.pos.core.util.KesFormatter
import com.senabar.pos.data.local.SenaBarCatalogSeed
import com.senabar.pos.data.local.entity.BranchConfigEntity
import com.senabar.pos.data.local.entity.PaymentMethod
import com.senabar.pos.data.local.entity.ProductEntity
import com.senabar.pos.data.local.entity.ProductStation
import com.senabar.pos.ui.CartItem
import com.senabar.pos.ui.theme.SenaBarTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosScreen(
  user: AuthenticatedUser,
  branch: BranchConfigEntity?,
  products: List<ProductEntity>,
  cart: List<CartItem>,
  onAddToCart: (ProductEntity, Double) -> Unit,
  onClearCart: () -> Unit,
  onCheckout: (
    paymentMethod: String,
    tableOrTab: String,
    orderNotes: String,
    paymentRef: String,
    splitPaymentDetails: String,
    customerName: String,
    customerPhone: String,
    discountKes: Double,
    amountPaidKes: Double?,
    discountOverridePin: String?,
    discountOverrideReason: String,
    onCompleted: () -> Unit,
    onError: (String) -> Unit
  ) -> Unit
) {
  val semantic = SenaBarTheme.colors
  var searchQuery by remember { mutableStateOf("") }
  var selectedStation by remember { mutableStateOf("ALL") }
  var selectedCategory by remember { mutableStateOf("All") }
  var selectedTable by remember { mutableStateOf(SenaBarCatalogSeed.DEFAULT_TABLES_AND_TABS.first()) }
  var customTableName by remember { mutableStateOf("") }
  var showCustomTableDialog by remember { mutableStateOf(false) }
  var showCheckoutDialog by remember { mutableStateOf(false) }

  val activeTableLabel = customTableName.ifBlank { selectedTable }

  val categories = remember(products, selectedStation) {
    val stationFiltered = if (selectedStation == "ALL") products
    else products.filter { it.station.equals(selectedStation, ignoreCase = true) }
    listOf("All") + stationFiltered.map { it.category }.distinct()
  }

  val filteredProducts = remember(products, searchQuery, selectedStation, selectedCategory) {
    products.filter { p ->
      val matchesStation = selectedStation == "ALL" || p.station.equals(selectedStation, ignoreCase = true)
      val matchesCat = selectedCategory == "All" || p.category == selectedCategory
      val matchesSearch = searchQuery.isBlank() ||
        p.name.contains(searchQuery, ignoreCase = true) ||
        p.sku.contains(searchQuery, ignoreCase = true) ||
        p.category.contains(searchQuery, ignoreCase = true)
      matchesStation && matchesCat && matchesSearch
    }
  }

  val cartSubtotal = remember(cart) { cart.sumOf { it.lineTotalKes } }
  val cartCount = remember(cart) { cart.sumOf { it.quantity } }
  val kitchenItemCount = remember(cart) {
    cart.count { it.product.station.equals(ProductStation.KITCHEN, ignoreCase = true) }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    // Top Filter Console: Horizontally scrollable Table/Tab, Search, Station & Category Chips
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Icon(
          Icons.Default.TableRestaurant,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp)
        )
        Text(
          "Tab:",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
          softWrap = false,
          maxLines = 1
        )
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f)
        ) {
          items(SenaBarCatalogSeed.DEFAULT_TABLES_AND_TABS) { tab ->
            val isSel = customTableName.isBlank() && selectedTable == tab
            FilterChip(
              selected = isSel,
              onClick = {
                selectedTable = tab
                customTableName = ""
              },
              label = { Text(tab, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = customTableName.isNotBlank(),
              onClick = { showCustomTableDialog = true },
              label = {
                Text(
                  if (customTableName.isNotBlank()) "Custom: $customTableName" else "+ Custom Tab",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                  softWrap = false
                )
              }
            )
          }
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = {
          Text(
            "Search Tusker, White Cap, Mbuzi Choma...",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium
          )
        },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      )

      // Station Filter Chips (scroll cleanly on narrow widths)
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = selectedStation == "ALL",
            onClick = { selectedStation = "ALL"; selectedCategory = "All" },
            label = { Text("All Menu", maxLines = 1, softWrap = false) }
          )
        }
        item {
          FilterChip(
            selected = selectedStation == ProductStation.BAR,
            onClick = { selectedStation = ProductStation.BAR; selectedCategory = "All" },
            leadingIcon = { Icon(Icons.Default.LocalBar, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Bar", maxLines = 1, softWrap = false) }
          )
        }
        item {
          FilterChip(
            selected = selectedStation == ProductStation.KITCHEN,
            onClick = { selectedStation = ProductStation.KITCHEN; selectedCategory = "All" },
            leadingIcon = { Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Kitchen", maxLines = 1, softWrap = false) }
          )
        }
      }

      // Category Chips
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(categories) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) }
          )
        }
      }
    }

    // 2-Column Adaptive Menu Grid (minSize = 156.dp -> 2 columns on 360dp-412dp phones, never 3)
    LazyVerticalGrid(
      columns = GridCells.Adaptive(minSize = 156.dp),
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(12.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (filteredProducts.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(32.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              "No bar or restaurant items match your filter.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      items(filteredProducts, key = { it.id }) { product ->
        val inCartQty = cart.find { it.product.id == product.id }?.quantity ?: 0.0
        val is86d = !product.isAvailable
        val isOut = is86d || product.stockQty <= 0.0
        val isLow = !isOut && product.stockQty <= product.lowStockThreshold
        val isKitchen = product.station.equals(ProductStation.KITCHEN, ignoreCase = true)

        Card(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 172.dp)
            .clickable(enabled = !isOut) { onAddToCart(product, 1.0) },
          colors = CardDefaults.cardColors(
            containerColor = if (isOut) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.surface
          ),
          border = BorderStroke(
            width = if (inCartQty > 0.0) 1.5.dp else 1.dp,
            color = if (inCartQty > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
          ),
          shape = RoundedCornerShape(12.dp)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Badges in FlowRow so they wrap gracefully at fontScale 1.3 instead of colliding
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Surface(
                color = if (isKitchen) semantic.kitchenBg else semantic.barBg,
                shape = RoundedCornerShape(6.dp)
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
              val (bg, fg, label) = when {
                is86d -> Triple(semantic.dangerBg, semantic.dangerFg, "86'd")
                product.stockQty <= 0.0 -> Triple(semantic.dangerBg, semantic.dangerFg, "Out")
                isLow -> Triple(semantic.warningBg, semantic.warningFg, "Low: ${KesFormatter.formatQty(product.stockQty)}")
                else -> Triple(semantic.successBg, semantic.successFg, "${KesFormatter.formatQty(product.stockQty)} left")
              }
              Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                Text(
                  text = label,
                  color = fg,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }

            // Item Title (maxLines = 2 + Ellipsis, full card width)
            Text(
              text = product.name,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              minLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )

            // Unit / serving info on its own line
            Text(
              text = product.unit,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )

            // Price cleanly on its own full-width line
            Text(
              text = KesFormatter.formatCompact(product.sellingPriceKes),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.fillMaxWidth()
            )

            // Bottom Full-Width Add Button or Quantity Stepper
            if (inCartQty > 0.0) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  modifier = Modifier
                    .size(34.dp)
                    .clickable { onAddToCart(product, -1.0) }
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Remove,
                      contentDescription = "Decrease",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                Text(
                  text = KesFormatter.formatQty(inCartQty),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  softWrap = false
                )
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                  modifier = Modifier
                    .size(34.dp)
                    .clickable { onAddToCart(product, 1.0) }
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Add,
                      contentDescription = "Increase",
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            } else {
              Button(
                onClick = { onAddToCart(product, 1.0) },
                enabled = !isOut,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 36.dp)
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                  text = if (isOut) "Unavailable" else "Add",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }
    }

    // Docked Order Ticket Bar
    if (cart.isNotEmpty()) {
      Surface(
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          IconButton(
            onClick = onClearCart,
            modifier = Modifier.size(36.dp)
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Ticket", tint = semantic.dangerFg)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "$activeTableLabel • ${KesFormatter.formatQty(cartCount)} items" +
                if (kitchenItemCount > 0) " • KOT" else "",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = KesFormatter.format(cartSubtotal),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis
            )
          }
          Button(
            onClick = { showCheckoutDialog = true },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.heightIn(min = 42.dp)
          ) {
            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              "Send & Pay",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }
    }
  }

  if (showCustomTableDialog) {
    var draftTab by remember { mutableStateOf(customTableName) }
    AlertDialog(
      onDismissRequest = { showCustomTableDialog = false },
      title = { Text("Custom Table / Guest Tab") },
      text = {
        OutlinedTextField(
          value = draftTab,
          onValueChange = { draftTab = it },
          label = { Text("Tab or Table Name") },
          placeholder = { Text("e.g. Terrace 3 / Benson Tab") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(onClick = {
          customTableName = draftTab.trim()
          showCustomTableDialog = false
        }) { Text("Set Tab") }
      },
      dismissButton = {
        TextButton(onClick = { showCustomTableDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showCheckoutDialog && cart.isNotEmpty()) {
    var submitError by remember { mutableStateOf<String?>(null) }
    OrderCheckoutDialog(
      user = user,
      branch = branch,
      tableOrTab = activeTableLabel,
      cart = cart,
      subtotalKes = cartSubtotal,
      serverError = submitError,
      onDismiss = { showCheckoutDialog = false },
      onConfirm = { method, notes, ref, splitDetails, guestName, guestPhone, discount, paid, overridePin, overrideReason ->
        submitError = null
        onCheckout(
          method, activeTableLabel, notes, ref, splitDetails,
          guestName, guestPhone, discount, paid,
          overridePin, overrideReason,
          { showCheckoutDialog = false },
          { err -> submitError = err }
        )
      }
    )
  }
}

@Composable
private fun OrderCheckoutDialog(
  user: AuthenticatedUser,
  branch: BranchConfigEntity?,
  tableOrTab: String,
  cart: List<CartItem>,
  subtotalKes: Double,
  serverError: String?,
  onDismiss: () -> Unit,
  onConfirm: (
    paymentMethod: String,
    orderNotes: String,
    paymentRef: String,
    splitPaymentDetails: String,
    customerName: String,
    customerPhone: String,
    discountKes: Double,
    amountPaidKes: Double?,
    discountOverridePin: String?,
    discountOverrideReason: String
  ) -> Unit
) {
  val semantic = SenaBarTheme.colors
  val canDirectDiscount = AuthorizationGuard.hasPermission(user, Permission.APPLY_DISCOUNT)
  val needsDiscountOverride = AuthorizationGuard.requiresOverrideFor(user, Permission.APPLY_DISCOUNT)
  val hasKitchenItems = cart.any { it.product.station.equals(ProductStation.KITCHEN, ignoreCase = true) }

  var selectedMethod by remember { mutableStateOf(PaymentMethod.MPESA) }
  var orderNotes by remember { mutableStateOf("") }
  var paymentRef by remember { mutableStateOf("") }
  var splitDetails by remember { mutableStateOf("") }
  var customerName by remember { mutableStateOf("") }
  var customerPhone by remember { mutableStateOf("") }
  var discountInput by remember { mutableStateOf("") }
  var overridePin by remember { mutableStateOf("") }
  var amountPaidInput by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  val discountVal = (discountInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
  val totalDue = (subtotalKes - discountVal).coerceAtLeast(0.0)
  val paidVal = amountPaidInput.toDoubleOrNull()
  val changeKes = if (selectedMethod == PaymentMethod.CASH && paidVal != null && paidVal > totalDue) {
    paidVal - totalDue
  } else 0.0

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          "Order Ticket — $tableOrTab",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          "Total Due: ${KesFormatter.format(totalDue)}",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          softWrap = false
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (hasKitchenItems) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              "Food items in this order will automatically route to the Kitchen Display (KDS).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(8.dp)
            )
          }
        }

        cart.forEach { item ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
          ) {
            Text(
              "${KesFormatter.formatQty(item.quantity)}x ${item.product.name}",
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.weight(1f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text(
              KesFormatter.formatCompact(item.lineTotalKes),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              softWrap = false
            )
          }
        }
        HorizontalDivider()

        OutlinedTextField(
          value = orderNotes,
          onValueChange = { orderNotes = it },
          label = { Text("Order / Kitchen Notes", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          placeholder = { Text("e.g. Well done, extra kachumbari, ice cold") },
          modifier = Modifier.fillMaxWidth()
        )

        Text("Payment Method", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(PaymentMethod.ALL) { method ->
            FilterChip(
              selected = selectedMethod == method,
              onClick = { selectedMethod = method; errorText = null },
              label = { Text(PaymentMethod.displayLabel(method), maxLines = 1, softWrap = false) }
            )
          }
        }

        if (selectedMethod == PaymentMethod.MPESA) {
          val till = branch?.tillOrPaybill
          if (!till.isNullOrBlank()) {
            Text(
              "Venue M-Pesa Till/Paybill: $till",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary
            )
          }
          OutlinedTextField(
            value = paymentRef,
            onValueChange = { paymentRef = it.uppercase() },
            label = { Text("M-Pesa Code", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("e.g. SJL8K2...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        } else if (selectedMethod == PaymentMethod.CARD) {
          OutlinedTextField(
            value = paymentRef,
            onValueChange = { paymentRef = it },
            label = { Text("PDQ / Card Auth Ref", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        } else if (selectedMethod == PaymentMethod.SPLIT) {
          OutlinedTextField(
            value = splitDetails,
            onValueChange = { splitDetails = it },
            label = { Text("Split Breakdown *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text("e.g. Cash 1000 + M-Pesa 1500") },
            modifier = Modifier.fillMaxWidth()
          )
        }

        if (selectedMethod == PaymentMethod.CASH) {
          OutlinedTextField(
            value = amountPaidInput,
            onValueChange = { amountPaidInput = it },
            label = { Text("Cash Received (KES)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text(KesFormatter.formatCompact(totalDue)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (changeKes > 0.0) {
            Text(
              "Change to give guest: ${KesFormatter.format(changeKes)}",
              style = MaterialTheme.typography.titleSmall,
              color = semantic.successFg,
              fontWeight = FontWeight.Bold
            )
          }
        }

        OutlinedTextField(
          value = customerName,
          onValueChange = { customerName = it },
          label = { Text("Guest Name (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = customerPhone,
          onValueChange = { customerPhone = it },
          label = { Text("Guest Phone (Optional)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        if (canDirectDiscount || needsDiscountOverride) {
          OutlinedTextField(
            value = discountInput,
            onValueChange = { discountInput = it; errorText = null },
            label = {
              Text(
                if (needsDiscountOverride) "Discount (KES — needs PIN)" else "Discount (KES)",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (discountVal > 0.0 && needsDiscountOverride) {
            OutlinedTextField(
              value = overridePin,
              onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) overridePin = it },
              label = { Text("Supervisor / Manager PIN *", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }

        val displayErr = errorText ?: serverError
        if (!displayErr.isNullOrBlank()) {
          Text(displayErr, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
      }
    },
    confirmButton = {
      Button(onClick = {
        val err = when {
          discountVal > subtotalKes -> "Discount cannot exceed subtotal."
          discountVal > 0.0 && needsDiscountOverride && !PinHasher.isValidPinFormat(overridePin) ->
            "Enter a valid 4-6 digit Supervisor or Manager PIN to approve this discount."
          selectedMethod == PaymentMethod.SPLIT && splitDetails.isBlank() ->
            "Enter split payment details (e.g. Cash + M-Pesa amounts)."
          selectedMethod == PaymentMethod.CASH && paidVal != null && paidVal + 0.01 < totalDue ->
            "Cash received is less than ${KesFormatter.format(totalDue)}."
          else -> null
        }
        if (err != null) {
          errorText = err
        } else {
          onConfirm(
            selectedMethod,
            orderNotes.trim(),
            paymentRef.trim(),
            splitDetails.trim(),
            customerName.trim(),
            customerPhone.trim(),
            discountVal,
            paidVal,
            overridePin.takeIf { it.isNotBlank() },
            "Waiter discount for $tableOrTab"
          )
        }
      }) {
        Text(
          if (hasKitchenItems) "Send KOT & Print" else "Confirm & Print",
          maxLines = 1,
          softWrap = false
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
