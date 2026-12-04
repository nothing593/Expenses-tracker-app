package com.moneytracker.app.ui.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.BudgetEntity
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.BudgetProgress
import com.moneytracker.app.ui.components.GlowRing
import com.moneytracker.app.ui.components.AnimatedMoneyText
import com.moneytracker.app.ui.components.enterAnimation
import com.moneytracker.app.ui.components.pressScale
import com.moneytracker.app.ui.components.rememberEnterTracker
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.moneytracker.app.ui.components.CategoryIcon
import com.moneytracker.app.ui.components.CategoryPicker
import com.moneytracker.app.ui.components.FieldLabel
import com.moneytracker.app.ui.components.LabeledValue
import com.moneytracker.app.ui.components.MonthSelector
import com.moneytracker.app.ui.components.SectionCard
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.navigation.tabScreenInsets
import com.moneytracker.app.ui.statsFor
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Money
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private sealed interface BudgetEdit {
    data object Overall : BudgetEdit
    data class ForCategory(val category: Category?) : BudgetEdit
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(vm: AppViewModel, settings: AppSettings, @Suppress("UNUSED_PARAMETER") nav: Navigator) {
    val all by vm.transactions.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val currency = settings.currencyCode
    val money = LocalMoneyColors.current
    val stats = remember(all, month) { (all ?: emptyList()).statsFor(month) }
    val overall = budgets.firstOrNull { it.key == BudgetEntity.OVERALL }
    val categoryBudgets = budgets.mapNotNull { b -> b.category?.let { it to b.limitMinor } }
        .sortedByDescending { (c, limit) -> stats.spentIn(c).toDouble() / limit }
    var editing by remember { mutableStateOf<BudgetEdit?>(null) }
    val enter = rememberEnterTracker()
    val fabSource = remember { MutableInteractionSource() }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // Transparent screens don't get a text colour automatically; set it so text stays readable in dark mode.
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = tabScreenInsets(),
        topBar = { TopAppBar(
                    colors = com.moneytracker.app.ui.components.transparentBarColors(),title = { Text("Budgets", fontWeight = FontWeight.SemiBold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                modifier = Modifier.testTag("fab").pressScale(fabSource),
                interactionSource = fabSource,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { editing = BudgetEdit.ForCategory(null) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Category budget") },
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(340.dp),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 88.dp,
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine) { MonthSelector(month, vm::setMonth) }

            item(key = "overall", span = StaggeredGridItemSpan.FullLine) {
                SectionCard(
                    Modifier.enterAnimation(enter, "overall", 0),
                    title = "Monthly budget",
                    action = if (overall != null) "Edit" else null,
                    onAction = { editing = BudgetEdit.Overall },
                ) {
                    if (overall == null) {
                        Text(
                            "Set one overall spending limit for each month. Spending is tracked against it automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = { editing = BudgetEdit.Overall }) { Text("Set monthly budget") }
                    } else {
                        val remaining = overall.limitMinor - stats.expense
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlowRing(stats.expense.toFloat() / overall.limitMinor, size = 112.dp, thickness = 11.dp) {
                                Text("${(stats.expense * 100 / overall.limitMinor).coerceAtMost(999)}%",
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(16.dp))
                            Column {
                                AnimatedMoneyText(
                                    stats.expense, currency,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
                                    fontWeight = FontWeight.Bold,
                                )
                                Text("spent of ${Money.format(overall.limitMinor, currency)}",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row {
                            LabeledValue(
                                if (remaining >= 0) "Remaining" else "Over budget",
                                Money.format(abs(remaining), currency),
                                color = if (remaining >= 0) money.income else money.expense,
                                modifier = Modifier.weight(1f),
                            )
                            if (month == YearMonth.now()) {
                                val daysLeft = month.lengthOfMonth() - LocalDate.now().dayOfMonth + 1
                                LabeledValue(
                                    "Per day ($daysLeft days left)",
                                    Money.formatWhole((remaining / daysLeft).coerceAtLeast(0), currency),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (month == YearMonth.now() && stats.daysElapsed > 0) {
                            val projected = stats.expense * month.lengthOfMonth() / stats.daysElapsed
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "At this pace you'll spend about ${Money.formatWhole(projected, currency)} this month" +
                                    if (projected > overall.limitMinor) ", which is over your budget." else ".",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (projected > overall.limitMinor) money.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (categoryBudgets.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        "Add category budgets to cap spending on things like food or shopping.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            } else {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text("Category budgets", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                }
            }

            categoryBudgets.forEachIndexed { i, (category, limit) ->
                item(key = category.name) {
                    val spent = stats.spentIn(category)
                    val left = limit - spent
                    SectionCard(
                        Modifier.animateItem().enterAnimation(enter, category.name, i + 1),
                        onClick = { editing = BudgetEdit.ForCategory(category) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryIcon(category)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(category.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${Money.format(spent, currency)} of ${Money.format(limit, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Money.format(abs(left), currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (left >= 0) Color.Unspecified else money.expense,
                                )
                                Text(if (left >= 0) "left" else "over", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { editing = BudgetEdit.ForCategory(category) }) {
                                Icon(Icons.Filled.Edit, "Edit ${category.label} budget")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        BudgetProgress(spent, limit)
                    }
                }
            }
        }
    }

    when (val e = editing) {
        null -> {}
        BudgetEdit.Overall -> BudgetDialog(
            title = "Monthly budget",
            currency = currency,
            initial = overall?.limitMinor,
            categories = null,
            initialCategory = null,
            onDismiss = { editing = null },
            onSave = { _, amount -> vm.setBudget(BudgetEntity.OVERALL, amount); editing = null },
            onRemove = overall?.let { { vm.removeBudget(BudgetEntity.OVERALL); editing = null } },
        )
        is BudgetEdit.ForCategory -> {
            val existing = e.category?.let { c -> categoryBudgets.firstOrNull { it.first == c }?.second }
            val used = categoryBudgets.map { it.first }.toSet()
            BudgetDialog(
                title = if (e.category == null) "New category budget" else "${e.category.label} budget",
                currency = currency,
                initial = existing,
                categories = if (e.category == null) Category.forType(TransactionType.EXPENSE).filter { it !in used } else null,
                initialCategory = e.category,
                onDismiss = { editing = null },
                onSave = { cat, amount -> cat?.let { vm.setBudget(it.name, amount) }; editing = null },
                onRemove = e.category?.let { c -> { vm.removeBudget(c.name); editing = null } },
            )
        }
    }
}

@Composable
private fun BudgetDialog(
    title: String,
    currency: String,
    initial: Long?,
    categories: List<Category>?,
    initialCategory: Category?,
    onDismiss: () -> Unit,
    onSave: (Category?, Long) -> Unit,
    onRemove: (() -> Unit)?,
) {
    var text by rememberSaveable { mutableStateOf(initial?.let(Money::toInput) ?: "") }
    var category by rememberSaveable { mutableStateOf(initialCategory ?: categories?.firstOrNull()) }
    var error by rememberSaveable { mutableStateOf(false) }
    val needsCategory = categories != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                if (needsCategory && categories.isNullOrEmpty()) {
                    Text("Every category already has a budget.")
                    return@Column
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> if (v.length <= 15) text = v.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text("Limit per month") },
                    prefix = { Text(Money.symbol(currency) + " ") },
                    singleLine = true,
                    isError = error,
                    supportingText = if (error) ({ Text("Enter a valid amount") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (categories != null) {
                    Spacer(Modifier.height(12.dp))
                    FieldLabel("Category")
                    Spacer(Modifier.height(8.dp))
                    CategoryPicker(categories, category ?: categories.first()) { category = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !(needsCategory && categories.isNullOrEmpty()),
                onClick = {
                    val amount = Money.parse(text)
                    if (amount == null) error = true else onSave(category, amount)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
