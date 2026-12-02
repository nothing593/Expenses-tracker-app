package com.moneytracker.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ChartSlice(val label: String, val value: Long, val color: Color)

@Composable
fun DonutChart(
    slices: List<ChartSlice>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(700))
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 0.14f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            val total = slices.sumOf { it.value }.toFloat()
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 1.5f else 0f
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * (s.value / total) * progress.value
                if (sweep > gap) {
                    drawArc(s.color, start + gap / 2, sweep - gap, false, Offset(inset, inset), arcSize,
                        style = Stroke(stroke))
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTitle, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centerValue, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Vertical bar chart. Tapping a bar selects it.
 * [labelFor] returns an x-axis label for an index, or null to skip it.
 */
@Composable
fun BarChart(
    values: List<Long>,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    onSelect: (Int?) -> Unit = {},
    barColor: Color = MaterialTheme.colorScheme.primary,
    secondaryValues: List<Long>? = null,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    labelFor: (Int) -> String? = { null },
    maxLabel: String? = null,
    height: Dp = 180.dp,
) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values, secondaryValues) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(600))
    }
    val count = values.size
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(count) {
                detectTapGestures { pos ->
                    if (count == 0) return@detectTapGestures
                    val idx = (pos.x / (size.width.toFloat() / count)).toInt().coerceIn(0, count - 1)
                    onSelect(if (idx == selectedIndex) null else idx)
                }
            },
    ) {
        if (count == 0) return@Canvas
        val labelHeight = 16.dp.toPx()
        val chartHeight = size.height - labelHeight
        val maxValue = maxOf(values.maxOrNull() ?: 0L, secondaryValues?.maxOrNull() ?: 0L).coerceAtLeast(1L)
        val slot = size.width / count
        val groupWidth = (slot * 0.7f).coerceAtMost(40.dp.toPx())
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

        // Gridlines at 0, 50%, 100%.
        for (f in listOf(0f, 0.5f, 1f)) {
            val y = chartHeight - chartHeight * f
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        if (maxLabel != null) drawLabel(measurer, maxLabel, labelStyle, Offset(0f, 0f))

        for (i in 0 until count) {
            val dim = selectedIndex != null && selectedIndex != i
            val left = slot * i + (slot - groupWidth) / 2
            val bars = if (secondaryValues != null) 2 else 1
            val barWidth = groupWidth / bars
            fun bar(value: Long, color: Color, offset: Int) {
                val h = chartHeight * (value.toFloat() / maxValue) * progress.value
                if (h <= 0f) return
                drawRoundRect(
                    color = if (dim) color.copy(alpha = 0.35f) else color,
                    topLeft = Offset(left + barWidth * offset, chartHeight - h),
                    size = Size(barWidth * if (bars == 2) 0.9f else 1f, h),
                    cornerRadius = radius,
                )
            }
            bar(values[i], barColor, 0)
            secondaryValues?.getOrNull(i)?.let { bar(it, secondaryColor, 1) }
            labelFor(i)?.let { text ->
                val layout = measurer.measure(text, labelStyle)
                val x = (slot * i + slot / 2 - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, chartHeight + 2.dp.toPx()))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(
    measurer: TextMeasurer, text: String, style: TextStyle, topLeft: Offset,
) {
    drawText(measurer.measure(text, style), topLeft = topLeft)
}
