package com.moneytracker.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import com.moneytracker.app.ui.theme.SerifFamily
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moneytracker.app.data.Category
import com.moneytracker.app.ui.theme.LocalMoneyColors
import com.moneytracker.app.util.Dates
import java.time.YearMonth

/** Max width for readable content on tablets, foldables and landscape. */
val ContentMaxWidth: Dp = 720.dp

@Composable
fun CenteredContent(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()) { content() }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    /** See-through card: the doodle wallpaper shows behind it. More solid than the dock. */
    glass: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow
    // Glass: the card is partly see-through, so the doodle wallpaper shows behind the list.
    // A touch more solid than the dock, so text stays easy to read.
    val colors = CardDefaults.cardColors(
        containerColor = if (glass) cardColor.copy(alpha = 0.62f) else cardColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
    val border = BorderStroke(1.dp, if (glass) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant)
    val body: @Composable ColumnScope.() -> Unit = {
        SectionCardBody(title, action, onAction, contentPadding, content)
    }
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Card(onClick, modifier.fillMaxWidth().pressScale(source, 0.97f), shape = shape, colors = colors,
            border = border, interactionSource = source, content = body)
    } else {
        Card(modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = body)
    }
}

@Composable
private fun ColumnScope.SectionCardBody(
    title: String?,
    action: String?,
    onAction: (() -> Unit)?,
    contentPadding: PaddingValues,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (title != null) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
    Column(Modifier.padding(contentPadding)) { content() }
}

@Composable
fun CategoryIcon(category: Category, size: Dp = 40.dp) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
    Box(
        Modifier.size(size).drawBehind {
            doodleCircle(ink, seed = category.ordinal, strokeWidth = 1.4.dp.toPx(), fill = category.color.copy(alpha = 0.2f))
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(category.icon, contentDescription = null, tint = category.color, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun MonthSelector(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val current = YearMonth.now()
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Row(Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally(tween(280, easing = Motion.EmphasizedDecelerate)) { if (forward) it / 3 else -it / 3 } +
                    fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(150)))
            },
            modifier = Modifier.weight(1f),
            label = "month",
        ) { m ->
            Text(
                Dates.monthYear(m),
                fontFamily = SerifFamily,
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AnimatedVisibility(month != current, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
            TextButton(onClick = { onChange(current) }) { Text("This month") }
        }
        IconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < current) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

/** Progress bar that turns amber near the limit and red when over. */
@Composable
fun BudgetProgress(spent: Long, limit: Long, modifier: Modifier = Modifier) {
    val ratio = if (limit > 0) spent.toFloat() / limit else 0f
    val money = LocalMoneyColors.current
    val color = when {
        ratio >= 1f -> money.expense
        ratio >= 0.8f -> money.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val fill = animatedFraction(ratio.coerceIn(0f, 1f))
    LinearProgressIndicator(
        progress = { fill },
        modifier = modifier.fillMaxWidth().height(8.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
fun LabeledValue(label: String, value: String, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = LocalContentColor.current.copy(alpha = 0.7f))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Neutral bar showing a share of a total (no warning colors). */
@Composable
fun ShareBar(value: Long, total: Long, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    val fill = animatedFraction(if (total > 0) (value.toFloat() / total).coerceIn(0f, 1f) else 0f)
    LinearProgressIndicator(
        progress = { fill },
        modifier = modifier.fillMaxWidth().height(6.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Animates from 0 on first appearance, then smoothly to each new value. */
@Composable
fun animatedFraction(target: Float): Float {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) { anim.animateTo(target, tween(700, easing = Motion.EmphasizedDecelerate)) }
    return anim.value
}

/** Top bars let the doodle wallpaper show through, and get a light veil once content scrolls under them. */
@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun transparentBarColors() = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
)
