package com.moneytracker.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import com.moneytracker.app.ui.components.FallingCoin
import com.moneytracker.app.ui.components.LocalPenny
import com.moneytracker.app.ui.components.Motion
import com.moneytracker.app.ui.components.OdometerText
import com.moneytracker.app.ui.components.SpeechBubble
import com.moneytracker.app.ui.components.Sticker
import com.moneytracker.app.ui.components.TickerBand
import com.moneytracker.app.ui.components.rememberBubble
import com.moneytracker.app.ui.components.tiltOnTouch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.BuildConfig
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.BudgetEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.SpendMood
import com.moneytracker.app.ui.components.AnimatedMoneyText
import com.moneytracker.app.ui.components.CategoryIcon
import com.moneytracker.app.ui.components.EmptyState
import com.moneytracker.app.ui.components.GlowRing
import com.moneytracker.app.ui.components.LocalConfetti
import com.moneytracker.app.ui.components.MonthSelector
import com.moneytracker.app.ui.components.MoodStrip
import com.moneytracker.app.ui.components.SectionCard
import com.moneytracker.app.ui.components.SpendingBuddy
import com.moneytracker.app.ui.components.StatTile
import com.moneytracker.app.ui.components.StreakBadge
import com.moneytracker.app.ui.components.TransactionItem
import com.moneytracker.app.ui.components.enterAnimation
import com.moneytracker.app.ui.components.pressScale
import com.moneytracker.app.ui.components.rememberEnterTracker
import com.moneytracker.app.ui.components.serifRich
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.navigation.TopLevel
import com.moneytracker.app.ui.navigation.tabScreenInsets
import com.moneytracker.app.ui.statsFor
import com.moneytracker.app.ui.streakOf
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.ui.theme.SerifFamily
import com.moneytracker.app.ui.theme.Vibe
import com.moneytracker.app.ui.transactions.rememberDeleteWithUndo
import com.moneytracker.app.util.Dates
import com.moneytracker.app.util.Money
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.math.abs

@Composable
fun HomeScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator) {
    val all by vm.transactions.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val currency = settings.currencyCode
    val snackbar = LocalSnackbar.current
    val confetti = LocalConfetti.current
    val scope = rememberCoroutineScope()

    val transactions = all ?: emptyList()
    val stats = remember(transactions, month) { transactions.statsFor(month) }
    val limit = budgets.firstOrNull { it.key == BudgetEntity.OVERALL }?.limitMinor
    val mood = SpendMood.of(stats, limit)
    val streak = remember(transactions, limit) { streakOf(transactions, limit) }
    val upcoming = remember(subs) {
        subs.filter { it.active && Dates.daysUntil(it.nextDueDate) <= 14 }.sortedBy { it.nextDueDate }.take(6)
    }
    val enter = rememberEnterTracker()
    val deleteTx = rememberDeleteWithUndo(vm)
    val todaySpent = transactions.filter { it.date == LocalDate.now() && it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

    // Penny: catches a coin for every new expense, jumps for income, quips when tapped.
    val penny = LocalPenny.current
    val coin = remember { Animatable(0f) }
    val squish = remember { Animatable(1f) }
    val jump = remember { Animatable(0f) }
    val (bubble, say) = rememberBubble()
    var quipIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(penny.pending) {
        val t = penny.pending ?: return@LaunchedEffect
        penny.consume()
        delay(380)
        val amt = Money.format(t.amountMinor, currency)
        if (t.type == TransactionType.EXPENSE) {
            coin.snapTo(0f)
            coin.animateTo(1f, tween(650, easing = LinearEasing))
            coin.snapTo(0f)
            launch { squish.snapTo(0.72f); squish.animateTo(1f, spring(dampingRatio = 0.28f, stiffness = Spring.StiffnessMediumLow)) }
            val lines = listOf("$amt on ${t.category.label}. Noted.", "$amt? I felt that.", "Om nom. $amt.", "Another $amt for ${t.category.label}.")
            say(lines[(t.amountMinor % lines.size).toInt()])
        } else {
            jump.animateTo(1f, tween(180, easing = Motion.EmphasizedDecelerate))
            launch { jump.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessLow)) }
            say(listOf("+$amt. Look at us!", "+$amt! Treat me nicely.")[(t.amountMinor % 2).toInt()])
        }
    }
    fun tapPenny() {
        scope.launch { squish.snapTo(0.8f); squish.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium)) }
        val lines = buildList {
            add("${Money.format(todaySpent, currency)} spent today.")
            stats.byCategory.firstOrNull()?.let { add("${it.first.label} is winning ${Dates.monthYear(month).substringBefore(' ')}.") }
            if (limit != null && month == YearMonth.now()) {
                val daysLeft = month.lengthOfMonth() - LocalDate.now().dayOfMonth + 1
                val perDay = ((limit - stats.expense) / daysLeft).coerceAtLeast(0)
                add("${Money.formatWhole(perDay, currency)} a day keeps us on budget.")
            }
            upcoming.firstOrNull()?.let { add("Next bill: ${it.name}, ${Dates.dueLabel(it.nextDueDate).lowercase()}.") }
            add("${stats.transactions.size} entries this month.")
        }
        say(lines[quipIndex % lines.size])
        quipIndex++
    }

    // Celebrate last month if it finished under budget (once per month, confetti!).
    val lastMonth = YearMonth.now().minusMonths(1)
    val lastStats = remember(transactions) { transactions.statsFor(lastMonth) }
    val underLastMonth = limit != null && lastStats.transactions.isNotEmpty() && lastStats.expense <= limit
    LaunchedEffect(underLastMonth, settings.celebratedMonth) {
        if (underLastMonth && settings.celebratedMonth != lastMonth.toString()) {
            delay(700)
            confetti.fire()
            vm.setCelebrated(lastMonth)
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // Transparent screens don't get a text colour automatically; set it so text stays readable in dark mode.
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = tabScreenInsets(),
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        if (all != null && transactions.isEmpty() && subs.isEmpty()) {
            Column(Modifier.padding(padding).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SpendingBuddy(SpendMood.CHILL, size = 140.dp) }
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "Hi! I'm Penny, your money buddy",
                    message = "Add your first expense and I'll keep an eye on your spending vibe. Want a tour first? Load some sample data.",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { nav.addTransaction() }) { Text("Add expense") }
                            OutlinedButton(onClick = vm::loadSampleData) { Text("Load sample data") }
                        }
                    },
                )
            }
            return@Scaffold
        }

        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(340.dp),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalItemSpacing = 10.dp,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header", span = StaggeredGridItemSpan.FullLine) {
                Header(settings.userName, streak.days, onStreak = {
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(
                            if (streak.withBudget) "${streak.days}-day streak of staying within your daily budget 🔥"
                            else "${streak.days}-day logging streak. Set a budget to track spending streaks!"
                        )
                    }
                }, onSettings = nav::settings)
            }

            item(key = "hero", span = StaggeredGridItemSpan.FullLine) {
                Box(Modifier.enterAnimation(enter, "hero", 0)) {
                    HeroCard(
                        modifier = Modifier.padding(top = 40.dp),
                        mood = mood,
                        net = stats.net,
                        spent = stats.expense,
                        limit = limit,
                        month = month,
                        currency = currency,
                        onAdd = { nav.addTransaction() },
                        onIncome = { nav.addTransaction(TransactionType.INCOME) },
                        onBudget = { nav.tab(TopLevel.BUDGETS) },
                    )
                    // Penny sits on the top edge of the card.
                    Box(Modifier.align(Alignment.TopEnd).padding(end = 10.dp), contentAlignment = Alignment.BottomCenter) {
                        SpendingBuddy(
                            mood ?: SpendMood.BALANCED,
                            size = 112.dp,
                            modifier = Modifier
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    scaleY = squish.value
                                    scaleX = 2f - squish.value
                                    translationY = -jump.value * 46.dp.toPx()
                                }
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tapPenny() }
                                .testTag("penny"),
                        )
                        FallingCoin(coin.value, Modifier.align(Alignment.TopCenter).padding(top = 20.dp))
                    }
                    SpeechBubble(bubble, Modifier.align(Alignment.TopEnd).padding(end = 116.dp, top = 0.dp).widthIn(max = 210.dp))
                }
            }

            if (BuildConfig.AUTO_DETECT && pending.isNotEmpty()) {
                item(key = "review", span = StaggeredGridItemSpan.FullLine) {
                    Row(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { rotationZ = 1f }
                            .clip(RoundedCornerShape(22.dp))
                            .background(Vibe.Coral)
                            .border(1.5.dp, Vibe.Ink, RoundedCornerShape(22.dp))
                            .clickable(onClick = nav::review)
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .testTag("review_card"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            serifRich(if (pending.size == 1) "*1* payment spotted in your SMS" else "*${pending.size}* payments spotted in your SMS"),
                            fontFamily = SerifFamily, fontSize = 22.sp, color = Vibe.Cream, modifier = Modifier.weight(1f),
                        )
                        Text("Review ›", color = Vibe.Cream, fontWeight = FontWeight.Black)
                    }
                }
            }

            item(key = "ticker", span = StaggeredGridItemSpan.FullLine) {
                val catLine = stats.byCategory.take(6).map { (c, a) -> "${c.label} ${Money.formatWhole(a, currency)}" }
                val billLine = upcoming.map { "${it.name} ${Money.formatWhole(it.amountMinor, currency)} · ${Dates.dueLabel(it.nextDueDate)}" }
                if (catLine.isNotEmpty() || billLine.isNotEmpty()) {
                    Box(Modifier.fullBleed(28.dp).padding(vertical = 2.dp)) {
                        TickerBand(
                            catLine.ifEmpty { listOf("${Money.formatWhole(todaySpent, currency)} today") },
                            background = Vibe.Coral, content = Vibe.Cream, tilt = -3f,
                        )
                        if (billLine.isNotEmpty()) {
                            TickerBand(
                                listOf("Next up") + billLine, background = Vibe.Sun, content = Vibe.Ink, tilt = 2.5f,
                                modifier = Modifier.padding(top = 30.dp),
                            )
                        }
                    }
                }
            }

            item(key = "week", span = StaggeredGridItemSpan.FullLine) {
                WeekStrip(
                    transactions, currency, today,
                    dailyAllowance = limit?.let { it / today.lengthOfMonth() },
                    onOpen = { nav.editTransaction(it.id) },
                    modifier = Modifier.enterAnimation(enter, "week", 1),
                )
            }

            item(key = "month", span = StaggeredGridItemSpan.FullLine) { MonthSelector(month, vm::setMonth) }

            if (underLastMonth && LocalDate.now().dayOfMonth <= 10) {
                item(key = "celebrate", span = StaggeredGridItemSpan.FullLine) {
                    CelebrationCard(lastMonth, limit!! - lastStats.expense, currency, onClick = confetti::fire,
                        modifier = Modifier.enterAnimation(enter, "celebrate", 1).graphicsLayer { rotationZ = -1.5f })
                }
            }

            // Bento: budget ring + income / spent tiles
            item(key = "bento") {
                Row(Modifier.fillMaxWidth().height(196.dp).enterAnimation(enter, "bento", 1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BudgetRingTile(stats.expense, stats.income, limit, currency, Modifier.weight(1.05f).fillMaxHeight().tiltOnTouch()) {
                        nav.tab(TopLevel.BUDGETS)
                    }
                    // Two sticker tiles, slightly rotated and overlapping
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        GradientTile(
                            "Income", stats.income, currency, Icons.Filled.ArrowDownward, Vibe.Pink, Vibe.Ink,
                            Modifier.align(Alignment.TopCenter).height(108.dp).graphicsLayer { rotationZ = -3f }.tiltOnTouch(),
                            onClick = { vm.showHistory(TransactionType.INCOME); nav.tab(TopLevel.TRANSACTIONS) },
                        )
                        GradientTile(
                            "Spent", stats.expense, currency, Icons.Filled.ArrowUpward, Vibe.Cobalt, Vibe.OnDark,
                            Modifier.align(Alignment.BottomCenter).height(108.dp).zIndex(1f).graphicsLayer { rotationZ = 2.5f }.tiltOnTouch(),
                            onClick = { vm.showHistory(TransactionType.EXPENSE); nav.tab(TopLevel.TRANSACTIONS) },
                        )
                    }
                }
            }

            item(key = "stats") {
                Row(Modifier.fillMaxWidth().enterAnimation(enter, "stats", 2), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Filled.Today, Money.formatWhole(todaySpent, currency), "spent today", Modifier.weight(1f))
                    StatTile(Icons.Filled.Speed, Money.formatWhole(stats.averageDaily, currency), "avg per day", Modifier.weight(1f))
                    StatTile(Icons.AutoMirrored.Filled.ReceiptLong, stats.transactions.size.toString(), "entries", Modifier.weight(1f))
                }
            }

            item(key = "calendar") {
                SectionCard(Modifier.enterAnimation(enter, "calendar", 3), title = "Spending calendar") {
                    SpendCalendar(month, transactions, currency, today)
                }
            }

            if (stats.byCategory.isNotEmpty()) {
                item(key = "cats", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.enterAnimation(enter, "cats", 3)) {
                        SectionTitle("Top categories", "Reports") { nav.tab(TopLevel.REPORTS) }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            stats.byCategory.forEachIndexed { i, (cat, amount) ->
                                Column(
                                    Modifier.padding(vertical = 6.dp).graphicsLayer { rotationZ = if (i % 2 == 0) -2f else 2f }.width(96.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                                        .clickable { nav.tab(TopLevel.REPORTS) }
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    CategoryIcon(cat, 40.dp)
                                    Spacer(Modifier.height(8.dp))
                                    Text(cat.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(Money.formatWhole(amount, currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            if (upcoming.isNotEmpty()) {
                item(key = "bills", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.enterAnimation(enter, "bills", 4)) {
                        SectionTitle("Upcoming bills", "See all") { nav.tab(TopLevel.SUBSCRIPTIONS) }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            upcoming.forEach { s ->
                                val days = Dates.daysUntil(s.nextDueDate)
                                Column(
                                    Modifier.width(164.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(s.category.color.copy(alpha = 0.18f))
                                        .border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
                                        .clickable { nav.editSubscription(s.id) }
                                        .padding(14.dp),
                                ) {
                                    CategoryIcon(s.category, 36.dp)
                                    Spacer(Modifier.height(10.dp))
                                    Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(Money.format(s.amountMinor, currency), style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        Dates.dueLabel(s.nextDueDate),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (days <= 0) LocalMoneyColors.current.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    val src = remember { MutableInteractionSource() }
                                    FilledTonalButton(
                                        onClick = { vm.markPaid(s) },
                                        interactionSource = src,
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp).pressScale(src),
                                    ) { Text("Pay", style = MaterialTheme.typography.labelLarge) }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "recent") {
                SectionCard(
                    Modifier.enterAnimation(enter, "recent", 5),
                    title = "Recent",
                    action = "See all",
                    onAction = { nav.tab(TopLevel.TRANSACTIONS) },
                    contentPadding = PaddingValues(bottom = 8.dp),
                    glass = true,
                ) {
                    val recent = transactions.take(6)
                    if (recent.isEmpty()) {
                        Text(
                            "Nothing yet. Tap Add expense to log your first one.",
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    recent.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        TransactionItem(t, currency, onEdit = { nav.editTransaction(t.id) }, onDelete = { deleteTx(t) }, showDate = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(name: String, streakDays: Int, onStreak: () -> Unit, onSettings: () -> Unit) {
    val hour = LocalTime.now().hour
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Vibe.Sun).border(1.5.dp, Vibe.Ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.firstOrNull()?.uppercase() ?: "👋", color = Vibe.Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(greeting, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                name.ifBlank { "Money Tracker" },
                fontFamily = SerifFamily, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (streakDays > 0) StreakBadge(streakDays, onStreak)
        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings") }
    }
}

@Composable
private fun HeroCard(
    modifier: Modifier,
    mood: SpendMood?,
    net: Long,
    spent: Long,
    limit: Long?,
    month: YearMonth,
    currency: String,
    onAdd: () -> Unit,
    onIncome: () -> Unit,
    onBudget: () -> Unit,
) {
    val card by animateColorAsState(mood?.card ?: Vibe.Forest, tween(700), label = "hero")
    val onCard = Vibe.OnDark
    val left = limit?.let { it - spent }
    val daysLeft = if (month == YearMonth.now()) month.lengthOfMonth() - LocalDate.now().dayOfMonth + 1 else 0
    Box(
        modifier
            .fillMaxWidth()
            .tiltOnTouch(4f)
            .clip(RoundedCornerShape(32.dp))
            .background(card),
    ) {
        // The month name, printed huge and bleeding off the card
        Text(
            Dates.monthYear(month).substringBefore(' '),
            fontFamily = SerifFamily,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            fontSize = 150.sp,
            lineHeight = 150.sp,
            color = onCard.copy(alpha = 0.09f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.align(Alignment.BottomStart).wrapContentWidth(Alignment.Start, unbounded = true)
                .offset(x = (-14).dp, y = 52.dp),
        )
        Column(Modifier.padding(top = 16.dp, bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Sticker(mood?.word ?: "No budget", Vibe.Sun, Vibe.Ink, rotation = -6f)
                Spacer(Modifier.width(10.dp))
                if (daysLeft > 0) Text("$daysLeft days to go", style = MaterialTheme.typography.labelMedium, color = onCard.copy(alpha = 0.8f))
            }
            Spacer(Modifier.height(16.dp))
            OdometerText(
                Money.formatWhole(left?.let { abs(it) } ?: net, currency),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily, fontWeight = FontWeight.Black, fontSize = 54.sp,
                    letterSpacing = (-1).sp,
                ),
                color = onCard,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Text(
                serifRich(
                    when {
                        left == null -> "*balance* this month"
                        left >= 0 -> "*left* to spend"
                        else -> "*over* budget"
                    }
                ),
                fontFamily = SerifFamily, fontSize = 24.sp, color = onCard,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            if (limit != null) {
                Text(
                    "${Money.formatWhole(spent, currency)} spent of ${Money.compact(limit, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = onCard.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                MoodStrip(mood, onCard)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val addSrc = remember { MutableInteractionSource() }
                Button(
                    onClick = onAdd,
                    interactionSource = addSrc,
                    colors = ButtonDefaults.buttonColors(containerColor = Vibe.Cream, contentColor = Vibe.Ink),
                    border = BorderStroke(1.5.dp, Vibe.Ink),
                    modifier = Modifier.weight(1f).height(50.dp).pressScale(addSrc).testTag("add_expense"),
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add expense", fontWeight = FontWeight.Bold)
                }
                val secondSrc = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = if (limit != null) onIncome else onBudget,
                    interactionSource = secondSrc,
                    border = BorderStroke(1.5.dp, onCard.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = onCard),
                    modifier = Modifier.height(50.dp).pressScale(secondSrc),
                ) { Text(if (limit != null) "Income" else "Set budget") }
            }
        }
    }
}

@Composable
private fun BudgetRingTile(spent: Long, income: Long, limit: Long?, currency: String, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(
        modifier
            .pressScale(src, 0.97f)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
            .clickable(interactionSource = src, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val (progress, big, small) = if (limit != null) {
            Triple(spent.toFloat() / limit, Money.compact((limit - spent).coerceAtLeast(0), currency), if (spent <= limit) "left to spend" else "over budget")
        } else {
            val saved = if (income > 0) ((income - spent).toFloat() / income).coerceIn(0f, 1f) else 0f
            Triple(saved, "${(saved * 100).toInt()}%", "of income saved")
        }
        GlowRing(progress, size = 136.dp, thickness = 13.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(big, style = MaterialTheme.typography.titleLarge.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
                    fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 1)
                Text(small, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(if (limit != null) "Monthly budget" else "Savings", fontFamily = SerifFamily, fontSize = 18.sp)
    }
}

@Composable
private fun GradientTile(
    label: String,
    amount: Long,
    currency: String,
    icon: ImageVector,
    color: Color,
    content: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxWidth()
            .pressScale(src, 0.96f)
            .clip(RoundedCornerShape(24.dp))
            .background(color)
            .border(1.5.dp, Vibe.Ink, RoundedCornerShape(24.dp))
            .clickable(interactionSource = src, indication = androidx.compose.material3.ripple(),
                onClickLabel = "Show ${label.lowercase()} in History", onClick = onClick)
            .testTag("tile_${label.lowercase()}")
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontFamily = SerifFamily, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 20.sp,
                color = content, modifier = Modifier.weight(1f))
            Box(Modifier.size(26.dp).clip(CircleShape).border(1.5.dp, content, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = content, modifier = Modifier.size(15.dp))
            }
        }
        AnimatedMoneyText(amount, currency, MaterialTheme.typography.titleLarge.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
            color = content, fontWeight = FontWeight.Black, whole = true)
    }
}

@Composable
private fun SectionTitle(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontFamily = SerifFamily, fontSize = 22.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text("$action ›") }
    }
}

@Composable
private fun CelebrationCard(month: YearMonth, savedMinor: Long, currency: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Vibe.Sun)
            .border(1.5.dp, Vibe.Ink, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🎉", fontSize = 32.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(serifRich("You *nailed* ${Dates.monthYear(month).substringBefore(' ')}!"), fontFamily = SerifFamily, fontSize = 22.sp, color = Vibe.Ink)
            Text("Under budget by ${Money.formatWhole(savedMinor, currency)}.",
                style = MaterialTheme.typography.bodySmall, color = Vibe.Ink.copy(alpha = 0.8f))
        }
    }
}

/** Lets a child stretch past the grid's side padding to the screen edges. */
private fun Modifier.fullBleed(extra: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val px = extra.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + px * 2, maxWidth = constraints.maxWidth + px * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-px, 0) }
}
