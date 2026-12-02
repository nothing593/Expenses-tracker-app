package com.moneytracker.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.ui.SpendMood
import com.moneytracker.app.ui.theme.SerifFamily
import com.moneytracker.app.ui.theme.Vibe
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** "You're *crushing* it" -> the starred words in italics. */
fun serifRich(markup: String): AnnotatedString = buildAnnotatedString {
    markup.split('*').forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(part) } else append(part)
    }
}

// ---------------------------------------------------------------------------------------------
// Penny: the spending buddy. A soft blob whose shape, colour and face follow the month's mood.
// ---------------------------------------------------------------------------------------------

private data class Face(val bumps: Float, val jag: Float, val smile: Float, val eyesHappy: Float, val worried: Float)

private fun faceFor(mood: SpendMood?): Face = when (mood) {
    SpendMood.CHILL -> Face(bumps = 0.10f, jag = 0f, smile = 1f, eyesHappy = 1f, worried = 0f)
    SpendMood.BALANCED, null -> Face(bumps = 0.03f, jag = 0f, smile = 0.55f, eyesHappy = 0.6f, worried = 0f)
    SpendMood.CAREFUL -> Face(bumps = 0.06f, jag = 0f, smile = 0f, eyesHappy = 0f, worried = 0.3f)
    SpendMood.STRETCHED -> Face(bumps = 0.08f, jag = 0.03f, smile = -0.5f, eyesHappy = 0f, worried = 0.8f)
    SpendMood.OVER -> Face(bumps = 0.05f, jag = 0.09f, smile = -1f, eyesHappy = 0f, worried = 1f)
}

@Composable
fun SpendingBuddy(mood: SpendMood?, modifier: Modifier = Modifier, size: Dp = 112.dp) {
    val target = faceFor(mood)
    val spec = tween<Float>(600, easing = Motion.Emphasized)
    val bumps by animateFloatAsState(target.bumps, spec, label = "bumps")
    val jag by animateFloatAsState(target.jag, spec, label = "jag")
    val smile by animateFloatAsState(target.smile, spec, label = "smile")
    val happy by animateFloatAsState(target.eyesHappy, spec, label = "eyes")
    val worried by animateFloatAsState(target.worried, spec, label = "worried")
    val body by animateColorAsState(mood?.buddy ?: Vibe.Pink, tween(600), label = "body")

    val loop = rememberInfiniteTransition(label = "buddy")
    val bob by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val spin by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "spin")
    val blink by loop.animateFloat(
        1f, 1f,
        infiniteRepeatable(keyframes {
            durationMillis = 3600
            1f at 0
            1f at 3300
            0.1f at 3420
            1f at 3540
        }),
        label = "blink",
    )
    val line = Color(0xFF1A1A1A)

    Canvas(modifier.size(size)) {
        val w = this.size.width
        val cx = w / 2
        val cy = this.size.height / 2 + (bob - 0.5f) * w * 0.05f
        val r = w * 0.36f

        // Legs
        val legTop = cy + r * 0.8f
        val stroke = w * 0.035f
        drawLine(line, Offset(cx - r * 0.3f, legTop), Offset(cx - r * 0.32f, legTop + r * 0.55f), stroke, StrokeCap.Round)
        drawLine(line, Offset(cx + r * 0.3f, legTop), Offset(cx + r * 0.32f, legTop + r * 0.55f), stroke, StrokeCap.Round)
        drawLine(line, Offset(cx - r * 0.32f, legTop + r * 0.55f), Offset(cx - r * 0.5f, legTop + r * 0.57f), stroke, StrokeCap.Round)
        drawLine(line, Offset(cx + r * 0.32f, legTop + r * 0.55f), Offset(cx + r * 0.5f, legTop + r * 0.57f), stroke, StrokeCap.Round)

        // Body: a wobbly blob that gets spikier as spending gets stressful
        val path = Path()
        val steps = 120
        val phase = spin * PI.toFloat() / 180f
        for (i in 0..steps) {
            val t = (i.toFloat() / steps) * 2f * PI.toFloat()
            val rr = r * (1f + bumps * sin(7 * t + phase) + jag * sin(16 * t - phase * 2))
            val x = cx + rr * cos(t)
            val y = cy + rr * sin(t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, body)
        drawPath(path, line, style = Stroke(width = stroke * 0.6f))

        // Eyes: happy arcs blend into round dots
        val eyeY = cy - r * 0.12f
        val eyeDx = r * 0.32f
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * eyeDx
            if (happy > 0.5f) {
                drawArc(line, 200f, 140f, false, Offset(ex - r * 0.13f, eyeY - r * 0.06f), Size(r * 0.26f, r * 0.22f),
                    style = Stroke(stroke, cap = StrokeCap.Round))
            } else {
                drawOval(line, Offset(ex - r * 0.065f, eyeY - r * 0.09f * blink), Size(r * 0.13f, r * 0.18f * blink))
            }
            // Worried brows
            if (worried > 0.05f) {
                val tilt = r * 0.12f * worried
                drawLine(line, Offset(ex - side * r * 0.14f, eyeY - r * 0.26f - tilt), Offset(ex + side * r * 0.12f, eyeY - r * 0.22f),
                    stroke * 0.8f, StrokeCap.Round)
            }
        }
        // Cheeks
        drawCircle(Color(0x33FF4D4D), r * 0.1f, Offset(cx - r * 0.55f, cy + r * 0.12f))
        drawCircle(Color(0x33FF4D4D), r * 0.1f, Offset(cx + r * 0.55f, cy + r * 0.12f))
        // Mouth: smile -> flat -> frown
        val mouth = Path().apply {
            val my = cy + r * 0.25f
            moveTo(cx - r * 0.22f, my)
            quadraticTo(cx, my + r * 0.28f * smile, cx + r * 0.22f, my)
        }
        drawPath(mouth, line, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ---------------------------------------------------------------------------------------------
// Mood strip: words in a row, the current one circled by a hand-drawn loop
// ---------------------------------------------------------------------------------------------

@Composable
fun MoodStrip(selected: SpendMood?, color: Color, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val centers = remember { mutableStateMapOf<SpendMood, Float>() }
    val density = LocalDensity.current
    var viewport by remember { mutableIntStateOf(0) }
    LaunchedEffect(selected, centers.size, viewport) {
        // The row is padded by half the viewport on each side, so scrolling to a word's centre centres it.
        val c = selected?.let { centers[it] } ?: return@LaunchedEffect
        scroll.animateScrollTo(c.toInt(), tween(500, easing = Motion.Emphasized))
    }
    Row(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { viewport = it.size.width }
            .horizontalScroll(scroll, enabled = false)
            .padding(horizontal = with(density) { (viewport / 2).toDp() }),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpendMood.entries.forEach { m ->
            val isSel = m == selected
            val alpha by animateFloatAsState(if (isSel) 1f else 0.55f, tween(300), label = "a")
            val draw = remember { Animatable(if (isSel) 1f else 0f) }
            LaunchedEffect(isSel) {
                if (isSel) { draw.snapTo(0f); draw.animateTo(1f, tween(550, easing = Motion.EmphasizedDecelerate)) } else draw.snapTo(0f)
            }
            Text(
                m.word,
                fontFamily = SerifFamily,
                fontStyle = if (isSel) FontStyle.Italic else FontStyle.Normal,
                fontSize = 20.sp,
                color = color.copy(alpha = alpha),
                modifier = Modifier
                    .onGloballyPositioned { centers[m] = it.positionInParent().x + it.size.width / 2f }
                    .drawBehind { if (draw.value > 0f) handDrawnLoop(color, draw.value) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** A slightly imperfect ellipse that overshoots its start, like a pen circling a word. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.handDrawnLoop(color: Color, progress: Float) {
    val path = Path()
    val cx = size.width / 2
    val cy = size.height / 2
    val rx = size.width / 2 + 2.dp.toPx()
    val ry = size.height / 2
    val steps = 80
    val start = -2.6f
    val sweep = 2f * PI.toFloat() * 1.12f
    for (i in 0..steps) {
        val t = start + sweep * i / steps
        val wobble = 1f + 0.04f * sin(t * 3)
        val drift = i.toFloat() / steps * 3.dp.toPx()
        val x = cx + rx * wobble * cos(t)
        val y = cy + ry * wobble * sin(t) - drift
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    val measure = PathMeasure().apply { setPath(path, false) }
    val seg = Path()
    measure.getSegment(0f, measure.length * progress, seg, true)
    drawPath(seg, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
}

// ---------------------------------------------------------------------------------------------
// Glowing gradient ring
// ---------------------------------------------------------------------------------------------

@Composable
fun GlowRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    thickness: Dp = 14.dp,
    colors: List<Color> = listOf(Vibe.Coral, Vibe.Sun, Vibe.Coral),
    content: @Composable BoxScope.() -> Unit = {},
) {
    val fill = animatedFraction(progress.coerceIn(0f, 1f))
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val inset = stroke * 1.4f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (fill <= 0f) return@Canvas
            val brush = Brush.sweepGradient(colors)
            rotate(-90f) {
                // Soft glow: wider, faint copies of the arc underneath
                for ((k, a) in listOf(2.6f to 0.10f, 1.9f to 0.16f)) {
                    drawArc(brush, 0f, 360f * fill, false, topLeft, arcSize, alpha = a, style = Stroke(stroke * k, cap = StrokeCap.Round))
                }
                drawArc(brush, 0f, 360f * fill, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

// ---------------------------------------------------------------------------------------------
// Small tiles and badges
// ---------------------------------------------------------------------------------------------

@Composable
fun StatTile(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.primary) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(14.dp),
    ) {
        Box(Modifier.size(34.dp).border(2.dp, accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun StreakBadge(days: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "flame")
    val flicker by loop.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "f")
    Row(
        modifier
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🔥", fontSize = 16.sp, modifier = Modifier.graphicsLayer { scaleX = flicker; scaleY = flicker })
        Spacer(Modifier.width(4.dp))
        Text("$days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

// ---------------------------------------------------------------------------------------------
// Confetti
// ---------------------------------------------------------------------------------------------

class ConfettiState {
    var burst by mutableIntStateOf(0)
        private set
    fun fire() { burst++ }
}

val LocalConfetti = staticCompositionLocalOf { ConfettiState() }

private class Piece(val x: Float, val vx: Float, val vy: Float, val spin: Float, val color: Color, val w: Float, val h: Float, val round: Boolean)

@Composable
fun ConfettiOverlay(state: ConfettiState) {
    if (state.burst == 0) return
    val progress = remember(state.burst) { Animatable(0f) }
    val pieces = remember(state.burst) {
        val rnd = Random(state.burst)
        val palette = listOf(Vibe.Coral, Vibe.Sun, Vibe.Pink, Vibe.Sky, Color(0xFF8BD3A6), Vibe.Violet)
        List(140) {
            Piece(
                x = rnd.nextFloat(),
                vx = (rnd.nextFloat() - 0.5f) * 0.6f,
                vy = -(0.55f + rnd.nextFloat() * 0.75f),
                spin = (rnd.nextFloat() - 0.5f) * 1440f,
                color = palette[rnd.nextInt(palette.size)],
                w = 6f + rnd.nextFloat() * 6f,
                h = 10f + rnd.nextFloat() * 8f,
                round = rnd.nextInt(4) == 0,
            )
        }
    }
    LaunchedEffect(state.burst) { progress.animateTo(1f, tween(2800, easing = LinearEasing)) }
    val t = progress.value
    if (t >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        val g = 2.2f
        pieces.forEach { p ->
            val x = (p.x + p.vx * t) * size.width
            val y = size.height * (1.02f + p.vy * t * 1.6f + g * t * t * 0.55f)
            val fade = if (t > 0.75f) (1f - t) / 0.25f else 1f
            translate(x, y) {
                rotate(p.spin * t, pivot = Offset.Zero) {
                    if (p.round) drawCircle(p.color.copy(alpha = fade), p.w.dp.toPx() / 2, Offset.Zero)
                    else drawRect(p.color.copy(alpha = fade), Offset(-p.w.dp.toPx() / 2, -p.h.dp.toPx() / 2), Size(p.w.dp.toPx(), p.h.dp.toPx()))
                }
            }
        }
    }
}
