package com.moneytracker.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.BudgetEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.BudgetProgress
import com.moneytracker.app.ui.components.CategoryIcon
import com.moneytracker.app.ui.components.EmptyState
import com.moneytracker.app.ui.components.LabeledValue
import com.moneytracker.app.ui.components.MonthSelector
import com.moneytracker.app.ui.components.SectionCard
import com.moneytracker.app.ui.components.ShareBar
import com.moneytracker.app.ui.components.AnimatedMoneyText
import com.moneytracker.app.ui.components.TransactionItem
import com.moneytracker.app.ui.components.enterAnimation
import com.moneytracker.app.ui.components.pressScale
import com.moneytracker.app.ui.components.rememberEnterTracker
import com.moneytracker.app.ui.transactions.rememberDeleteWithUndo
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.navigation.TopLevel
import com.moneytracker.app.ui.statsFor
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Dates
import com.moneytracker.app.util.Money
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator) {
    val all by vm.transactions.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val currency = settings.currencyCode
    val money = LocalMoneyColors.current

    val transactions = all ?: emptyList()
    val stats = remember(transactions, month) { transactions.statsFor(month) }
    val overall = budgets.firstOrNull { it.key == BudgetEntity.OVERALL }
    val upcoming = remember(subs) {
        subs.filter { it.active && Dates.daysUntil(it.nextDueDate) <= 14 }.sortedBy { it.nextDueDate }.take(4)
    }
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val enter = rememberEnterTracker()
    val deleteTx = rememberDeleteWithUndo(vm)
    val fabSource = remember { MutableInteractionSource() }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Money Tracker", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = nav::settings) { Icon(Icons.Filled.Settings, "Settings") }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                modifier = Modifier.testTag("fab").pressScale(fabSource),
                interactionSource = fabSource,
                onClick = { nav.addTransaction() },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add") },
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        if (all != null && transactions.isEmpty() && subs.isEmpty()) {
            Column(Modifier.padding(padding).fillMaxSize(), verticalArrangement = Arrangement.Center) {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = "Start tracking your money",
                    message = "Add your first expense or income with the Add button. Want to look around first? Load some sample data.",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { nav.addTransaction() }) { Text("Add expense") }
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
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                MonthSelector(month, vm::setMonth)
            }

            // Balance summary
            item(key = "balance") {
                Card(
                    modifier = Modifier.enterAnimation(enter, "balance", 0),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Balance this month", style = MaterialTheme.typography.labelLarge)
                        AnimatedMoneyText(
                            stats.net, currency,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row {
                            FlowStat(
                                Modifier.weight(1f), "Income", stats.income, currency,
                                Icons.Filled.ArrowDownward, money.income,
                            )
                            FlowStat(
                                Modifier.weight(1f), "Expenses", stats.expense, currency,
                                Icons.Filled.ArrowUpward, money.expense,
                            )
                        }
                    }
                }
            }

            // Budget
            item(key = "budget") {
                if (overall != null) {
                    SectionCard(Modifier.enterAnimation(enter, "budget", 1), title = "Monthly budget", action = "Manage", onAction = { nav.tab(TopLevel.BUDGETS) }) {
                        val remaining = overall.limitMinor - stats.expense
                        BudgetProgress(stats.expense, overall.limitMinor)
                        Spacer(Modifier.height(12.dp))
                        Row {
                            LabeledValue(
                                "Spent", "${Money.format(stats.expense, currency)} of ${Money.compact(overall.limitMinor, currency)}",
                                modifier = Modifier.weight(1f),
                            )
                            LabeledValue(
                                if (remaining >= 0) "Left" else "Over by",
                                Money.format(kotlin.math.abs(remaining), currency),
                                color = if (remaining >= 0) Color.Unspecified else money.expense,
                            )
                        }
                        if (month == YearMonth.now() && remaining > 0) {
                            val daysLeft = month.lengthOfMonth() - LocalDate.now().dayOfMonth + 1
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "You can spend about ${Money.formatWhole(remaining / daysLeft, currency)} a day for the rest of the month.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    SectionCard(Modifier.enterAnimation(enter, "budget", 1), title = "Monthly budget") {
                        Text(
                            "Set a monthly spending limit to see how much you can safely spend each day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = { nav.tab(TopLevel.BUDGETS) }) { Text("Set budget") }
                    }
                }
            }

            // Upcoming bills
            if (upcoming.isNotEmpty()) {
                item(key = "bills") {
                    SectionCard(
                        Modifier.enterAnimation(enter, "bills", 2),
                        title = "Upcoming bills",
                        action = "See all",
                        onAction = { nav.tab(TopLevel.SUBSCRIPTIONS) },
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        upcoming.forEach { s ->
                            val days = Dates.daysUntil(s.nextDueDate)
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryIcon(s.category, 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${Money.format(s.amountMinor, currency)} · ${Dates.dueLabel(s.nextDueDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (days <= 0) money.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { vm.markPaid(s) }) { Text("Pay") }
                            }
                        }
                    }
                }
            }

            // Top categories
            if (stats.byCategory.isNotEmpty()) {
                item(key = "top") {
                    SectionCard(Modifier.enterAnimation(enter, "top", 3), title = "Top spending", action = "Reports", onAction = { nav.tab(TopLevel.REPORTS) }) {
                        stats.byCategory.take(4).forEachIndexed { i, (cat, amount) ->
                            if (i > 0) Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CategoryIcon(cat, 32.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row {
                                        Text(cat.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Text(Money.format(amount, currency), style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    ShareBar(amount, stats.byCategory.first().second, cat.color)
                                }
                            }
                        }
                    }
                }
            }

            // Recent
            item(key = "recent") {
                SectionCard(
                    Modifier.enterAnimation(enter, "recent", 4),
                    title = "Recent transactions",
                    action = "See all",
                    onAction = { nav.tab(TopLevel.TRANSACTIONS) },
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    val recent = transactions.take(6)
                    if (recent.isEmpty()) {
                        Text(
                            "Nothing yet. Tap Add to log your first transaction.",
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    recent.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        TransactionItem(t, currency, onEdit = { nav.editTransaction(t.id) }, onDelete = { deleteTx(t) },
                            showDate = true)
                    }
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { nav.addTransaction(TransactionType.INCOME) }) { Text("Add income") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowStat(
    modifier: Modifier,
    label: String,
    amount: Long,
    currency: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium)
            AnimatedMoneyText(amount, currency, MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
