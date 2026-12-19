package com.senabar.pos.ui.screens.pos

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.unit.sp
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
import com.senabar.pos.ui.theme.BarStationTeal
import com.senabar.pos.ui.theme.BarStationTealLight
import com.senabar.pos.ui.theme.KitchenStationForest
import com.senabar.pos.ui.theme.KitchenStationForestLight
import com.senabar.pos.ui.theme.SenaGreenDeep
import com.senabar.pos.ui.theme.SenaMintContainer
import com.senabar.pos.ui.theme.StatusDanger
import com.senabar.pos.ui.theme.StatusDangerLight
import com.senabar.pos.ui.theme.StatusSuccess
import com.senabar.pos.ui.theme.StatusSuccessLight
import com.senabar.pos.ui.theme.StatusWarning
import com.senabar.pos.ui.theme.StatusWarningLight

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

  Column(modifier = Modifier.fillMaxSize()) {
    // Top Filter Console: Table/Tab Selector, Search, Station & Category Chips
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      // Table / Tab Selector Row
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
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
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
              label = { Text(tab, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
            )
          }
          item {
            FilterChip(
              selected = customTableName.isNotBlank(),
              onClick = { showCustomTableDialog = true },
              label = {
                Text(
                  if (customTableName.isNotBlank()) "Custom: $customTableName" else "+ Custom Tab",
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                  softWrap = false
                )
              }
            )
          }
        }
      }

      // Search Input
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = {
          Text(
            "Search Tusker, White Cap, Mbuzi Choma, Tilapia...",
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

      // Station Filter (All / Bar / Kitchen) — horizontally scrollable for narrow phones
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
            label = { Text(cat, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
          )
        }
      }
    }

    // Menu Item List — Clean Vertical Hierarchy Designed for 360dp–412dp Mobile Screens
    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (filteredProducts.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(32.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              "No bar or restaurant items match your filter.",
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
            .wrapContentHeight()
            .clickable(enabled = !isOut) { onAddToCart(product, 1.0) },
          colors = CardDefaults.cardColors(
            containerColor = if (isOut) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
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
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Row 1: Station Pill + Category (ellipsized) + Stock Status Pill
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Surface(
                color = if (isKitchen) KitchenStationForestLight else BarStationTealLight,
                shape = RoundedCornerShape(6.dp)
              ) {
                Text(
                  text = if (isKitchen) "KITCHEN" else "BAR",
                  color = if (isKitchen) KitchenStationForest else BarStationTeal,
                  fontSize = 10.sp,
                  lineHeight = 12.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
              Text(
                text = product.category,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              val (bg, fg, label) = when {
                is86d -> Triple(StatusDangerLight, StatusDanger, "86'd")
                product.stockQty <= 0.0 -> Triple(StatusDangerLight, StatusDanger, "Out")
                isLow -> Triple(StatusWarningLight, StatusWarning, "Low: ${KesFormatter.formatQty(product.stockQty)}")
                else -> Triple(StatusSuccessLight, StatusSuccess, "${KesFormatter.formatQty(product.stockQty)} left")
              }
              Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                Text(
                  text = label,
                  color = fg,
                  fontSize = 11.sp,
                  lineHeight = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
            }

            // Row 2: Full-width Item Title (never collides with stepper or badges)
            Text(
              text = product.name,
              fontSize = 14.sp,
              lineHeight = 19.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )

            // Row 3: Unit & Serving Metadata on its own clean line
            Text(
              text = "${product.unit} • ${product.sku}",
              fontSize = 11.sp,
              lineHeight = 14.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )

            // Row 4: Price (left, single-line bold) + Compact Add/Stepper (right)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = KesFormatter.formatCompact(product.sellingPriceKes),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )

              Spacer(Modifier.width(8.dp))

              if (inCartQty > 0.0) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                      .size(34.dp)
                      .clickable { onAddToCart(product, -1.0) }
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(Icons.Default.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
                    }
                  }
                  Text(
                    text = KesFormatter.formatQty(inCartQty),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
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
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                  }
                }
              } else {
                Button(
                  onClick = { onAddToCart(product, 1.0) },
                  enabled = !isOut,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.heightIn(min = 34.dp)
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Add", fontSize = 13.sp, maxLines = 1, softWrap = false)
                }
              }
            }
          }
        }
      }
    }

    // Docked Order Ticket Bar — Compact & Non-overlapping on 360dp phones
    if (cart.isNotEmpty()) {
      Surface(
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          IconButton(
            onClick = onClearCart,
            modifier = Modifier.size(36.dp)
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Ticket", tint = StatusDanger)
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "$activeTableLabel • ${KesFormatter.formatQty(cartCount)} items" +
                if (kitchenItemCount > 0) " • KOT" else "",
              fontSize = 11.sp,
              lineHeight = 14.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = KesFormatter.format(cartSubtotal),
              fontSize = 16.sp,
              lineHeight = 20.sp,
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
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
          ) {
            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Send & Pay", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
      Column {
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
            color = SenaMintContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              "Food items in this order will automatically route to the Kitchen Display (KDS).",
              style = MaterialTheme.typography.labelSmall,
              color = SenaGreenDeep,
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
          label = { Text("Order / Kitchen Notes") },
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
            label = { Text("M-Pesa Code (e.g. SJL8K2...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        } else if (selectedMethod == PaymentMethod.CARD) {
          OutlinedTextField(
            value = paymentRef,
            onValueChange = { paymentRef = it },
            label = { Text("PDQ / Card Auth Ref") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        } else if (selectedMethod == PaymentMethod.SPLIT) {
          OutlinedTextField(
            value = splitDetails,
            onValueChange = { splitDetails = it },
            label = { Text("Split Breakdown *") },
            placeholder = { Text("e.g. Cash 1000 + M-Pesa 1500 (SJL8...)") },
            modifier = Modifier.fillMaxWidth()
          )
        }

        if (selectedMethod == PaymentMethod.CASH) {
          OutlinedTextField(
            value = amountPaidInput,
            onValueChange = { amountPaidInput = it },
            label = { Text("Cash Received (KES) — optional") },
            placeholder = { Text(KesFormatter.formatCompact(totalDue)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (changeKes > 0.0) {
            Text(
              "Change to give guest: ${KesFormatter.format(changeKes)}",
              style = MaterialTheme.typography.titleMedium,
              color = StatusSuccess,
              fontWeight = FontWeight.Bold
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = customerName,
            onValueChange = { customerName = it },
            label = { Text("Guest Name", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = customerPhone,
            onValueChange = { customerPhone = it },
            label = { Text("Phone", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }

        if (canDirectDiscount || needsDiscountOverride) {
          OutlinedTextField(
            value = discountInput,
            onValueChange = { discountInput = it; errorText = null },
            label = {
              Text(if (needsDiscountOverride) "Discount (KES — needs Supervisor PIN)" else "Discount (KES)")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (discountVal > 0.0 && needsDiscountOverride) {
            OutlinedTextField(
              value = overridePin,
              onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) overridePin = it },
              label = { Text("Supervisor / Manager Override PIN *") },
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }

        val displayErr = errorText ?: serverError
        if (!displayErr.isNullOrBlank()) {
          Text(displayErr, color = StatusDanger, style = MaterialTheme.typography.bodyMedium)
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
        Text(if (hasKitchenItems) "Send KOT & Print" else "Confirm & Print", maxLines = 1, softWrap = false)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
