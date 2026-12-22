package com.dukaankhata.app.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dukaankhata.app.MainViewModel
import com.dukaankhata.app.R
import com.dukaankhata.app.ShopState
import com.dukaankhata.app.data.local.ShopProfileEntity
import com.dukaankhata.app.ui.screens.CustomerDetailScreen
import com.dukaankhata.app.ui.screens.CustomerFormScreen
import com.dukaankhata.app.ui.screens.CustomersScreen
import com.dukaankhata.app.ui.screens.EntryFormScreen
import com.dukaankhata.app.ui.screens.HomeScreen
import com.dukaankhata.app.ui.screens.InfoScreen
import com.dukaankhata.app.ui.screens.LockScreen
import com.dukaankhata.app.ui.screens.ReportsScreen
import com.dukaankhata.app.ui.screens.SettingsScreen
import com.dukaankhata.app.ui.screens.SetupScreen
import com.dukaankhata.app.ui.screens.ShopProfileScreen
import com.dukaankhata.app.ui.screens.SplashScreen
import com.dukaankhata.app.ui.screens.TransactionsScreen
import com.dukaankhata.app.ui.theme.DK
import kotlinx.coroutines.delay

object Routes {
    const val HOME = "home"
    const val CUSTOMERS = "customers"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val TRANSACTIONS = "transactions"
    const val PROFILE = "shopProfile"
    const val ABOUT = "about"
    const val PRIVACY = "privacy"
    const val DETAIL = "customer/{id}"
    const val FORM = "customerForm?editId={editId}"
    const val GIVE = "give?customerId={customerId}"
    const val RECEIVE = "receive?customerId={customerId}"
}

@Composable
fun AppRoot(vm: MainViewModel, onLanguageChanged: () -> Unit) {
    val shopState by vm.shopState.collectAsStateWithLifecycle()
    val locked by vm.lock.locked.collectAsStateWithLifecycle()
    var splashDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(700); splashDone = true }

    val state = shopState
    when {
        !splashDone || state is ShopState.Loading -> SplashScreen()
        state is ShopState.Missing -> SetupScreen(vm, onLanguageChanged)
        locked -> LockScreen(vm) { vm.lock.unlock() }
        state is ShopState.Ready -> MainNav(vm, state.shop, onLanguageChanged)
    }
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

@Composable
private fun MainNav(vm: MainViewModel, shop: ShopProfileEntity, onLanguageChanged: () -> Unit) {
    val nav = rememberNavController()
    val backEntry by nav.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val tabs = listOf(
        Tab(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
        Tab(Routes.CUSTOMERS, R.string.nav_customers, Icons.Filled.Person),
        Tab(Routes.REPORTS, R.string.nav_reports, Icons.Filled.DateRange),
        Tab(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings)
    )
    val showBottom = route in tabs.map { it.route }

    fun NavController.openCustomer(id: String) = navigate("customer/$id")
    fun NavController.openTab(r: String) = navigate(r) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        containerColor = DK.Bg,
        contentWindowInsets = if (showBottom) WindowInsets(0, 0, 0, 0) else WindowInsets.navigationBars,
        bottomBar = {
            if (showBottom) {
                NavigationBar(containerColor = DK.Surface) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { if (route != t.route) nav.openTab(t.route) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(stringResource(t.label)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DK.Bg, selectedTextColor = DK.Green, indicatorColor = DK.Green,
                                unselectedIconColor = DK.Muted, unselectedTextColor = DK.Muted
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(pad)) {
            composable(Routes.HOME) {
                HomeScreen(vm, shop,
                    onGive = { nav.navigate("give?customerId=") },
                    onReceive = { nav.navigate("receive?customerId=") },
                    onAddCustomer = { nav.navigate("customerForm") },
                    onViewAll = { nav.navigate(Routes.TRANSACTIONS) },
                    onOpenCustomer = { nav.openCustomer(it) })
            }
            composable(Routes.CUSTOMERS) {
                CustomersScreen(vm, onOpen = { nav.openCustomer(it) }, onAdd = { nav.navigate("customerForm") })
            }
            composable(Routes.REPORTS) { ReportsScreen(vm, shop) }
            composable(Routes.SETTINGS) {
                SettingsScreen(vm, shop, onProfile = { nav.navigate(Routes.PROFILE) }, onAbout = { nav.navigate(Routes.ABOUT) },
                    onPrivacy = { nav.navigate(Routes.PRIVACY) }, onLanguageChanged = onLanguageChanged)
            }
            composable(Routes.TRANSACTIONS) {
                TransactionsScreen(vm, onBack = { nav.popBackStack() }, onOpenCustomer = { nav.openCustomer(it) })
            }
            composable(Routes.PROFILE) { ShopProfileScreen(vm, shop) { nav.popBackStack() } }
            composable(Routes.ABOUT) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
                InfoScreen(stringResource(R.string.about), stringResource(R.string.about_text, version)) { nav.popBackStack() }
            }
            composable(Routes.PRIVACY) {
                InfoScreen(stringResource(R.string.privacy), stringResource(R.string.privacy_text)) { nav.popBackStack() }
            }
            composable(Routes.DETAIL, arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                val id = e.arguments?.getString("id").orEmpty()
                CustomerDetailScreen(vm, shop, id,
                    onBack = { nav.popBackStack() },
                    onGive = { nav.navigate("give?customerId=$id") },
                    onReceive = { nav.navigate("receive?customerId=$id") },
                    onEdit = { nav.navigate("customerForm?editId=$id") })
            }
            composable(Routes.FORM, arguments = listOf(navArgument("editId") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                val editId = e.arguments?.getString("editId")
                CustomerFormScreen(vm, editId, onBack = { nav.popBackStack() }, onSaved = { id ->
                    if (editId != null) nav.popBackStack()
                    else nav.navigate("customer/$id") { popUpTo(Routes.HOME) }
                })
            }
            composable(Routes.GIVE, arguments = listOf(navArgument("customerId") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                EntryFormScreen(vm, shop, payment = false, presetCustomerId = e.arguments?.getString("customerId")?.ifBlank { null }) { nav.popBackStack() }
            }
            composable(Routes.RECEIVE, arguments = listOf(navArgument("customerId") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                EntryFormScreen(vm, shop, payment = true, presetCustomerId = e.arguments?.getString("customerId")?.ifBlank { null }) { nav.popBackStack() }
            }
        }
    }
}
