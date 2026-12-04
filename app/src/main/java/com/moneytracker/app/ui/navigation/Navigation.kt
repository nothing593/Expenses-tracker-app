package com.moneytracker.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.moneytracker.app.ui.components.ConfettiOverlay
import com.moneytracker.app.ui.components.LocalPenny
import com.moneytracker.app.ui.components.PennyState
import com.moneytracker.app.ui.components.paperGrain
import com.moneytracker.app.ui.components.doodleBackground
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import androidx.compose.foundation.border
import com.moneytracker.app.ui.components.ConfettiState
import com.moneytracker.app.ui.components.LocalConfetti
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.ui.theme.Vibe
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.SnackbarHostState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    fun review() = nav.navigate("review") { launchSingleTop = true }
    fun reviewEdit(pendingId: Long) = nav.navigate("transaction?pending=$pendingId")
    fun tab(tab: TopLevel) {
        if (nav.currentDestination?.route != MAIN) nav.popBackStack(MAIN, inclusive = false)
        showTab(tab)
    }
}

// Screen transitions: forms slide up from the bottom, settings slides in from the side.
private const val ENTER_MS = 340
private const val EXIT_MS = 220

@Composable
fun MoneyTrackerRoot(
    viewModel: AppViewModel,
    settings: AppSettings,
    openSubscriptionsSignal: Int,
    openReviewSignal: Int = 0,
    editRequest: Triple<String, Long, Int>? = null,
) {
    val nav = rememberNavController()
    val pager = rememberPagerState { TopLevel.entries.size }
    val scope = rememberCoroutineScope()
    val navigator = remember(nav) {
        Navigator(nav) { tab -> scope.launch { pager.animateScrollToPage(tab.ordinal) } }
    }
    val snackbar = remember { SnackbarHostState() }
    val success = remember { SuccessState() }
    val confetti = remember { ConfettiState() }
    val penny = remember { PennyState() }
    val view = LocalView.current
    val backStack by nav.currentBackStackEntryAsState()
    val onMain = backStack?.destination?.route.let { it == null || it == MAIN }

    // "Change" on an automatically added payment opens it for editing.
    LaunchedEffect(editRequest) {
        val (kind, id, _) = editRequest ?: return@LaunchedEffect
        if (kind == com.moneytracker.app.MainActivity.EXTRA_EDIT_SUBSCRIPTION) navigator.editSubscription(id)
        else navigator.editTransaction(id)
    }
    LaunchedEffect(openReviewSignal) {
        if (openReviewSignal > 0) navigator.review()
    }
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
        launch {
            viewModel.added.collect { t ->
                view.confirmHaptic()
                if (pager.currentPage == TopLevel.HOME.ordinal) penny.react(t) else success.show("Saved")
            }
        }
    }

    CompositionLocalProvider(
        LocalSnackbar provides snackbar, LocalSuccess provides success, LocalConfetti provides confetti, LocalPenny provides penny,
    ) {
        val hazeState = remember { HazeState() }
        BoxWithConstraints(Modifier.fillMaxSize().paperGrain(LocalMoneyColors.current.dark)) {
            val wide = maxWidth >= 600.dp
            val showPill = !wide && onMain
            Row(Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = wide && onMain,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut(tween(EXIT_MS)) + shrinkHorizontally(tween(EXIT_MS)),
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                            .padding(start = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PillNavBar(pager, vertical = true, onSelect = navigator::tab)
                    }
                }
                val consumed = if (wide && onMain) {
                    WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start)
                } else WindowInsets(0.dp)
                CompositionLocalProvider(LocalNavBarSpace provides if (showPill) PillSpace else 0.dp) {
                  // Everything in here (doodle background + screens) is what the glass dock blurs.
                  Box(Modifier.weight(1f).fillMaxHeight().haze(hazeState)) {
                    Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.background).doodleBackground())
                    NavHost(
                        navController = nav,
                        startDestination = MAIN,
                        modifier = Modifier.fillMaxSize().consumeWindowInsets(consumed),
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
                            "transaction?id={id}&type={type}&pending={pending}",
                            arguments = listOf(
                                navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("pending") { type = NavType.LongType; defaultValue = -1L },
                                navArgument("type") { type = NavType.StringType; defaultValue = TransactionType.EXPENSE.name },
                            ),
                            enterTransition = { sheetEnter() },
                            popExitTransition = { sheetExit() },
                        ) { entry ->
                            val id = entry.arguments?.getLong("id") ?: -1L
                            val type = entry.arguments?.getString("type")
                                ?.let { t -> TransactionType.entries.firstOrNull { it.name == t } }
                                ?: TransactionType.EXPENSE
                            val pendingId = entry.arguments?.getLong("pending") ?: -1L
                            TransactionEditScreen(viewModel, settings, navigator, id.takeIf { it > 0 }, type, pendingId.takeIf { it > 0 })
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
                        composable(
                            "review",
                            enterTransition = { sheetEnter() },
                            popExitTransition = { sheetExit() },
                        ) { com.moneytracker.app.ui.review.ReviewScreen(viewModel, settings, navigator) }
                    }
                  }
                }
            }

            // Phone: a frosted-glass dock floats over the content; what's behind shows through, blurred.
            AnimatedVisibility(
                visible = showPill,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(ENTER_MS)) + slideInVertically(tween(ENTER_MS, easing = Motion.EmphasizedDecelerate)) { it },
                exit = fadeOut(tween(EXIT_MS)) + slideOutVertically(tween(EXIT_MS, easing = Motion.EmphasizedAccelerate)) { it },
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PillNavBar(pager, vertical = false, onSelect = navigator::tab, hazeState = hazeState)
                }
            }
            SuccessOverlay(success)
            ConfettiOverlay(confetti)
        }
    }
}

/** Extra bottom space top-level screens leave for the floating pill bar. */
val LocalNavBarSpace = staticCompositionLocalOf { 0.dp }
private val PillSpace = 88.dp

/** Insets for top-level screens: system bars plus room for the floating pill on phones. */
@Composable
fun tabScreenInsets(): WindowInsets =
    ScaffoldDefaults.contentWindowInsets.add(WindowInsets(bottom = LocalNavBarSpace.current))

/**
 * Dark pill with icon tabs. The coral circle tracks the pager's exact position,
 * so it glides along with your finger while you swipe between tabs.
 */
@Composable
private fun PillNavBar(pager: PagerState, vertical: Boolean, onSelect: (TopLevel) -> Unit, hazeState: HazeState? = null) {
    val dark = LocalMoneyColors.current.dark
    val glass = hazeState != null
    val pillColor = when {
        glass -> Color.Transparent
        dark -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> Vibe.Ink
    }
    // Smoky glass: blurred content behind, a dark tint for contrast, a little grain.
    // Phones before Android 12 can't blur, so they get a denser tint instead.
    val glassStyle = HazeStyle(
        backgroundColor = MaterialTheme.colorScheme.background,
        tint = HazeTint(Vibe.Ink.copy(alpha = if (dark) 0.28f else 0.34f)),
        blurRadius = 16.dp,
        noiseFactor = 0.1f,
        fallbackTint = HazeTint(Vibe.Ink.copy(alpha = 0.7f)),
    )
    val item = 60.dp
    val dot = 48.dp
    val count = TopLevel.entries.size
    val position = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, (count - 1).toFloat())
    Surface(
        shape = CircleShape,
        color = pillColor,
        shadowElevation = if (glass) 0.dp else 6.dp,
        border = when {
            glass -> BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            dark -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            else -> null
        },
        modifier = if (hazeState != null) Modifier.clip(CircleShape).hazeChild(hazeState, glassStyle) else Modifier,
    ) {
        val inner = @Composable {
            TopLevel.entries.forEachIndexed { i, tab ->
                val closeness = (1f - kotlin.math.abs(position - i)).coerceIn(0f, 1f)
                val tint = lerp(Color.White.copy(alpha = 0.62f), Color.White, closeness)
                Box(
                    Modifier.size(item)
                        .clip(CircleShape)
                        .semantics(mergeDescendants = true) {
                            contentDescription = tab.label
                            role = Role.Tab
                            selected = i == pager.currentPage
                        }
                        .clickable { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (closeness > 0.5f) tab.selected else tab.unselected, null, tint = tint,
                        modifier = Modifier.size(24.dp).graphicsLayer { val k = 1f + 0.08f * closeness; scaleX = k; scaleY = k })
                }
            }
        }
        Box(Modifier.padding(6.dp)) {
            // Sliding coral indicator
            Box(
                Modifier
                    .graphicsLayer {
                        val step = item.toPx() * position + (item.toPx() - dot.toPx()) / 2
                        if (vertical) translationY = step else translationX = step
                        if (vertical) translationX = (item.toPx() - dot.toPx()) / 2 else translationY = (item.toPx() - dot.toPx()) / 2
                    }
                    .size(dot)
                    .background(Vibe.Coral, CircleShape)
                    .border(1.5.dp, Vibe.Ink, CircleShape),
            )
            if (vertical) Column { inner() } else Row { inner() }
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
        // Rebuild the tab when the date changes, so "today", days left and the month are never stale.
        val today by vm.today.collectAsStateWithLifecycle()
        CompositionLocalProvider(LocalSnackbar provides if (page == pager.currentPage) snackbar else idle) {
          androidx.compose.runtime.key(today) {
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
}
