package com.senabar.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.senabar.pos.core.security.AuthorizationGuard
import com.senabar.pos.core.security.Permission
import com.senabar.pos.core.security.UserRole
import com.senabar.pos.data.local.entity.KitchenStatus
import com.senabar.pos.ui.SenaBarViewModel
import com.senabar.pos.ui.components.ReceiptPreviewDialog
import com.senabar.pos.ui.screens.audit.AuditTrailScreen
import com.senabar.pos.ui.screens.auth.PinLoginScreen
import com.senabar.pos.ui.screens.inventory.InventoryScreen
import com.senabar.pos.ui.screens.kitchen.KitchenDisplayScreen
import com.senabar.pos.ui.screens.pos.PosScreen
import com.senabar.pos.ui.screens.reports.ReportsScreen
import com.senabar.pos.ui.screens.sales.SalesHistoryScreen
import com.senabar.pos.ui.screens.settings.BranchSyncScreen
import com.senabar.pos.ui.screens.setup.BranchSetupScreen
import com.senabar.pos.ui.screens.users.UsersScreen
import com.senabar.pos.ui.theme.SenaBarPosTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      SenaBarPosTheme {
        SenaBarPosRoot()
      }
    }
  }
}

private enum class AppDestination(val label: String, val icon: ImageVector) {
  POS("POS", Icons.Default.PointOfSale),
  KITCHEN("Kitchen", Icons.Default.Restaurant),
  STOCK("Menu", Icons.Default.Inventory2),
  SALES("Sales", Icons.AutoMirrored.Filled.ReceiptLong),
  REPORTS("Reports", Icons.Default.Assessment),
  AUDIT("Audit", Icons.Default.Security),
  USERS("Staff", Icons.Default.People),
  SYNC("Sync", Icons.Default.CloudSync)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SenaBarPosRoot(vm: SenaBarViewModel = viewModel()) {
  val branchLoaded by vm.branchLoaded.collectAsState()
  val branch by vm.branch.collectAsState()
  val currentUser by vm.currentUser.collectAsState()
  val lockoutState by vm.lockoutState.collectAsState()
  val activeUsers by vm.activeUsers.collectAsState()
  val allUsers by vm.allUsers.collectAsState()
  val products by vm.activeProducts.collectAsState()
  val cart by vm.cart.collectAsState()
  val allSales by vm.allSales.collectAsState()
  val kitchenOrders by vm.kitchenOrders.collectAsState()
  val expenses by vm.expenses.collectAsState()
  val auditTrail by vm.auditTrail.collectAsState()
  val dailyReport by vm.dailyReport.collectAsState()
  val shiftReport by vm.shiftReport.collectAsState()
  val managerReport by vm.managerReport.collectAsState()
  val ledgerCheck by vm.ledgerCheck.collectAsState()
  val activeReceipt by vm.activeReceipt.collectAsState()
  val pendingSyncCount by vm.pendingSyncCount.collectAsState()
  val isSyncing by vm.isSyncing.collectAsState()
  val statusMessage by vm.statusMessage.collectAsState()
  val googleConsentIntent by vm.googleConsentIntent.collectAsState()

  val snackbarHostState = remember { SnackbarHostState() }

  val googleAuthLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartIntentSenderForResult()
  ) { result ->
    vm.handleGoogleConsentResult(result.data)
  }

  LaunchedEffect(googleConsentIntent) {
    val pending = googleConsentIntent ?: return@LaunchedEffect
    vm.consumeConsentIntent()
    googleAuthLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
  }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    vm.clearMessage()
  }

  if (!branchLoaded) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
    return
  }

  val activeBranch = branch
  if (activeBranch == null) {
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
      Box(modifier = Modifier.padding(padding)) {
        BranchSetupScreen(onCompleteSetup = vm::completeBranchSetup)
      }
    }
    return
  }

  val user = currentUser
  if (user == null) {
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
      Box(modifier = Modifier.padding(padding)) {
        PinLoginScreen(
          branch = activeBranch,
          users = activeUsers,
          lockoutState = lockoutState,
          onLogin = vm::loginWithPin
        )
      }
    }
    return
  }

  val canViewAudit = AuthorizationGuard.hasPermission(user, Permission.VIEW_AUDIT_TRAIL)
  val canManageUsers = AuthorizationGuard.hasPermission(user, Permission.MANAGE_USERS)
  val canManageSync = AuthorizationGuard.hasPermission(user, Permission.MANAGE_BRANCH_AND_SYNC)
  val canTakeOrders = AuthorizationGuard.hasPermission(user, Permission.TAKE_ORDERS)

  // 4-Role Navigation: Manager, Supervisor & Waiter can all initiate orders in POS; Chef starts on KDS
  val bottomTabs = remember(user.role) {
    when (user.role) {
      UserRole.MANAGER -> listOf(
        AppDestination.POS,
        AppDestination.KITCHEN,
        AppDestination.STOCK,
        AppDestination.SALES,
        AppDestination.REPORTS
      )
      UserRole.SUPERVISOR -> listOf(
        AppDestination.POS,
        AppDestination.KITCHEN,
        AppDestination.STOCK,
        AppDestination.SALES,
        AppDestination.REPORTS
      )
      UserRole.WAITER -> listOf(
        AppDestination.POS,
        AppDestination.KITCHEN,
        AppDestination.SALES,
        AppDestination.REPORTS
      )
      UserRole.CHEF_KITCHEN -> listOf(
        AppDestination.KITCHEN,
        AppDestination.STOCK
      )
    }
  }

  val defaultDest = if (user.isChefKitchen) AppDestination.KITCHEN else AppDestination.POS
  var currentDest by remember(user.id, user.role) { mutableStateOf(defaultDest) }
  var showMoreMenu by remember { mutableStateOf(false) }

  if ((currentDest == AppDestination.POS && !canTakeOrders) ||
    (currentDest == AppDestination.AUDIT && !canViewAudit) ||
    (currentDest == AppDestination.USERS && !canManageUsers) ||
    (currentDest == AppDestination.SYNC && !canManageSync)
  ) {
    currentDest = defaultDest
  }

  val activeKitchenBadgeCount = remember(kitchenOrders, user.role) {
    if (user.isChefKitchen) {
      kitchenOrders.count {
        it.sale.kitchenStatus == KitchenStatus.PENDING || it.sale.kitchenStatus == KitchenStatus.PREPARING
      }
    } else {
      kitchenOrders.count { it.sale.kitchenStatus == KitchenStatus.READY }
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
          titleContentColor = MaterialTheme.colorScheme.onSurface
        ),
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
              painter = painterResource(id = R.drawable.brand_logo),
              contentDescription = "SENA-BAR Logo",
              modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                activeBranch.branchName,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                "${user.fullName} • ${user.role.badgeLabel}",
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        },
        actions = {
          if (pendingSyncCount > 0 && canManageSync) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(12.dp),
              onClick = { currentDest = AppDestination.SYNC }
            ) {
              Text(
                "Sync ($pendingSyncCount)",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
              )
            }
          }

          if (canManageUsers || canManageSync || canViewAudit) {
            Box {
              IconButton(onClick = { showMoreMenu = true }) {
                Icon(Icons.Default.Security, contentDescription = "Management Menu")
              }
              DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                if (canViewAudit) {
                  DropdownMenuItem(
                    text = { Text("Immutable Audit Trail") },
                    leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                    onClick = {
                      showMoreMenu = false
                      currentDest = AppDestination.AUDIT
                    }
                  )
                }
                if (canManageUsers) {
                  DropdownMenuItem(
                    text = { Text("Staff & 4-Role Access") },
                    leadingIcon = { Icon(Icons.Default.People, contentDescription = null) },
                    onClick = {
                      showMoreMenu = false
                      currentDest = AppDestination.USERS
                    }
                  )
                }
                if (canManageSync) {
                  DropdownMenuItem(
                    text = { Text("Venue & Google Sheets Sync") },
                    leadingIcon = { Icon(Icons.Default.CloudSync, contentDescription = null) },
                    onClick = {
                      showMoreMenu = false
                      currentDest = AppDestination.SYNC
                    }
                  )
                }
              }
            }
          }

          IconButton(onClick = { vm.lockSession() }) {
            Icon(Icons.Default.Lock, contentDescription = "Switch User / Lock")
          }
        }
      )
    },
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        bottomTabs.forEach { dest ->
          val label = when {
            dest == AppDestination.REPORTS && user.isWaiter -> "Shift"
            dest == AppDestination.STOCK && user.isChefKitchen -> "Menu 86"
            dest == AppDestination.KITCHEN && user.isChefKitchen -> "KDS"
            else -> dest.label
          }
          NavigationBarItem(
            selected = currentDest == dest,
            onClick = {
              vm.touchActivity()
              currentDest = dest
            },
            icon = {
              if (dest == AppDestination.KITCHEN && activeKitchenBadgeCount > 0) {
                BadgedBox(
                  badge = {
                    Badge { Text(activeKitchenBadgeCount.toString(), maxLines = 1, softWrap = false) }
                  }
                ) {
                  Icon(dest.icon, contentDescription = label)
                }
              } else {
                Icon(dest.icon, contentDescription = label)
              }
            },
            label = {
              Text(
                label,
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
              )
            }
          )
        }
      }
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      when (currentDest) {
        AppDestination.POS -> PosScreen(
          user = user,
          branch = activeBranch,
          products = products,
          cart = cart,
          onAddToCart = vm::addToCart,
          onClearCart = vm::clearCart,
          onCheckout = vm::checkoutCart
        )

        AppDestination.KITCHEN -> KitchenDisplayScreen(
          user = user,
          tickets = kitchenOrders,
          products = products,
          onUpdateTicketStatus = vm::updateKitchenOrderStatus,
          onToggleItemAvailability = vm::toggleItemAvailability
        )

        AppDestination.STOCK -> InventoryScreen(
          user = user,
          products = products,
          observeStockHistory = vm::observeStockHistory,
          observePriceHistory = vm::observePriceHistory,
          onCreateProduct = vm::createProduct,
          onAddStock = vm::addStock,
          onAdjustPrice = vm::adjustPrice,
          onStockAdjustment = vm::recordStockAdjustment,
          onToggleAvailability = vm::toggleItemAvailability
        )

        AppDestination.SALES -> SalesHistoryScreen(
          user = user,
          sales = allSales,
          onViewReceipt = vm::openReceipt,
          onVoidSale = vm::voidSale,
          onRecordTabPayment = vm::recordTabPayment
        )

        AppDestination.REPORTS -> ReportsScreen(
          user = user,
          dailyReport = dailyReport,
          shiftReport = shiftReport,
          managerReport = managerReport,
          expenses = expenses,
          onRefresh = vm::refreshReports,
          onViewReceipt = vm::openReceipt,
          onRecordExpense = vm::recordExpense,
          onVoidExpense = vm::voidExpense
        )

        AppDestination.AUDIT -> AuditTrailScreen(
          entries = auditTrail,
          ledgerCheck = ledgerCheck,
          onVerifyLedger = vm::verifyAuditIntegrity
        )

        AppDestination.USERS -> UsersScreen(
          users = allUsers,
          onCreateUser = vm::createUser,
          onUpdateUser = vm::updateUser
        )

        AppDestination.SYNC -> BranchSyncScreen(
          branch = activeBranch,
          pendingSyncCount = pendingSyncCount,
          isSyncing = isSyncing,
          onCreateGoogleSheet = vm::startCreateGoogleBranchSheet,
          onLinkExistingSheet = vm::startLinkExistingSheet,
          onSyncNow = vm::startSyncNow,
          onExportCsv = vm::exportCsvBackup,
          onShareableUri = vm::shareableUriFor,
          onSaveBranchInfo = vm::updateBranchInfo
        )
      }
    }
  }

  activeReceipt?.let { receipt ->
    ReceiptPreviewDialog(
      receipt = receipt,
      onDismiss = vm::clearReceipt
    )
  }
}
