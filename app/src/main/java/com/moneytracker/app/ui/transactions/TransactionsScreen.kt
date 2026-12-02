package com.moneytracker.app.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.ContentMaxWidth
import com.moneytracker.app.ui.components.EmptyState
import com.moneytracker.app.ui.components.MonthSelector
import com.moneytracker.app.ui.components.TransactionRow
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Dates
import com.moneytracker.app.util.Money
import kotlinx.coroutines.launch
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator) {
    val all by vm.transactions.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val currency = settings.currencyCode
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val money = LocalMoneyColors.current

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf<TransactionType?>(null) }
    var categoryFilter by rememberSaveable { mutableStateOf<Category?>(null) }
    var categoryMenu by remember { mutableStateOf(false) }

    val filtered = remember(all, month, query, typeFilter, categoryFilter) {
        val q = query.trim()
        (all ?: emptyList()).filter { t ->
            // While searching, look across all months.
            (q.isNotEmpty() || YearMonth.from(t.date) == month) &&
                (typeFilter == null || t.type == typeFilter) &&
                (categoryFilter == null || t.category == categoryFilter) &&
                (q.isEmpty() || t.note.contains(q, true) || t.category.label.contains(q, true) ||
                    Money.toInput(t.amountMinor).contains(q))
        }
    }
    val grouped = remember(filtered) { filtered.groupBy { it.date } }
    val spent = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
    val earned = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }

    fun delete(t: TransactionEntity) {
        vm.deleteTransaction(t)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar("Transaction deleted", "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.restoreTransaction(t)
        }
    }

    Scaffold(
        topBar = {
            if (searching) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { searching = false; query = "" }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search")
                        }
                    },
                    title = {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search notes, categories, amounts") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    },
                    actions = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text("Transactions", fontWeight = FontWeight.SemiBold) },
                    actions = { IconButton(onClick = { searching = true }) { Icon(Icons.Filled.Search, "Search") } },
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.addTransaction() }, modifier = Modifier.testTag("fab")) { Icon(Icons.Filled.Add, "Add transaction") }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 88.dp),
            ) {
                if (query.isBlank()) item(key = "month") { MonthSelector(month, vm::setMonth, Modifier.padding(horizontal = 8.dp)) }
                item(key = "filters") {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(typeFilter == null, { typeFilter = null; categoryFilter = null }, { Text("All") })
                        FilterChip(typeFilter == TransactionType.EXPENSE, {
                            typeFilter = TransactionType.EXPENSE
                            if (categoryFilter?.type == TransactionType.INCOME) categoryFilter = null
                        }, { Text("Expenses") })
                        FilterChip(typeFilter == TransactionType.INCOME, {
                            typeFilter = TransactionType.INCOME
                            if (categoryFilter?.type == TransactionType.EXPENSE) categoryFilter = null
                        }, { Text("Income") })
                        Box {
                            FilterChip(
                                selected = categoryFilter != null,
                                onClick = { categoryMenu = true },
                                label = { Text(categoryFilter?.label ?: "Category") },
                                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
                            )
                            DropdownMenu(categoryMenu, { categoryMenu = false }) {
                                DropdownMenuItem(text = { Text("All categories") }, onClick = { categoryFilter = null; categoryMenu = false })
                                val cats = typeFilter?.let { Category.forType(it) } ?: Category.entries
                                cats.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c.label) },
                                        leadingIcon = { Icon(c.icon, null, tint = c.color) },
                                        onClick = { categoryFilter = c; categoryMenu = false },
                                    )
                                }
                            }
                        }
                    }
                }
                if (filtered.isNotEmpty()) {
                    item(key = "totals") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("Spent ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Money.format(spent, currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = money.expense)
                            Text("   Earned ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Money.format(earned, currency), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = money.income)
                        }
                    }
                }
                if (all != null && filtered.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            icon = Icons.Filled.SearchOff,
                            title = if (query.isNotBlank()) "No matches" else "No transactions",
                            message = if (query.isNotBlank()) "Try a different search term."
                            else "Nothing recorded for ${Dates.monthYear(month)} with these filters.",
                        )
                    }
                }
                grouped.forEach { (date, list) ->
                    item(key = "h$date") {
                        val dayExpense = list.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(Dates.relativeDay(date), style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            if (dayExpense > 0) Text(Money.format(-dayExpense, currency), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(list, key = { it.id }) { t ->
                        SwipeToDelete(onDelete = { delete(t) }) {
                            TransactionRow(t, currency, onClick = { nav.editTransaction(t.id) })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
        },
        positionalThreshold = { it * 0.4f },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, "Delete", tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}
