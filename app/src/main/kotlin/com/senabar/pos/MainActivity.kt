package com.senabar.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
      val vm: SenaBarViewModel = viewModel()
      val isDarkTheme by vm.isDarkTheme.collectAsState()
      SenaBarPosTheme(darkTheme = isDarkTheme) {
        SenaBarPosRoot(vm = vm, isDarkTheme = isDarkTheme)
      }
    }
  }
}

private enum class BottomTab(val label: String, val icon: ImageVector) {
  POS("POS", Icons.Default.PointOfSale),
  KITCHEN("Kitchen", Icons.Default.Restaurant),
  MENU("Menu", Icons.Default.Inventory2),
  SALES("Sales", Icons.AutoMirrored.Filled.ReceiptLong),
  MORE("More", Icons.Default.MoreHoriz),
  SHIFT("Shift", Icons.Default.Assessment)
}

private enum class MoreSection(val label: String, val icon: ImageVector) {
  REPORTS("Reports", Icons.Default.Assessment),
  AUDIT("Audit", Icons.Default.History),
  USERS("Staff", Icons.Default.People),
  SYNC("Sync", Icons.Default.CloudSync)
}

@Composable
private fun ThemeToggleIconButton(
  isDarkTheme: Boolean,
  onToggle: () -> Unit
) {
  IconButton(onClick = onToggle) {
    Icon(
      imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
      contentDescription = if (isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode",
      tint = MaterialTheme.colorScheme.primary
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SenaBarPosRoot(
  vm: SenaBarViewModel,
  isDarkTheme: Boolean
) {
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
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
      contentAlignment = Alignment.Center
    ) {
      CircularProgressIndicator()
    }
    return
  }

  // First-run Venue Setup — includes top-right Light/Dark toggle
  val activeBranch = branch
  if (activeBranch == null) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
          ),
          title = {
            Text(
              "SENA-BAR v1.2 Setup",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          },
          actions = {
            ThemeToggleIconButton(isDarkTheme = isDarkTheme, onToggle = vm::toggleTheme)
          }
        )
      }
    ) { padding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
      ) {
        BranchSetupScreen(onCompleteSetup = vm::completeBranchSetup)
      }
    }
    return
  }

  // PIN Login Screen — includes top-right Light/Dark toggle
  val user = currentUser
  if (user == null) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
          ),
          title = {
            Text(
              activeBranch.branchName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          },
          actions = {
            ThemeToggleIconButton(isDarkTheme = isDarkTheme, onToggle = vm::toggleTheme)
          }
        )
      }
    ) { padding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
      ) {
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

  // Max 5 Bottom Tabs with short, non-overlapping labels
  val bottomTabs = remember(user.role) {
    when (user.role) {
      UserRole.MANAGER -> listOf(
        BottomTab.POS,
        BottomTab.KITCHEN,
        BottomTab.MENU,
        BottomTab.SALES,
        BottomTab.MORE
      )
      UserRole.SUPERVISOR -> listOf(
        BottomTab.POS,
        BottomTab.KITCHEN,
        BottomTab.MENU,
        BottomTab.SALES,
        BottomTab.MORE
      )
      UserRole.WAITER -> listOf(
        BottomTab.POS,
        BottomTab.KITCHEN,
        BottomTab.SALES,
        BottomTab.SHIFT
      )
      UserRole.CHEF_KITCHEN -> listOf(
        BottomTab.KITCHEN,
        BottomTab.MENU
      )
    }
  }

  val availableMoreSections = remember(canViewAudit, canManageUsers, canManageSync) {
    buildList {
      add(MoreSection.REPORTS)
      if (canViewAudit) add(MoreSection.AUDIT)
      if (canManageUsers) add(MoreSection.USERS)
      if (canManageSync) add(MoreSection.SYNC)
    }
  }

  val defaultTab = if (user.isChefKitchen) BottomTab.KITCHEN else BottomTab.POS
  var currentTab by remember(user.id, user.role) { mutableStateOf(defaultTab) }
  var currentMoreSection by remember(user.id, user.role) { mutableStateOf(MoreSection.REPORTS) }

  if (currentTab == BottomTab.POS && !canTakeOrders) {
    currentTab = defaultTab
  }
  if (currentMoreSection !in availableMoreSections) {
    currentMoreSection = availableMoreSections.firstOrNull() ?: MoreSection.REPORTS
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
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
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
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  user.fullName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = RoundedCornerShape(4.dp)
                ) {
                  Text(
                    user.role.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                  )
                }
              }
            }
          }
        },
        actions = {
          if (pendingSyncCount > 0 && canManageSync) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(10.dp),
              onClick = {
                currentMoreSection = MoreSection.SYNC
                currentTab = BottomTab.MORE
              }
            ) {
              Text(
                "Sync ($pendingSyncCount)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
              )
            }
          }

          // Top-Right Light/Dark Theme Toggle on EVERY screen
          ThemeToggleIconButton(isDarkTheme = isDarkTheme, onToggle = vm::toggleTheme)

          IconButton(onClick = { vm.lockSession() }) {
            Icon(Icons.Default.Lock, contentDescription = "Switch User / Lock")
          }
        }
      )
    },
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        bottomTabs.forEach { tab ->
          val label = when {
            tab == BottomTab.MENU && user.isChefKitchen -> "Menu 86"
            tab == BottomTab.KITCHEN && user.isChefKitchen -> "KDS"
            else -> tab.label
          }
          NavigationBarItem(
            selected = currentTab == tab,
            onClick = {
              vm.touchActivity()
              currentTab = tab
            },
            icon = {
              if (tab == BottomTab.KITCHEN && activeKitchenBadgeCount > 0) {
                BadgedBox(
                  badge = {
                    Badge { Text(activeKitchenBadgeCount.toString(), maxLines = 1, softWrap = false) }
                  }
                ) {
                  Icon(tab.icon, contentDescription = label)
                }
              } else {
                Icon(tab.icon, contentDescription = label)
              }
            },
            label = {
              Text(
                label,
                style = MaterialTheme.typography.labelSmall,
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
      when (currentTab) {
        BottomTab.POS -> PosScreen(
          user = user,
          branch = activeBranch,
          products = products,
          cart = cart,
          onAddToCart = vm::addToCart,
          onClearCart = vm::clearCart,
          onCheckout = vm::checkoutCart
        )

        BottomTab.KITCHEN -> KitchenDisplayScreen(
          user = user,
          tickets = kitchenOrders,
          products = products,
          onUpdateTicketStatus = vm::updateKitchenOrderStatus,
          onToggleItemAvailability = vm::toggleItemAvailability
        )

        BottomTab.MENU -> InventoryScreen(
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

        BottomTab.SALES -> SalesHistoryScreen(
          user = user,
          sales = allSales,
          onViewReceipt = vm::openReceipt,
          onVoidSale = vm::voidSale,
          onRecordTabPayment = vm::recordTabPayment
        )

        BottomTab.SHIFT -> ReportsScreen(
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

        BottomTab.MORE -> Column(modifier = Modifier.fillMaxSize()) {
          // Clean horizontal section bar inside More (Reports, Audit, Staff, Sync)
          Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
          ) {
            LazyRow(
              modifier = Modifier.fillMaxWidth(),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              items(availableMoreSections) { section ->
                FilterChip(
                  selected = currentMoreSection == section,
                  onClick = {
                    vm.touchActivity()
                    currentMoreSection = section
                  },
                  leadingIcon = { Icon(section.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                  label = { Text(section.label, maxLines = 1, softWrap = false) }
                )
              }
            }
          }

          Box(modifier = Modifier.weight(1f)) {
            when (currentMoreSection) {
              MoreSection.REPORTS -> ReportsScreen(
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

              MoreSection.AUDIT -> AuditTrailScreen(
                entries = auditTrail,
                ledgerCheck = ledgerCheck,
                onVerifyLedger = vm::verifyAuditIntegrity
              )

              MoreSection.USERS -> UsersScreen(
                users = allUsers,
                onCreateUser = vm::createUser,
                onUpdateUser = vm::updateUser
              )

              MoreSection.SYNC -> BranchSyncScreen(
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
