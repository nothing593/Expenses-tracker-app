package com.moneytracker.app.ui.subscriptions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.moneytracker.app.reminders.Reminders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytracker.app.data.AppSettings
import com.moneytracker.app.data.SubscriptionEntity
import com.moneytracker.app.ui.AppViewModel
import com.moneytracker.app.ui.components.CategoryIcon
import com.moneytracker.app.ui.components.ContentMaxWidth
import com.moneytracker.app.ui.components.EmptyState
import com.moneytracker.app.ui.components.LabeledMoney
import com.moneytracker.app.ui.components.serifRich
import com.moneytracker.app.ui.components.tiltOnTouch
import com.moneytracker.app.ui.components.TickerBand
import com.moneytracker.app.ui.theme.SerifFamily
import com.moneytracker.app.ui.theme.Vibe
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.moneytracker.app.ui.components.enterAnimation
import com.moneytracker.app.ui.components.pressScale
import com.moneytracker.app.ui.components.rememberEnterTracker
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed
import com.moneytracker.app.ui.navigation.LocalSnackbar
import com.moneytracker.app.ui.navigation.Navigator
import com.moneytracker.app.ui.navigation.tabScreenInsets
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Dates
import com.moneytracker.app.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(vm: AppViewModel, settings: AppSettings, nav: Navigator) {
    val subs by vm.subscriptions.collectAsStateWithLifecycle()
    val currency = settings.currencyCode
    val active = subs.filter { it.active }.sortedBy { it.nextDueDate }
    val paused = subs.filter { !it.active }
    val monthly = active.sumOf { it.cycle.monthlyEquivalent(it.amountMinor) }
    val yearly = active.sumOf { it.cycle.yearlyEquivalent(it.amountMinor) }

    val enter = rememberEnterTracker()
    val fabSource = remember { MutableInteractionSource() }

    // Ask for notification permission once there is something to remind about.
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(active.isNotEmpty(), settings.remindersEnabled) {
        if (active.isNotEmpty() && settings.remindersEnabled && !Reminders.canNotify(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        // Transparent screens don't get a text colour automatically; set it so text stays readable in dark mode.
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = tabScreenInsets(),
        topBar = { TopAppBar(
                    colors = com.moneytracker.app.ui.components.transparentBarColors(),title = { Text("Bills & subscriptions", fontWeight = FontWeight.SemiBold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                modifier = Modifier.testTag("fab").pressScale(fabSource),
                interactionSource = fabSource,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = nav::addSubscription,
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add bill") },
            )
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (subs.isEmpty()) {
                    item {
                        EmptyState(
                            Icons.Filled.Autorenew,
                            "No bills yet",
                            "Add rent, phone recharges, Netflix and other repeating payments. You'll get a reminder before each one is due.",
                            action = { FilledTonalButton(onClick = nav::addSubscription) { Text("Add your first bill") } },
                        )
                    }
                    return@LazyColumn
                }
                item(key = "summary") {
                    Card(
                        modifier = Modifier.enterAnimation(enter, "summary", 0).tiltOnTouch(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = Vibe.OnDark),
                    ) {
                        Column(Modifier.background(Vibe.Cobalt)) {
                        Text(
                            serifRich("Your *recurring* life"),
                            fontFamily = SerifFamily, fontSize = 26.sp,
                            modifier = Modifier.padding(start = 20.dp, top = 18.dp),
                        )
                        Row(Modifier.fillMaxWidth().padding(20.dp)) {
                            LabeledMoney("Per month", monthly, currency, modifier = Modifier.weight(1f), whole = true)
                            LabeledMoney("Per year", yearly, currency, modifier = Modifier.weight(1f), whole = true)
                            com.moneytracker.app.ui.components.LabeledValue("Active", active.size.toString())
                        }
                        }
                    }
                }
                if (active.isNotEmpty()) {
                    item(key = "ticker") {
                        TickerBand(
                            listOf("Next up") + active.take(5).map {
                                "${it.name} ${Money.formatWhole(it.amountMinor, currency)} · ${Dates.dueLabel(it.nextDueDate)}"
                            },
                            background = Vibe.Sun, content = Vibe.Ink, tilt = -2f,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
                itemsIndexed(active, key = { _, it -> it.id }) { i, s ->
                    SubscriptionCard(s, currency, Modifier.animateItem().enterAnimation(enter, s.id, i + 1), onClick = { nav.editSubscription(s.id) }, onPaid = { vm.markPaid(s) },
                        onToggle = { vm.toggleSubscription(s) }, onDelete = { vm.deleteSubscription(s) })
                }
                if (paused.isNotEmpty()) {
                    item(key = "paused") {
                        Text("Paused", style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                    }
                    items(paused, key = { it.id }) { s ->
                        SubscriptionCard(s, currency, Modifier.animateItem(), onClick = { nav.editSubscription(s.id) }, onPaid = null,
                            onToggle = { vm.toggleSubscription(s) }, onDelete = { vm.deleteSubscription(s) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionCard(
    s: SubscriptionEntity,
    currency: String,
    modifier: Modifier,
    onClick: () -> Unit,
    onPaid: (() -> Unit)?,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val money = LocalMoneyColors.current
    val days = Dates.daysUntil(s.nextDueDate)
    var menu by remember { mutableStateOf(false) }
    val cardSource = remember { MutableInteractionSource() }
    val paidSource = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        interactionSource = cardSource,
        modifier = modifier.fillMaxWidth().pressScale(cardSource, 0.97f).alpha(if (s.active) 1f else 0.6f),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(s.category)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${Money.format(s.amountMinor, currency)} · ${s.cycle.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (s.active) {
                    Text(
                        Dates.dueLabel(s.nextDueDate),
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            days < 0 -> money.expense
                            days <= s.remindDaysBefore -> money.warning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (onPaid != null) {
                FilledTonalButton(onClick = onPaid, interactionSource = paidSource, modifier = Modifier.pressScale(paidSource)) {
                    Text("Paid")
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More options") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onClick() })
                    DropdownMenuItem(text = { Text(if (s.active) "Pause" else "Resume") }, onClick = { menu = false; onToggle() })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
