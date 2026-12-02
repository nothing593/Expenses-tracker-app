package com.moneytracker.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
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
import com.moneytracker.app.ui.components.LocalSuccess
import com.moneytracker.app.ui.components.Motion
import com.moneytracker.app.ui.components.SuccessOverlay
import com.moneytracker.app.ui.components.SuccessState
import com.moneytracker.app.ui.components.confirmHaptic
import com.moneytracker.app.ui.home.HomeScreen
import com.moneytracker.app.ui.reports.ReportsScreen
import com.moneytracker.app.ui.settings.SettingsScreen
import com.moneytracker.app.ui.subscriptions.SubscriptionEditScreen
import com.moneytracker.app.ui.subscriptions.SubscriptionsScreen
import com.moneytracker.app.ui.transactions.TransactionEditScreen
import com.moneytracker.app.ui.transactions.TransactionsScreen
import kotlinx.coroutines.launch

enum class TopLevel(val label: String, val selected: ImageVector, val unselected: ImageVector) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    TRANSACTIONS("History", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    REPORTS("Reports", Icons.Filled.PieChart, Icons.Outlined.PieChart),
    BUDGETS("Budgets", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    SUBSCRIPTIONS("Bills", Icons.Filled.Autorenew, Icons.Outlined.Autorenew),
}

/** App-wide snackbar, shown by whichever screen's Scaffold is on top. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

private const val MAIN = "main"

class Navigator(private val nav: NavHostController, private val showTab: (TopLevel) -> Unit) {
    fun back() { nav.popBackStack() }
    fun addTransaction(type: TransactionType = TransactionType.EXPENSE) = nav.navigate("transaction?type=${type.name}")
    fun editTransaction(id: Long) = nav.navigate("transaction?id=$id")
    fun addSubscription() = nav.navigate("subscription")
    fun editSubscription(id: Long) = nav.navigate("subscription?id=$id")
    fun settings() = nav.navigate("settings")
    fun tab(tab: TopLevel) {
        if (nav.currentDestination?.route != MAIN) nav.popBackStack(MAIN, inclusive = false)
        showTab(tab)
    }
}

// Screen transitions: forms slide up from the bottom, settings slides in from the side.
private const val ENTER_MS = 340
private const val EXIT_MS = 220

@Composable
fun MoneyTrackerRoot(viewModel: AppViewModel, settings: AppSettings, openSubscriptionsSignal: Int) {
    val nav = rememberNavController()
    val pager = rememberPagerState { TopLevel.entries.size }
    val scope = rememberCoroutineScope()
    val navigator = remember(nav) {
        Navigator(nav) { tab -> scope.launch { pager.animateScrollToPage(tab.ordinal) } }
    }
    val snackbar = remember { SnackbarHostState() }
    val success = remember { SuccessState() }
    val view = LocalView.current
    val backStack by nav.currentBackStackEntryAsState()
    val onMain = backStack?.destination?.route.let { it == null || it == MAIN }
    val currentTab = TopLevel.entries[pager.currentPage]

    LaunchedEffect(openSubscriptionsSignal) {
        if (openSubscriptionsSignal > 0) navigator.tab(TopLevel.SUBSCRIPTIONS)
    }
    LaunchedEffect(Unit) {
        launch { viewModel.messages.collect { snackbar.showSnackbar(it) } }
        launch {
            viewModel.successes.collect {
                success.show(it)
                view.confirmHaptic()
            }
        }
    }

    CompositionLocalProvider(LocalSnackbar provides snackbar, LocalSuccess provides success) {
        Box(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 600.dp
                Row(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = wide && onMain,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut(tween(EXIT_MS)) + shrinkHorizontally(tween(EXIT_MS)),
                    ) {
                        NavigationRail {
                            TopLevel.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = tab == currentTab,
                                    onClick = { navigator.tab(tab) },
                                    icon = { Icon(if (tab == currentTab) tab.selected else tab.unselected, null) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        val consumed = when {
                            !onMain -> WindowInsets(0.dp)
                            wide -> WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start)
                            else -> WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                        }
                        NavHost(
                            navController = nav,
                            startDestination = MAIN,
                            modifier = Modifier.weight(1f).consumeWindowInsets(consumed),
                            enterTransition = { fadeIn(tween(ENTER_MS)) },
                            exitTransition = { fadeOut(tween(EXIT_MS)) },
                            popEnterTransition = { fadeIn(tween(ENTER_MS)) },
                            popExitTransition = { fadeOut(tween(EXIT_MS)) },
                        ) {
                            composable(
                                MAIN,
                                exitTransition = { fadeOut(tween(EXIT_MS)) + scaleOut(tween(ENTER_MS), targetScale = 0.96f) },
                            ) {
                                MainPager(pager, viewModel, settings, navigator, snackbar)
                            }
                            composable(
                                "transaction?id={id}&type={type}",
                                arguments = listOf(
                                    navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                                    navArgument("type") { type = NavType.StringType; defaultValue = TransactionType.EXPENSE.name },
                                ),
                                enterTransition = { sheetEnter() },
                                popExitTransition = { sheetExit() },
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
                                enterTransition = { sheetEnter() },
                                popExitTransition = { sheetExit() },
                            ) { entry ->
                                val id = entry.arguments?.getLong("id") ?: -1L
                                SubscriptionEditScreen(viewModel, settings, navigator, id.takeIf { it > 0 })
                            }
                            composable(
                                "settings",
                                enterTransition = {
                                    slideInHorizontally(tween(ENTER_MS, easing = Motion.EmphasizedDecelerate)) { it / 3 } +
                                        fadeIn(tween(ENTER_MS))
                                },
                                popExitTransition = {
                                    slideOutHorizontally(tween(EXIT_MS, easing = Motion.EmphasizedAccelerate)) { it / 3 } +
                                        fadeOut(tween(EXIT_MS))
                                },
                            ) { SettingsScreen(viewModel, settings, navigator) }
                        }
                        AnimatedVisibility(
                            visible = !wide && onMain,
                            enter = fadeIn() + expandVertically(expandFrom = androidx.compose.ui.Alignment.Top),
                            exit = fadeOut(tween(EXIT_MS)) + shrinkVertically(tween(EXIT_MS)),
                        ) {
                            NavigationBar {
                                TopLevel.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = tab == currentTab,
                                        onClick = { navigator.tab(tab) },
                                        icon = { Icon(if (tab == currentTab) tab.selected else tab.unselected, null) },
                                        label = { Text(tab.label, maxLines = 1) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            SuccessOverlay(success)
        }
    }
}

private fun sheetEnter() =
    slideInVertically(tween(ENTER_MS, easing = Motion.EmphasizedDecelerate)) { it / 4 } + fadeIn(tween(ENTER_MS / 2))

private fun sheetExit() =
    slideOutVertically(tween(EXIT_MS, easing = Motion.EmphasizedAccelerate)) { it / 4 } + fadeOut(tween(EXIT_MS))

/** The five tabs. Swipe left/right to move between them; the page follows your finger. */
@Composable
private fun MainPager(
    pager: PagerState,
    vm: AppViewModel,
    settings: AppSettings,
    nav: Navigator,
    snackbar: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    // Back from any tab returns to Home before leaving the app.
    BackHandler(enabled = pager.currentPage != 0) {
        scope.launch { pager.animateScrollToPage(0) }
    }
    HorizontalPager(
        state = pager,
        beyondViewportPageCount = 1,
        key = { TopLevel.entries[it].name },
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        // Only the visible tab shows snackbars, so a message never appears twice mid-swipe.
        val idle = remember { SnackbarHostState() }
        CompositionLocalProvider(LocalSnackbar provides if (page == pager.currentPage) snackbar else idle) {
            when (TopLevel.entries[page]) {
                TopLevel.HOME -> HomeScreen(vm, settings, nav)
                TopLevel.TRANSACTIONS -> TransactionsScreen(vm, settings, nav)
                TopLevel.REPORTS -> ReportsScreen(vm, settings, nav)
                TopLevel.BUDGETS -> BudgetsScreen(vm, settings, nav)
                TopLevel.SUBSCRIPTIONS -> SubscriptionsScreen(vm, settings, nav)
            }
        }
    }
}
