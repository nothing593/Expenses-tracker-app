package com.moneytracker.app.ui.subscriptions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.BillingCycle
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.SubscriptionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.CategoryPicker
import com.moneytracker.app.ui.components.ContentMaxWidth
import com.moneytracker.app.ui.components.pressScale
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.moneytracker.app.ui.components.DateField
import com.moneytracker.app.ui.components.FieldLabel
import com.moneytracker.app.ui.components.PaymentPicker
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.util.Money
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionEditScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator, id: Long?) {
    var loaded by rememberSaveable { mutableStateOf(id == null) }
    var existing by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.SUBSCRIPTIONS) }
    var cycle by rememberSaveable { mutableStateOf(BillingCycle.MONTHLY) }
    var due by rememberSaveable { mutableStateOf(LocalDate.now().plusMonths(1)) }
    var remind by rememberSaveable { mutableStateOf(1) }
    var payment by rememberSaveable { mutableStateOf(PaymentMethod.UPI) }
    var active by rememberSaveable { mutableStateOf(true) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id == null) return@LaunchedEffect
        val s = vm.subscription(id) ?: run { nav.back(); return@LaunchedEffect }
        existing = s
        if (!loaded) {
            name = s.name; amount = Money.toInput(s.amountMinor); category = s.category; cycle = s.cycle
            due = s.nextDueDate; remind = s.remindDaysBefore; payment = s.paymentMethod; active = s.active
            loaded = true
        }
    }

    fun save() {
        showErrors = true
        val minor = Money.parse(amount) ?: return
        if (name.isBlank()) return
        val base = existing ?: SubscriptionEntity(name = name.trim(), amountMinor = minor, nextDueDate = due)
        vm.saveSubscription(
            base.copy(
                name = name.trim(), amountMinor = minor, category = category, cycle = cycle, nextDueDate = due,
                billingDay = due.dayOfMonth, remindDaysBefore = remind, paymentMethod = payment, active = active,
            )
        )
        nav.back()
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // Transparent screens don't get a text colour automatically; set it so text stays readable in dark mode.
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                    colors = com.moneytracker.app.ui.components.transparentBarColors(),
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.Filled.Close, "Close") } },
                title = { Text(if (id == null) "Add bill" else "Edit bill", fontWeight = FontWeight.SemiBold) },
                actions = {
                    if (id != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Box(
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val saveSource = remember { MutableInteractionSource() }
                    Button(
                        onClick = ::save,
                        enabled = loaded,
                        interactionSource = saveSource,
                        modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().height(52.dp).pressScale(saveSource),
                    ) {
                        Text("Save", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
    ) { padding ->
        if (!loaded) return@Scaffold
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Netflix, Rent, Airtel") },
                    singleLine = true,
                    isError = showErrors && name.isBlank(),
                    supportingText = if (showErrors && name.isBlank()) ({ Text("Enter a name") }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                val amountBad = showErrors && Money.parse(amount) == null
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> if (v.length <= 15) amount = v.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text("Amount") },
                    prefix = { Text(Money.symbol(settings.currencyCode) + " ") },
                    singleLine = true,
                    isError = amountBad,
                    supportingText = if (amountBad) ({ Text("Enter a valid amount") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )

                FieldLabel("Repeats")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BillingCycle.entries.forEach { c ->
                        FilterChip(cycle == c, { cycle = c }, { Text(c.label) })
                    }
                }

                FieldLabel("Next due date")
                DateField(due, { due = it }, showShortcuts = false)

                FieldLabel("Remind me")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "On the day", 1 to "1 day before", 3 to "3 days before", 7 to "1 week before").forEach { (d, label) ->
                        FilterChip(remind == d, { remind = d }, { Text(label) })
                    }
                }

                FieldLabel("Category")
                CategoryPicker(Category.forType(TransactionType.EXPENSE), category) { category = it }

                FieldLabel("Paid with")
                PaymentPicker(payment) { payment = it }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Active", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(active, { active = it })
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete bill?") },
            text = { Text("Past payments stay in your transactions.") },
            confirmButton = {
                TextButton(onClick = {
                    existing?.let(vm::deleteSubscription)
                    confirmDelete = false
                    nav.back()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
