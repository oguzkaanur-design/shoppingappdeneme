package com.shoppingapp.ui

import android.app.Activity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shoppingapp.R
import com.shoppingapp.feature.account.AccountScreen
import com.shoppingapp.feature.backup.BackupScreen
import com.shoppingapp.feature.language.LanguageScreen
import com.shoppingapp.feature.legal.LegalScreen
import com.shoppingapp.feature.money.SavingsScreen
import com.shoppingapp.feature.offers.FlyerListScreen
import com.shoppingapp.feature.offers.FlyerListViewModel
import com.shoppingapp.feature.offers.OffersScreen
import com.shoppingapp.feature.pantry.PantryScreen
import com.shoppingapp.feature.pantry.UseFirstScreen
import com.shoppingapp.feature.receipt.ReceiptScreen
import com.shoppingapp.feature.reports.ReportScreen
import com.shoppingapp.feature.scanner.BarcodeScannerScreen
import com.shoppingapp.feature.share.SharedListImportDialog
import com.shoppingapp.feature.share.ShareImportViewModel
import com.shoppingapp.feature.theme.ThemeScreen
import com.shoppingapp.feature.stats.PfandScreen
import com.shoppingapp.feature.stats.StatsScreen
import com.shoppingapp.ui.theme.AppUiStyle
import com.shoppingapp.ui.theme.LocalAppUiStyle
import com.shoppingapp.widget.QuickActionRoutes

data class BottomNavItem(@StringRes val labelRes: Int, val route: String, val icon: ImageVector)

// Alt bar 5 sekmeyle sınırlı. Kiler v2.0'da günlük kullanılan bir sekme oldu;
// Pfand artık Cebim ekranındaki karttan açılıyor (iade tutarı zaten oraya yazılıyor).
private val bottomItems = listOf(
    BottomNavItem(R.string.nav_list, "home", Icons.Default.Home),
    BottomNavItem(R.string.nav_pantry, "pantry", Icons.Default.Kitchen),
    BottomNavItem(R.string.nav_offers, "offers", Icons.Default.LocalOffer),
    BottomNavItem(R.string.nav_flyer_list, "flyerList", Icons.Default.Bookmark),
    BottomNavItem(R.string.nav_money, "money", Icons.Default.Savings)
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    routeRequest: String? = null,
    onRouteHandled: () -> Unit = {},
    sharedText: String? = null,
    onSharedTextHandled: () -> Unit = {},
    /** Web panosundan açılan fiş/barkod ekranı kapanınca HUD'a dön. */
    closeAfterFlow: Boolean = false
) {
    val navController = rememberNavController()
    val uiStyle = LocalAppUiStyle.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isScanner = currentRoute == "scanner"
    val isReceipt = currentRoute == "receipt"
    val isMarketTrip = currentRoute == "marketTrip"
    val isUseFirst = currentRoute == "useFirst"
    val isFullScreen = isScanner || isReceipt || isMarketTrip || isUseFirst
    val flyerListViewModel: FlyerListViewModel = hiltViewModel()
    val flyerCount by flyerListViewModel.count.collectAsState()
    val shareImportViewModel: ShareImportViewModel = hiltViewModel()
    val context = androidx.compose.ui.platform.LocalContext.current
    var openAddOnStart by remember { mutableStateOf(false) }
    var closeAddOnStart by remember { mutableStateOf(false) }

    if (sharedText != null) {
        SharedListImportDialog(
            text = sharedText,
            onDismiss = onSharedTextHandled,
            onConfirm = { lines ->
                shareImportViewModel.import(lines) { added ->
                    onSharedTextHandled()
                    if (added > 0) {
                        navController.navigateTopLevel("home")
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.toast_import_added, added),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }

    // Bildirim ve widget kısayolları: istek bir kez tüketilir.
    LaunchedEffect(routeRequest) {
        val route = routeRequest ?: return@LaunchedEffect
        if (route == QuickActionRoutes.ADD_PRODUCT) {
            openAddOnStart = true
            navController.navigateTopLevel("home")
        } else if (route == QuickActionRoutes.TODAY) {
            // Widget "Bugünkü liste": ekleme sayfası açık kalmış olsa da listeyi göster.
            closeAddOnStart = true
            navController.navigateTopLevel(QuickActionRoutes.TODAY)
        } else if (route == "scanner" || route == "receipt" || route == "backup" ||
            route == "stats" || route == "pfand" || route == "legal" || route == "theme"
        ) {
            navController.navigate(route) { launchSingleTop = true }
        } else {
            navController.navigateTopLevel(route)
        }
        onRouteHandled()
    }

    Scaffold(
        bottomBar = {
            if (!isFullScreen) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { navController.navigateTopLevel(item.route) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            icon = {
                                if (item.route == "flyerList" && flyerCount > 0) {
                                    BadgedBox(badge = { Badge { Text(stringResource(R.string.p_x, flyerCount)) } }) {
                                        Icon(item.icon, contentDescription = null)
                                    }
                                } else {
                                    Icon(item.icon, contentDescription = null)
                                }
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            // Kompakt stilde ikonlar öne çıkar; genişlik listeden çalınmaz.
                            alwaysShowLabel = uiStyle != AppUiStyle.COMPACT
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            // Dış Scaffold durum çubuğu ve alt bar boşluğunu hesaplar. İçteki
            // Scaffold/TopAppBar aynı insetleri tekrar eklemesin diye tüketilir.
            modifier = if (isFullScreen) {
                Modifier
            } else {
                Modifier.padding(padding).consumeWindowInsets(padding)
            }
        ) {
            composable("home") {
                ShoppingScreen(
                    onNavigateToStats = { navController.navigateTopLevel("stats") },
                    onNavigateToScanner = { navController.navigate("scanner") },
                    onNavigateToBackup = { navController.navigate("backup") },
                    onNavigateToReceipt = { navController.navigate("receipt") },
                    onNavigateToMarketTrip = { navController.navigate("marketTrip") },
                    openAddOnStart = openAddOnStart,
                    onAddRequestHandled = { openAddOnStart = false },
                    closeAddOnStart = closeAddOnStart,
                    onCloseAddRequestHandled = { closeAddOnStart = false }
                )
            }
            composable("marketTrip") {
                MarketTripScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("pantry") {
                PantryScreen(onOpenUseFirst = { navController.navigate("useFirst") })
            }
            composable("useFirst") {
                UseFirstScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("offers") { OffersScreen() }
            composable("flyerList") { FlyerListScreen() }
            composable("money") {
                SavingsScreen(
                    onOpenPfand = { navController.navigateTopLevel("pfand") },
                    onOpenReport = { navController.navigate("reports") }
                )
            }
            composable("pfand") { PfandScreen() }
            composable("reports") {
                ReportScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("stats") {
                StatsScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("backup") {
                BackupScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToLegal = { navController.navigate("legal") },
                    onNavigateToLanguage = { navController.navigate("language") },
                    onNavigateToTheme = { navController.navigate("theme") },
                    onNavigateToAccount = { navController.navigate("account") }
                )
            }
            composable("account") {
                AccountScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("language") {
                LanguageScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("theme") {
                ThemeScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("legal") {
                LegalScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("scanner") {
                BarcodeScannerScreen(
                    onClose = {
                        if (closeAfterFlow) (context as? Activity)?.finish()
                        else navController.popBackStack()
                    }
                )
            }
            composable("receipt") {
                ReceiptScreen(
                    onClose = {
                        if (closeAfterFlow) (context as? Activity)?.finish()
                        else navController.popBackStack()
                    }
                )
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
