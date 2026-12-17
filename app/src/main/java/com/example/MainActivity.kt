package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.preferences.ThemeMode
import com.example.export.CsvReportExporter
import com.example.printing.EscPosReceiptBuilder
import com.example.ui.PosViewModel
import com.example.ui.components.ReceiptPreviewSheet
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PosBillingScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ZestPosTheme

private const val ROUTE_POS = "pos_billing"
private const val ROUTE_INVENTORY = "inventory"
private const val ROUTE_REPORTS = "reports"
private const val ROUTE_SETTINGS = "settings"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navTabs = listOf(
    NavTab(ROUTE_POS, R.string.nav_pos, Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, "nav_pos"),
    NavTab(ROUTE_INVENTORY, R.string.nav_inventory, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_inventory"),
    NavTab(ROUTE_REPORTS, R.string.nav_reports, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_reports"),
    NavTab(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PosViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            ZestPosTheme(themeMode = settings.themeMode) {
                ZestPosApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun ZestPosApp(viewModel: PosViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val activeProducts by viewModel.activeProducts.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val recentAdjustments by viewModel.recentAdjustments.collectAsStateWithLifecycle()
    val cartLines by viewModel.cartLines.collectAsStateWithLifecycle()
    val cartQuantities by viewModel.cartQuantities.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val todaySales by viewModel.todaySales.collectAsStateWithLifecycle()
    val reportRange by viewModel.reportRange.collectAsStateWithLifecycle()
    val reportSales by viewModel.reportSales.collectAsStateWithLifecycle()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsStateWithLifecycle()
    val activeReceiptSale by viewModel.activeReceiptSale.collectAsStateWithLifecycle()
    val isPrinting by viewModel.isPrinting.collectAsStateWithLifecycle()
    val bondedPrinters by viewModel.bondedPrinters.collectAsStateWithLifecycle()
    val discoveredPrinters by viewModel.discoveredPrinters.collectAsStateWithLifecycle()
    val isScanningPrinters by viewModel.isScanningPrinters.collectAsStateWithLifecycle()

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            viewModel.refreshBondedPrinters()
            viewModel.emitMessage("Bluetooth permission granted. Refreshing printers.")
        } else {
            viewModel.emitMessage("Bluetooth permission is needed to connect thermal printers.")
        }
    }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = viewModel.buildReportCsv()
            val saved = CsvReportExporter.writeCsvToUri(context, uri, csv)
            viewModel.emitMessage(
                if (saved) "Sales CSV saved."
                else "Could not save CSV file."
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.requestBluetoothPermissionEvent.collect {
            val perms = viewModel.printerManager.requiredPermissions()
            if (perms.isNotEmpty()) {
                btPermissionLauncher.launch(perms)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_POS,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_POS) {
                            PosBillingScreen(
                                settings = settings,
                                categories = categories,
                                products = activeProducts,
                                cartLines = cartLines,
                                cartQuantities = cartQuantities,
                                selectedCategoryId = selectedCategoryId,
                                searchQuery = searchQuery,
                                todaySales = todaySales,
                                onSelectCategory = viewModel::selectCategory,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onAddToCart = viewModel::addToCart,
                                onDecrementFromCart = viewModel::decrementFromCart,
                                onRemoveFromCart = viewModel::removeFromCart,
                                onClearCart = viewModel::clearCart,
                                onCheckout = { method, discount, tendered ->
                                    viewModel.completeCheckout(method, discount, tendered)
                                },
                                onToggleDarkMode = {
                                    val next = if (settings.themeMode == ThemeMode.DARK) {
                                        ThemeMode.LIGHT
                                    } else {
                                        ThemeMode.DARK
                                    }
                                    viewModel.setThemeMode(next)
                                },
                                onNavigateToPrinterSettings = { navigateToTab(ROUTE_SETTINGS) }
                            )
                        }

                        composable(ROUTE_INVENTORY) {
                            InventoryScreen(
                                settings = settings,
                                isAdminUnlocked = isAdminUnlocked,
                                categories = categories,
                                products = allProducts,
                                recentAdjustments = recentAdjustments,
                                onUnlockAdmin = viewModel::unlockAdmin,
                                onLockAdmin = viewModel::lockAdmin,
                                onSaveCategory = viewModel::saveCategory,
                                onDeleteCategory = viewModel::deleteCategory,
                                onSaveProduct = viewModel::saveProduct,
                                onDeleteProduct = viewModel::deleteProduct,
                                onAdjustStock = viewModel::adjustStock
                            )
                        }

                        composable(ROUTE_REPORTS) {
                            ReportsScreen(
                                settings = settings,
                                isAdminUnlocked = isAdminUnlocked,
                                range = reportRange,
                                sales = reportSales,
                                onUnlockAdmin = viewModel::unlockAdmin,
                                onLockAdmin = viewModel::lockAdmin,
                                onSelectPeriod = viewModel::setReportPeriod,
                                onShiftPeriod = viewModel::shiftReportPeriod,
                                onGoToToday = viewModel::resetReportToToday,
                                onExportCsvSave = {
                                    csvCreateLauncher.launch("ZestPOS_Sales_${reportRange.fileSuffix()}.csv")
                                },
                                onShareCsv = {
                                    val csv = viewModel.buildReportCsv()
                                    val intent = CsvReportExporter.createShareIntent(
                                        context,
                                        reportRange.fileSuffix(),
                                        csv
                                    )
                                    if (intent != null) {
                                        context.startActivity(intent)
                                    } else {
                                        viewModel.emitMessage("Unable to share CSV report.")
                                    }
                                },
                                onInspectReceipt = viewModel::showReceiptPreview
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                isAdminUnlocked = isAdminUnlocked,
                                bondedPrinters = bondedPrinters,
                                discoveredPrinters = discoveredPrinters,
                                isScanningPrinters = isScanningPrinters,
                                isPrinting = isPrinting,
                                onUnlockAdmin = viewModel::unlockAdmin,
                                onLockAdmin = viewModel::lockAdmin,
                                onThemeModeChange = viewModel::setThemeMode,
                                onRefreshPairedPrinters = {
                                    if (!viewModel.printerManager.hasBluetoothPermissions()) {
                                        val perms = viewModel.printerManager.requiredPermissions()
                                        if (perms.isNotEmpty()) btPermissionLauncher.launch(perms)
                                    } else {
                                        viewModel.refreshBondedPrinters()
                                        viewModel.emitMessage("Paired Bluetooth devices refreshed.")
                                    }
                                },
                                onStartScanPrinters = viewModel::startPrinterScan,
                                onStopScanPrinters = viewModel::stopPrinterScan,
                                onSelectPrinter = viewModel::selectPrinter,
                                onClearPrinter = viewModel::clearSelectedPrinter,
                                onPrinterConfigChange = viewModel::setPrinterConfig,
                                onPrinterCharsPerLineChange = viewModel::setPrinterCharsPerLine,
                                onTestPrint = viewModel::printTestReceipt,
                                onSaveShopProfile = viewModel::updateShopProfile,
                                onRequirePinToggle = viewModel::setRequireAdminPin,
                                onChangeAdminPin = viewModel::changeAdminPin
                            )
                        }
                    }
                }
            }
        }
    }

    activeReceiptSale?.let { sale ->
        ReceiptPreviewSheet(
            saleWithItems = sale,
            settings = settings,
            isPrinting = isPrinting,
            onPrintClick = { viewModel.printSaleReceipt(sale) },
            onShareClick = {
                val text = EscPosReceiptBuilder.buildShareText(sale, settings)
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                }
                try {
                    context.startActivity(android.content.Intent.createChooser(send, "Share bill"))
                } catch (_: Exception) {
                    viewModel.emitMessage("No app available to share the bill.")
                }
            },
            onDismiss = viewModel::dismissReceiptPreview,
            cancelRequiresPin = settings.requireAdminPinForLock && !isAdminUnlocked,
            onVerifyPin = viewModel::verifyAdminPin,
            onCancelBill = { reason -> viewModel.cancelSale(sale, reason) }
        )
    }
}
