package com.moneytracker.app.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.budgets.BudgetsScreen
import com.moneytracker.app.ui.home.HomeScreen
import com.moneytracker.app.ui.reports.ReportsScreen
import com.moneytracker.app.ui.settings.SettingsScreen
import com.moneytracker.app.ui.subscriptions.SubscriptionEditScreen
import com.moneytracker.app.ui.subscriptions.SubscriptionsScreen
import com.moneytracker.app.ui.transactions.TransactionEditScreen
import com.moneytracker.app.ui.transactions.TransactionsScreen

enum class TopLevel(val route: String, val label: String, val selected: ImageVector, val unselected: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TRANSACTIONS("transactions", "History", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    REPORTS("reports", "Reports", Icons.Filled.PieChart, Icons.Outlined.PieChart),
    BUDGETS("budgets", "Budgets", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    SUBSCRIPTIONS("subscriptions", "Bills", Icons.Filled.Autorenew, Icons.Outlined.Autorenew),
}

/** App-wide snackbar, shown by whichever screen's Scaffold is on top. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

class Navigator(private val nav: NavHostController) {
    fun back() { nav.popBackStack() }
    fun addTransaction(type: TransactionType = TransactionType.EXPENSE) = nav.navigate("transaction?type=${type.name}")
    fun editTransaction(id: Long) = nav.navigate("transaction?id=$id")
    fun addSubscription() = nav.navigate("subscription")
    fun editSubscription(id: Long) = nav.navigate("subscription?id=$id")
    fun settings() = nav.navigate("settings")
    fun tab(tab: TopLevel) = nav.navigate(tab.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun MoneyTrackerRoot(viewModel: AppViewModel, settings: AppSettings, openSubscriptionsSignal: Int) {
    val nav = rememberNavController()
    val navigator = remember(nav) { Navigator(nav) }
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val current = TopLevel.entries.firstOrNull { it.route == route }

    LaunchedEffect(openSubscriptionsSignal) {
        if (openSubscriptionsSignal > 0) navigator.tab(TopLevel.SUBSCRIPTIONS)
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val showNav = current != null
            Row(Modifier.fillMaxSize()) {
                if (wide && showNav) {
                    NavigationRail {
                        TopLevel.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = tab == current,
                                onClick = { navigator.tab(tab) },
                                icon = { Icon(if (tab == current) tab.selected else tab.unselected, null) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    val consumed = when {
                        !showNav -> WindowInsets(0.dp)
                        wide -> WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start)
                        else -> WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                    }
                    NavHost(
                        navController = nav,
                        startDestination = TopLevel.HOME.route,
                        modifier = Modifier.weight(1f).consumeWindowInsets(consumed),
                        enterTransition = { fadeIn(tween(220)) },
                        exitTransition = { fadeOut(tween(160)) },
                    ) {
                        composable(TopLevel.HOME.route) { HomeScreen(viewModel, settings, navigator) }
                        composable(TopLevel.TRANSACTIONS.route) { TransactionsScreen(viewModel, settings, navigator) }
                        composable(TopLevel.REPORTS.route) { ReportsScreen(viewModel, settings, navigator) }
                        composable(TopLevel.BUDGETS.route) { BudgetsScreen(viewModel, settings, navigator) }
                        composable(TopLevel.SUBSCRIPTIONS.route) { SubscriptionsScreen(viewModel, settings, navigator) }
                        composable(
                            "transaction?id={id}&type={type}",
                            arguments = listOf(
                                navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("type") { type = NavType.StringType; defaultValue = TransactionType.EXPENSE.name },
                            ),
                        ) { entry ->
                            val id = entry.arguments?.getLong("id") ?: -1L
                            val type = entry.arguments?.getString("type")
                                ?.let { t -> TransactionType.entries.firstOrNull { it.name == t } }
                                ?: TransactionType.EXPENSE
                            TransactionEditScreen(viewModel, settings, navigator, id.takeIf { it > 0 }, type)
                        }
                        composable(
                            "subscription?id={id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
                        ) { entry ->
                            val id = entry.arguments?.getLong("id") ?: -1L
                            SubscriptionEditScreen(viewModel, settings, navigator, id.takeIf { it > 0 })
                        }
                        composable("settings") { SettingsScreen(viewModel, settings, navigator) }
                    }
                    if (!wide && showNav) {
                        NavigationBar {
                            TopLevel.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = tab == current,
                                    onClick = { navigator.tab(tab) },
                                    icon = { Icon(if (tab == current) tab.selected else tab.unselected, null) },
                                    label = { Text(tab.label, maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
