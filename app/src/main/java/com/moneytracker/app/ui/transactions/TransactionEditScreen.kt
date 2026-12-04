package com.moneytracker.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PaymentMethod
import com.moneytracker.app.data.TransactionEntity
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditScreen(
    vm: AppViewModel,
    settings: AppSettings,
    nav: Navigator,
    id: Long?,
    initialType: TransactionType,
    pendingId: Long? = null,
) {
    var loaded by rememberSaveable { mutableStateOf(id == null && pendingId == null) }
    var existing by remember { mutableStateOf<TransactionEntity?>(null) }
    var type by rememberSaveable { mutableStateOf(initialType) }
    var amount by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.default(initialType)) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var payment by rememberSaveable { mutableStateOf(PaymentMethod.UPI) }
    var note by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Opened from a detected bank payment: start with what the SMS told us.
    LaunchedEffect(pendingId) {
        if (pendingId == null || loaded) return@LaunchedEffect
        val p = vm.pendingPayment(pendingId) ?: run { nav.back(); return@LaunchedEffect }
        type = p.type; amount = Money.toInput(p.amountMinor); category = p.category; note = p.merchant
        payment = p.method
        date = java.time.Instant.ofEpochMilli(p.receivedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        loaded = true
    }

    LaunchedEffect(id) {
        if (id == null) return@LaunchedEffect
        val t = vm.transaction(id) ?: run { nav.back(); return@LaunchedEffect }
        existing = t
        if (!loaded) {
            type = t.type; amount = Money.toInput(t.amountMinor); category = t.category
            date = t.date; payment = t.paymentMethod; note = t.note
            loaded = true
        }
    }

    val parsed = Money.parse(amount)
    val amountError = when {
        !showError -> null
        amount.isBlank() -> "Enter an amount"
        parsed == null -> "Enter a valid amount (max 2 decimals)"
        else -> null
    }

    fun save() {
        showError = true
        val minor = Money.parse(amount) ?: return
        val base = existing ?: TransactionEntity(type = type, amountMinor = minor, category = category, date = date)
        val result = base.copy(type = type, amountMinor = minor, category = category, date = date, paymentMethod = payment,
            note = note.trim())
        if (pendingId != null) vm.confirmDetected(pendingId, result) else vm.saveTransaction(result)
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
                title = {
                    Text(
                        when {
                            pendingId != null -> "Add detected payment"
                            id != null -> "Edit transaction"
                            type == TransactionType.EXPENSE -> "Add expense"
                            else -> "Add income"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                },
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
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    TransactionType.entries.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = type == t,
                            onClick = {
                                if (type != t) {
                                    type = t
                                    if (category.type != t) category = Category.default(t)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(i, TransactionType.entries.size),
                        ) { Text(if (t == TransactionType.EXPENSE) "Expense" else "Income") }
                    }
                }

                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { if (id == null) focus.requestFocus() }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> if (v.length <= 15) amount = v.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text("Amount") },
                    prefix = { Text(Money.symbol(settings.currencyCode) + " ") },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    singleLine = true,
                    isError = amountError != null,
                    supportingText = amountError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 120) note = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text(if (type == TransactionType.EXPENSE) "e.g. Lunch with team" else "e.g. December salary") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth(),
                )

                FieldLabel("Category")
                CategoryPicker(Category.forType(type), category) { category = it }

                FieldLabel("Date")
                DateField(date, { date = it })

                FieldLabel("Paid with")
                PaymentPicker(payment) { payment = it }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete transaction?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    existing?.let(vm::deleteTransaction)
                    confirmDelete = false
                    nav.back()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
