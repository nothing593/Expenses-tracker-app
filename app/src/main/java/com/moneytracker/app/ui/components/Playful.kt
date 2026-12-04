package com.moneytracker.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.app.ui.theme.SerifFamily
import com.moneytracker.app.ui.theme.Vibe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------------------------
// Odometer: every digit rolls into place
// ---------------------------------------------------------------------------------------------

private val Tnum = TextStyle(fontFeatureSettings = "tnum")

/** Shows [text] with each digit rolling up into place, staggered from left to right. */
@Composable
fun OdometerText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(text.map { if (it.isDigit()) '0' else it }.joinToString("")) }
    LaunchedEffect(text) { shown = text }
    Row(modifier.clipToBounds()) {
        shown.forEachIndexed { i, ch ->
            // Key by position from the right so units stay units when the length changes.
            key(shown.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val d = i * 45
                        (slideInVertically(tween(520, d, Motion.EmphasizedDecelerate)) { it } + fadeIn(tween(220, d))) togetherWith
                            (slideOutVertically(tween(320, d)) { -it } + fadeOut(tween(200, d))) using SizeTransform(clip = true)
                    },
                    label = "digit",
                ) { c -> Text(c.toString(), style = style.merge(Tnum), color = color, maxLines = 1) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Ticker band
// ---------------------------------------------------------------------------------------------

/** A tilted, full-bleed strip of text that scrolls forever like a news ticker. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TickerBand(items: List<String>, background: Color, content: Color, modifier: Modifier = Modifier, tilt: Float = -2.5f) {
    if (items.isEmpty()) return
    val text = items.joinToString("   ✶   ", postfix = "   ✶   ")
    Box(
        modifier
            .graphicsLayer { rotationZ = tilt }
            .background(background)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text.uppercase() + text.uppercase(),
            color = content,
            fontWeight = FontWeight.Black,
            fontSize = 15.sp,
            letterSpacing = 1.5.sp,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().basicMarquee(
                iterations = Int.MAX_VALUE,
                animationMode = MarqueeAnimationMode.Immediately,
                initialDelayMillis = 0,
                repeatDelayMillis = 0,
                velocity = 40.dp,
            ),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Physical interactions
// ---------------------------------------------------------------------------------------------

/** Tilts in 3D toward wherever your finger is, then springs back with a wobble when released. */
fun Modifier.tiltOnTouch(maxDegrees: Float = 7f): Modifier = composed {
    val rx = remember { Animatable(0f) }
    val ry = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val follow = spring<Float>(stiffness = Spring.StiffnessMediumLow)
    val release = spring<Float>(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)
    this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                fun aim(p: Offset) {
                    val nx = ((p.x / size.width) - 0.5f) * 2f
                    val ny = ((p.y / size.height) - 0.5f) * 2f
                    scope.launch { ry.animateTo(nx.coerceIn(-1f, 1f) * maxDegrees, follow) }
                    scope.launch { rx.animateTo(-ny.coerceIn(-1f, 1f) * maxDegrees, follow) }
                }
                aim(down.position)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    aim(change.position)
                }
                scope.launch { rx.animateTo(0f, release) }
                scope.launch { ry.animateTo(0f, release) }
            }
        }
        .graphicsLayer {
            rotationX = rx.value
            rotationY = ry.value
            cameraDistance = 14f * density
        }
}

// ---------------------------------------------------------------------------------------------
// Paper grain
// ---------------------------------------------------------------------------------------------

private fun grainBrush(dark: Boolean): ShaderBrush {
    val size = 180
    val bmp = ImageBitmap(size, size)
    val canvas = Canvas(bmp)
    val paint = Paint()
    val rnd = Random(11)
    val base = if (dark) Color.White else Color(0xFF3B2A1A)
    repeat(size * size / 4) {
        val x = rnd.nextInt(size).toFloat()
        val y = rnd.nextInt(size).toFloat()
        paint.color = base.copy(alpha = 0.25f + rnd.nextFloat() * 0.75f)
        canvas.drawRect(Rect(x, y, x + 1f, y + 1f), paint)
    }
    return ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
}

/** A faint paper texture over everything, so the app feels printed rather than rendered. */
fun Modifier.paperGrain(dark: Boolean): Modifier = composed {
    val brush = remember(dark) { grainBrush(dark) }
    drawWithContent {
        drawContent()
        drawRect(brush, alpha = if (dark) 0.05f else 0.07f)
    }
}

// ---------------------------------------------------------------------------------------------
// Doodles
// ---------------------------------------------------------------------------------------------

/** A circle drawn by hand: slightly lumpy, and the line doesn't quite meet itself. */
fun DrawScope.doodleCircle(color: Color, seed: Int, strokeWidth: Float, fill: Color? = null, inset: Float = strokeWidth) {
    val rnd = Random(seed)
    val a = rnd.nextFloat() * 6f
    val b = rnd.nextFloat() * 6f
    val cx = size.width / 2
    val cy = size.height / 2
    val r = size.minDimension / 2 - inset
    val path = Path()
    val steps = 64
    for (i in 0..steps) {
        val t = i.toFloat() / steps * 2f * PI.toFloat() * 1.04f
        val rr = r * (1f + 0.035f * sin(3 * t + a) + 0.02f * sin(5 * t + b))
        val x = cx + rr * cos(t)
        val y = cy + rr * sin(t)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (fill != null) drawPath(path, fill)
    drawPath(path, color, style = Stroke(strokeWidth))
}

/** Small rotated label, like a sticker slapped on a card. */
@Composable
fun Sticker(text: String, background: Color, content: Color, modifier: Modifier = Modifier, rotation: Float = -5f) {
    Text(
        text.uppercase(),
        color = content,
        fontWeight = FontWeight.Black,
        fontSize = 12.sp,
        letterSpacing = 1.2.sp,
        modifier = modifier
            .graphicsLayer { rotationZ = rotation }
            .background(background, RoundedCornerShape(8.dp))
            .border(1.5.dp, Vibe.Ink, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

// ---------------------------------------------------------------------------------------------
// Penny's speech bubble and the falling coin
// ---------------------------------------------------------------------------------------------

@Composable
fun SpeechBubble(text: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = fadeIn(tween(120)) + scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), 0.4f, TransformOrigin(0.85f, 1f)),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), 0.8f, TransformOrigin(0.85f, 1f)),
    ) {
        var last by remember { mutableStateOf("") }
        if (text != null) last = text
        Text(
            last,
            fontFamily = SerifFamily,
            fontStyle = FontStyle.Italic,
            fontSize = 17.sp,
            lineHeight = 20.sp,
            color = Vibe.Ink,
            modifier = Modifier
                .background(Vibe.Cream, RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                .border(1.5.dp, Vibe.Ink, RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** A gold coin that drops from above into Penny. [progress] goes 0 -> 1. */
@Composable
fun FallingCoin(progress: Float, modifier: Modifier = Modifier) {
    if (progress <= 0f || progress >= 1f) return
    Box(
        modifier
            .graphicsLayer {
                // Fall with gravity, spinning, then shrink as Penny swallows it.
                translationY = -260.dp.toPx() * (1f - progress * progress)
                rotationY = progress * 720f
                val s = if (progress > 0.85f) (1f - progress) / 0.15f else 1f
                scaleX = s
                scaleY = s
            }
            .background(Vibe.Sun, CircleShape)
            .border(2.dp, Vibe.Ink, CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("₹", color = Vibe.Ink, fontWeight = FontWeight.Black, fontSize = 18.sp)
    }
}

/** Shows [message] for a moment, then clears it. */
@Composable
fun rememberBubble(): Pair<String?, (String) -> Unit> {
    var text by remember { mutableStateOf<String?>(null) }
    var token by remember { mutableStateOf(0) }
    LaunchedEffect(token) {
        if (token > 0) {
            delay(2800)
            text = null
        }
    }
    return text to { msg: String -> text = msg; token++ }
}

/** Hands Penny the latest new transaction, even if Home appears a moment later. */
class PennyState {
    var pending by mutableStateOf<com.moneytracker.app.data.TransactionEntity?>(null)
        private set
    fun react(t: com.moneytracker.app.data.TransactionEntity) { pending = t }
    fun consume() { pending = null }
}

val LocalPenny = androidx.compose.runtime.staticCompositionLocalOf { PennyState() }

// ---------------------------------------------------------------------------------------------
// Doodle wallpaper
// ---------------------------------------------------------------------------------------------

private enum class Doodle { COIN, STAR, SQUIGGLE, PLUS, SPARKLE, RUPEE, CIRCLE, DOTS }

private data class DoodleMark(val kind: Doodle, val x: Float, val y: Float, val size: Float, val rotation: Float)

/**
 * Faint hand-drawn money doodles repeated behind everything, so empty space feels like paper,
 * not a blank screen. The colour comes from the theme, so it also follows wallpaper colours.
 */
fun Modifier.doodleBackground(): Modifier = composed {
    val ink = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.075f)
    val accent = androidx.compose.material3.MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    drawWithCache {
        val tile = 168.dp.toPx()
        val stroke = 1.6.dp.toPx()
        val rnd = Random(29)
        val marks = List(7) { i ->
            DoodleMark(
                kind = Doodle.entries[(i * 3 + rnd.nextInt(3)) % Doodle.entries.size],
                // Spread marks in a loose grid inside the tile so they don't clump.
                x = ((i % 3) + 0.2f + rnd.nextFloat() * 0.6f) / 3f * tile,
                y = ((i / 3) + 0.2f + rnd.nextFloat() * 0.6f) / 3f * tile,
                size = (14 + rnd.nextInt(10)).dp.toPx(),
                rotation = rnd.nextFloat() * 360f,
            )
        }
        onDrawBehind {
            val cols = (size.width / tile).toInt() + 2
            val rows = (size.height / tile).toInt() + 2
            for (r in 0 until rows) for (c in 0 until cols) {
                // Shift every other row by half a tile so the pattern doesn't read as a grid.
                val ox = c * tile - (if (r % 2 == 1) tile / 2 else 0f)
                val oy = r * tile
                marks.forEachIndexed { i, m ->
                    val color = if ((i + r + c) % 5 == 0) accent else ink
                    rotate(m.rotation, Offset(ox + m.x, oy + m.y)) {
                        drawDoodle(m.kind, Offset(ox + m.x, oy + m.y), m.size, color, stroke)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawDoodle(kind: Doodle, c: Offset, s: Float, color: Color, stroke: Float) {
    val h = s / 2
    val st = Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    when (kind) {
        Doodle.COIN -> {
            drawCircle(color, h, c, style = st)
            drawCircle(color, h * 0.62f, c, style = Stroke(stroke * 0.7f))
        }
        Doodle.STAR -> repeat(4) { k ->
            val a = k * PI.toFloat() / 4
            drawLine(color, Offset(c.x - h * cos(a), c.y - h * sin(a)), Offset(c.x + h * cos(a), c.y + h * sin(a)), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        Doodle.SQUIGGLE -> drawPath(Path().apply {
            moveTo(c.x - h * 1.4f, c.y)
            for (k in 0..3) {
                val x0 = c.x - h * 1.4f + k * h * 0.7f
                quadraticTo(x0 + h * 0.35f, c.y + (if (k % 2 == 0) -h * 0.6f else h * 0.6f), x0 + h * 0.7f, c.y)
            }
        }, color, style = st)
        Doodle.PLUS -> {
            drawLine(color, Offset(c.x - h * 0.6f, c.y), Offset(c.x + h * 0.6f, c.y), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, Offset(c.x, c.y - h * 0.6f), Offset(c.x, c.y + h * 0.6f), stroke, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        Doodle.SPARKLE -> drawPath(Path().apply {
            moveTo(c.x, c.y - h)
            quadraticTo(c.x, c.y, c.x + h, c.y)
            quadraticTo(c.x, c.y, c.x, c.y + h)
            quadraticTo(c.x, c.y, c.x - h, c.y)
            quadraticTo(c.x, c.y, c.x, c.y - h)
        }, color, style = st)
        Doodle.RUPEE -> drawPath(Path().apply {
            // A loose ₹: two bars, a bowl and a leg
            moveTo(c.x - h * 0.6f, c.y - h); lineTo(c.x + h * 0.6f, c.y - h)
            moveTo(c.x - h * 0.6f, c.y - h * 0.45f); lineTo(c.x + h * 0.6f, c.y - h * 0.45f)
            moveTo(c.x - h * 0.6f, c.y - h)
            quadraticTo(c.x + h * 0.7f, c.y - h * 0.9f, c.x - h * 0.6f, c.y + h * 0.05f)
            lineTo(c.x + h * 0.5f, c.y + h)
        }, color, style = st)
        Doodle.CIRCLE -> drawOval(color, Offset(c.x - h, c.y - h * 0.7f), androidx.compose.ui.geometry.Size(s, s * 0.7f), style = st)
        Doodle.DOTS -> repeat(3) { k -> drawCircle(color, stroke * 1.1f, Offset(c.x - h * 0.6f + k * h * 0.6f, c.y)) }
    }
}
