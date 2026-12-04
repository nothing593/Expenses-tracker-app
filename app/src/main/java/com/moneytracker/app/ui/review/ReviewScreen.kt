package com.moneytracker.app.ui.review

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.Category
import com.moneytracker.app.data.PendingPayment
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.CategoryIcon
import com.moneytracker.app.ui.components.ContentMaxWidth
import com.moneytracker.app.ui.components.EmptyState
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Money
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val whenFormat = DateTimeFormatter.ofPattern("d MMM, h:mm a")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator) {
    val pending by vm.pending.collectAsStateWithLifecycle()
    // Category changes made here before tapping Add
    val chosen = remember { mutableStateMapOf<Long, Category>() }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // Transparent screens don't get a text colour automatically; set it so text stays readable in dark mode.
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                    colors = com.moneytracker.app.ui.components.transparentBarColors(),
                navigationIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("To review") },
                actions = {
                    if (pending.size > 1) TextButton(onClick = vm::ignoreAllDetected) { Text("Ignore all") }
                },
            )
        },
        bottomBar = {
            if (pending.size > 1) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = {
                            // Apply any category changes first, then add the rest as they are.
                            chosen.forEach { (id, c) -> pending.firstOrNull { it.id == id }?.let { vm.confirmDetected(id, it.toTransaction(c)) } }
                            vm.confirmAllDetected()
                        },
                        modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().height(52.dp),
                    ) { Text("Add all ${pending.size}", fontWeight = FontWeight.Bold) }
                }
            }
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            if (pending.isEmpty()) {
                EmptyState(
                    Icons.Filled.Inbox,
                    "All caught up",
                    if (settings.smsDetection) "New bank payments show up here." else "Turn on payment detection in Settings.",
                )
                return@Box
            }
            LazyColumn(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(pending, key = { it.id }) { p ->
                    val category = chosen[p.id] ?: p.category
                    PendingCard(
                        p, category, settings.currencyCode,
                        onCategory = { chosen[p.id] = it },
                        onAdd = { vm.confirmDetected(p.id, p.toTransaction(category)) },
                        onIgnore = { vm.ignoreDetected(p.id) },
                        onEdit = { if (!p.isAutoPay) nav.reviewEdit(p.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

private fun PendingPayment.toTransaction(category: Category) = TransactionEntity(
    type = type,
    amountMinor = amountMinor,
    category = category,
    note = merchant,
    date = Instant.ofEpochMilli(receivedAt).atZone(ZoneId.systemDefault()).toLocalDate(),
    paymentMethod = method,
)

@Composable
private fun PendingCard(
    p: PendingPayment,
    category: Category,
    currency: String,
    onCategory: (Category) -> Unit,
    onAdd: () -> Unit,
    onIgnore: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier,
) {
    val money = LocalMoneyColors.current
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .clickable(onClick = onEdit)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(category, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.merchant, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        if (p.isAutoPay) append("UPI AutoPay · ").append((p.cycle ?: com.moneytracker.app.data.BillingCycle.MONTHLY).label).append(" · ")
                        append(Instant.ofEpochMilli(p.receivedAt).atZone(ZoneId.systemDefault()).format(whenFormat))
                        if (!p.isAutoPay) append(" · ").append(p.method.label)
                        p.account?.let { append(" ••").append(it) }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                Money.format(if (p.type == TransactionType.INCOME) p.amountMinor else -p.amountMinor, currency, signed = true),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = if (p.type == TransactionType.INCOME) money.income else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { menu = true }) {
                    Text(category.label)
                    Icon(Icons.Filled.ArrowDropDown, "Change category", Modifier.size(20.dp))
                }
                DropdownMenu(menu, { menu = false }) {
                    Category.forType(p.type).forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.label) },
                            leadingIcon = { Icon(c.icon, null, tint = c.color) },
                            onClick = { onCategory(c); menu = false },
                        )
                    }
                }
            }
            OutlinedButton(onClick = onIgnore) { Text("Ignore") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onAdd) { Text(if (p.isAutoPay) "Add to Bills" else "Add", fontWeight = FontWeight.Bold) }
        }
    }
}
