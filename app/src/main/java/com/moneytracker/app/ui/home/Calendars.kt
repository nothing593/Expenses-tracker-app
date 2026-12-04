package com.moneytracker.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.data.TransactionEntity
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.ui.components.TransactionRow
import com.moneytracker.app.ui.theme.SerifFamily
import com.moneytracker.app.ui.theme.Vibe
import com.moneytracker.app.util.Dates
import com.moneytracker.app.util.Money
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private fun spendByDay(transactions: List<TransactionEntity>): Map<LocalDate, Long> =
    transactions.filter { it.type == TransactionType.EXPENSE }
        .groupBy { it.date }
        .mapValues { (_, l) -> l.sumOf { it.amountMinor } }

/** How strongly to colour a day: 0 for nothing spent, up to 1 for the busiest day. */
private fun heat(amount: Long, max: Long): Float =
    if (amount <= 0 || max <= 0) 0f else (0.25f + 0.75f * (amount.toFloat() / max)).coerceIn(0f, 1f)

private val ink @Composable get() = MaterialTheme.colorScheme.onSurface

/** Monday to Sunday of the current week. Tap a day to see what you spent on it. */
@Composable
fun WeekStrip(
    transactions: List<TransactionEntity>,
    currency: String,
    today: LocalDate,
    dailyAllowance: Long?,
    onOpen: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = today.with(DayOfWeek.MONDAY)
    val days = (0..6).map { start.plusDays(it.toLong()) }
    val byDay = remember(transactions) { spendByDay(transactions) }
    val max = maxOf(days.maxOf { byDay[it] ?: 0L }, dailyAllowance ?: 0L)
    val weekTotal = days.sumOf { byDay[it] ?: 0L }
    var selected by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
            Text("This week", fontFamily = SerifFamily, fontSize = 22.sp, modifier = Modifier.weight(1f))
            Text(Money.formatWhole(weekTotal, currency), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { d ->
                val spent = byDay[d] ?: 0L
                val future = d.isAfter(today)
                val isSel = d == selected
                val over = dailyAllowance != null && spent > dailyAllowance
                val fill by animateColorAsState(
                    when {
                        isSel -> Vibe.Ink
                        spent > 0 -> (if (over) Vibe.Clay else Vibe.Coral).copy(alpha = heat(spent, max))
                        else -> Color.Transparent
                    },
                    tween(250), label = "day",
                )
                val text = if (isSel || heat(spent, max) > 0.6f) Color.White else ink
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = !future) { selected = if (isSel) null else d }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (future) 0.4f else 1f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.size(42.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .border(
                                width = if (d == today) 2.dp else 1.dp,
                                color = ink.copy(alpha = if (d == today) 0.9f else if (future) 0.15f else 0.35f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            d.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = text.copy(alpha = if (future) 0.4f else 1f),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (future) " " else if (spent == 0L) "–" else Money.compact(spent, currency),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        color = if (over) Vibe.Clay else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // The chosen day's entries slide open underneath
        AnimatedVisibility(
            visible = selected != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            val day = selected ?: return@AnimatedVisibility
            val list = transactions.filter { it.date == day }
            Column(
                Modifier.padding(top = 8.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, ink.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(vertical = 6.dp),
            ) {
                Text(
                    Dates.relativeDay(day, today),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                if (list.isEmpty()) {
                    Text("No spending. Nice.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                list.forEach { t -> TransactionRow(t, currency, onClick = { onOpen(t) }) }
            }
        }
    }
}

/** The month as a grid, each day tinted by how much you spent. */
@Composable
fun SpendCalendar(
    month: YearMonth,
    transactions: List<TransactionEntity>,
    currency: String,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val byDay = remember(transactions, month) { spendByDay(transactions.filter { YearMonth.from(it.date) == month }) }
    val max = byDay.values.maxOrNull() ?: 0L
    var selected by remember(month) { mutableStateOf<LocalDate?>(null) }
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1  // Monday-first
    val cells = leading + month.lengthOfMonth()
    val weeks = (cells + 6) / 7

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { d ->
                Text(
                    d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        for (w in 0 until weeks) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val index = w * 7 + c - leading
                    if (index < 0 || index >= month.lengthOfMonth()) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                        continue
                    }
                    val day = month.atDay(index + 1)
                    val spent = byDay[day] ?: 0L
                    val h = heat(spent, max)
                    val future = day.isAfter(today)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (h > 0) Vibe.Coral.copy(alpha = h) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            .then(
                                if (day == today) Modifier.border(2.dp, ink, RoundedCornerShape(10.dp))
                                else if (day == selected) Modifier.border(2.dp, Vibe.Coral, RoundedCornerShape(10.dp))
                                else Modifier
                            )
                            .clickable(enabled = !future) { selected = if (selected == day) null else day },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (spent > 0) FontWeight.Bold else FontWeight.Normal,
                            color = (if (h > 0.6f) Color.White else ink).copy(alpha = if (future) 0.35f else 1f),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val sel = selected
            Text(
                if (sel == null) "Tap a day to see its total"
                else {
                    val count = transactions.count { it.date == sel && it.type == TransactionType.EXPENSE }
                    "${Dates.full(sel)} · ${Money.format(byDay[sel] ?: 0L, currency)}" +
                        if (count > 0) " · $count ${if (count == 1) "entry" else "entries"}" else ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (sel == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            listOf(0f, 0.35f, 0.65f, 1f).forEach { a ->
                Box(
                    Modifier.padding(horizontal = 1.dp).size(10.dp).clip(RoundedCornerShape(3.dp))
                        .background(if (a == 0f) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f) else Vibe.Coral.copy(alpha = a))
                )
            }
            Spacer(Modifier.width(4.dp))
            Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
