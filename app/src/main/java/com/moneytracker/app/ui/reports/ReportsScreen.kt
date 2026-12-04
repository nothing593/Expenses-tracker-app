package com.moneytracker.app.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.BarChart
import com.moneytracker.app.ui.components.ChartSlice
import com.moneytracker.app.ui.components.DonutChart
import com.moneytracker.app.ui.components.EmptyState
import com.moneytracker.app.ui.components.LabeledValue
import com.moneytracker.app.ui.components.LabeledMoney
import com.moneytracker.app.ui.components.enterAnimation
import com.moneytracker.app.ui.components.rememberEnterTracker
import com.moneytracker.app.ui.components.MonthSelector
import com.moneytracker.app.ui.components.SectionCard
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.navigation.tabScreenInsets
import com.moneytracker.app.ui.statsFor
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Dates
import com.moneytracker.app.util.Money
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(vm: AppViewModel, settings: AppSettings, @Suppress("UNUSED_PARAMETER") nav: Navigator) {
    val all by vm.transactions.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val currency = settings.currencyCode
    val money = LocalMoneyColors.current
    val transactions = all ?: emptyList()

    val stats = remember(transactions, month) { transactions.statsFor(month) }
    val previous = remember(transactions, month) { transactions.statsFor(month.minusMonths(1)) }
    // For the month in progress, compare with the same days of last month so early-month numbers aren't misleading.
    val partial = month == java.time.YearMonth.now()
    val prevComparable = if (partial) {
        previous.dailyExpense.take(stats.daysElapsed).sum()
    } else previous.expense
    val trend = remember(transactions, month) { (5 downTo 0).map { transactions.statsFor(month.minusMonths(it.toLong())) } }
    var selectedDay by remember(month) { mutableStateOf<Int?>(null) }
    var selectedMonth by remember(month) { mutableStateOf<Int?>(null) }
    val enter = rememberEnterTracker()

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // Transparent screens don't get a text colour automatically; set it so text stays readable in dark mode.
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = tabScreenInsets(),
        topBar = { TopAppBar(
                    colors = com.moneytracker.app.ui.components.transparentBarColors(),title = { Text("Reports", fontWeight = FontWeight.SemiBold) }) },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(340.dp),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine) { MonthSelector(month, vm::setMonth) }

            item(key = "overview") {
                SectionCard(Modifier.enterAnimation(enter, "overview", 0), title = "Overview") {
                    Row {
                        LabeledMoney("Spent", stats.expense, currency, modifier = Modifier.weight(1f))
                        LabeledMoney("Earned", stats.income, currency, color = money.income, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row {
                        LabeledMoney("Avg. per day", stats.averageDaily, currency, modifier = Modifier.weight(1f), whole = true)
                        val rate = if (stats.income > 0) (stats.net * 100 / stats.income) else null
                        LabeledValue(
                            "Saved",
                            rate?.let { "$it%" } ?: "—",
                            color = when {
                                rate == null -> Color.Unspecified
                                rate >= 0 -> money.income
                                else -> money.expense
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (prevComparable > 0) {
                        Spacer(Modifier.height(12.dp))
                        val diff = stats.expense - prevComparable
                        val pct = abs(diff * 100 / prevComparable)
                        val than = if (partial) "the same days of ${Dates.shortMonth(previous.month)}" else Dates.shortMonth(previous.month)
                        Text(
                            if (diff > 0) "You spent $pct% more than $than (${Money.format(diff, currency)} more)."
                            else if (diff < 0) "You spent $pct% less than $than (${Money.format(-diff, currency)} less)."
                            else "Same spending as $than.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (diff > 0) money.expense else money.income,
                        )
                    }
                }
            }

            if (stats.expense == 0L) {
                item(key = "empty") {
                    SectionCard(Modifier.enterAnimation(enter, "empty", 1)) {
                        EmptyState(Icons.Filled.PieChart, "No expenses this month",
                            "Charts appear here once you add expenses for ${Dates.monthYear(month)}.")
                    }
                }
            } else {
                item(key = "donut") {
                    SectionCard(Modifier.enterAnimation(enter, "donut", 1), title = "Where your money went") {
                        val top = stats.byCategory.take(6)
                        val rest = stats.byCategory.drop(6).sumOf { it.second }
                        val slices = top.map { ChartSlice(it.first.label, it.second, it.first.color) } +
                            if (rest > 0) listOf(ChartSlice("Others", rest, MaterialTheme.colorScheme.outline)) else emptyList()
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DonutChart(slices, "Total spent", Money.compact(stats.expense, currency))
                        }
                        Spacer(Modifier.height(16.dp))
                        slices.forEach { s ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(s.color))
                                Spacer(Modifier.width(10.dp))
                                Text(s.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text("${s.value * 100 / stats.expense}%", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(12.dp))
                                Text(Money.format(s.value, currency), style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                item(key = "daily") {
                    SectionCard(Modifier.enterAnimation(enter, "daily", 2), title = "Daily spending") {
                        val day = selectedDay
                        Text(
                            if (day != null) "${day + 1} ${Dates.shortMonth(month)}: ${Money.format(stats.dailyExpense[day], currency)}"
                            else "Tap a bar to see that day",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (day != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        val len = stats.dailyExpense.size
                        BarChart(
                            values = stats.dailyExpense,
                            selectedIndex = day,
                            onSelect = { selectedDay = it },
                            labelFor = { i -> if (i == 0 || (i + 1) % 5 == 0 && i + 1 < len - 1 || i == len - 1) "${i + 1}" else null },
                        )
                    }
                }
            }

            item(key = "trend") {
                SectionCard(Modifier.enterAnimation(enter, "trend", 3), title = "Last 6 months") {
                    val sel = selectedMonth
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Legend(money.income, "Income")
                        Spacer(Modifier.width(16.dp))
                        Legend(money.expense, "Expenses")
                    }
                    Spacer(Modifier.height(8.dp))
                    if (sel != null) {
                        val m = trend[sel]
                        Text(
                            "${Dates.monthYear(m.month)}: earned ${Money.format(m.income, currency)}, spent ${Money.format(m.expense, currency)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    BarChart(
                        values = trend.map { it.income },
                        secondaryValues = trend.map { it.expense },
                        barColor = money.income,
                        secondaryColor = money.expense,
                        selectedIndex = sel,
                        onSelect = { selectedMonth = it },
                        labelFor = { Dates.shortMonth(trend[it].month) },
                    )
                }
            }

            if (stats.expense > 0) {
                item(key = "methods") {
                    SectionCard(Modifier.enterAnimation(enter, "methods", 4), title = "By payment method") {
                        val byMethod = stats.transactions.filter { it.type == TransactionType.EXPENSE }
                            .groupBy { it.paymentMethod }
                            .map { (m, l) -> m to l.sumOf { it.amountMinor } }
                            .sortedByDescending { it.second }
                        byMethod.forEach { (m, amount) ->
                            Column(Modifier.padding(vertical = 6.dp)) {
                                Row {
                                    Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Text(Money.format(amount, currency), style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium)
                                }
                                Spacer(Modifier.height(4.dp))
                                com.moneytracker.app.ui.components.ShareBar(amount, stats.expense)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
