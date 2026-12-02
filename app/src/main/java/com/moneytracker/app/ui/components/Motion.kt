package com.moneytracker.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneytracker.app.util.Money
import kotlinx.coroutines.delay

/** Material 3 motion easings. All durations are kept short so motion never slows the user down. */
object Motion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}

// ---------------------------------------------------------------------------------------------
// Counting numbers
// ---------------------------------------------------------------------------------------------

/**
 * Returns a value that counts from the previously shown amount to [target].
 * The first time it appears it counts up from zero.
 */
@Composable
fun animatedMinor(target: Long, durationMillis: Int = 650): Long {
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(target) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        from += ((to - from).toDouble() * progress.value).toLong()
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis, easing = Motion.EmphasizedDecelerate))
    }
    val p = progress.value
    if (p >= 1f) return to
    val value = from + ((to - from).toDouble() * p).toLong()
    // Hide paise/cents while counting so the text doesn't flicker in width.
    return if (to % 100 == 0L) value / 100 * 100 else value
}

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun AnimatedMoneyText(
    minor: Long,
    currency: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    whole: Boolean = false,
) {
    val shown = animatedMinor(minor)
    Text(
        if (whole) Money.formatWhole(shown, currency) else Money.format(shown, currency),
        style = style.merge(Tabular),
        color = color,
        fontWeight = fontWeight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun LabeledMoney(
    label: String,
    minor: Long,
    currency: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    whole: Boolean = false,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = LocalContentColor.current.copy(alpha = 0.7f))
        AnimatedMoneyText(minor, currency, MaterialTheme.typography.titleMedium, color = color,
            fontWeight = FontWeight.SemiBold, whole = whole)
    }
}

// ---------------------------------------------------------------------------------------------
// Cards and list items appearing
// ---------------------------------------------------------------------------------------------

/** Remembers which items already played their entrance, so scrolling back doesn't replay it. */
class EnterTracker {
    internal val played = HashSet<Any>()
}

@Composable
fun rememberEnterTracker() = remember { EnterTracker() }

/** Fades and slides an item up into place, staggered by [index]. */
fun Modifier.enterAnimation(tracker: EnterTracker, key: Any, index: Int): Modifier = composed {
    val already = remember { key in tracker.played }
    val anim = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            tracker.played += key
            delay(index.coerceIn(0, 8) * 45L)
            anim.animateTo(1f, tween(380, easing = Motion.EmphasizedDecelerate))
        }
    }
    graphicsLayer {
        alpha = anim.value
        translationY = (1f - anim.value) * 24.dp.toPx()
    }
}

// ---------------------------------------------------------------------------------------------
// Press feedback
// ---------------------------------------------------------------------------------------------

/** Shrinks slightly while pressed and springs back on release. */
fun Modifier.pressScale(source: InteractionSource, pressedScale: Float = 0.95f): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun View.confirmHaptic() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.VIRTUAL_KEY,
    )
}

// ---------------------------------------------------------------------------------------------
// Success check
// ---------------------------------------------------------------------------------------------

class SuccessState {
    var message by mutableStateOf("")
        private set
    var id by mutableIntStateOf(0)
        private set

    fun show(text: String) {
        message = text
        id++
    }
}

val LocalSuccess = staticCompositionLocalOf { SuccessState() }

/** A short confirmation: a circle pops in, a check mark draws itself, then it fades away. */
@Composable
fun SuccessOverlay(state: SuccessState) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state.id) {
        if (state.id > 0) {
            visible = true
            delay(1100)
            visible = false
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(120)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f),
            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.9f),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 8.dp,
            ) {
                Column(
                    Modifier.padding(horizontal = 28.dp, vertical = 24.dp).widthIn(min = 120.dp, max = 260.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    key(state.id) { AnimatedCheck(Modifier.size(64.dp)) }
                    Spacer(Modifier.height(12.dp))
                    Text(state.message, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun AnimatedCheck(modifier: Modifier = Modifier) {
    val circle = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        circle.animateTo(1f, tween(220, easing = Motion.EmphasizedDecelerate))
        check.animateTo(1f, tween(320, easing = Motion.EmphasizedDecelerate))
    }
    val bg = MaterialTheme.colorScheme.primary
    val fg = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(bg, radius = size.minDimension / 2 * circle.value)
        if (check.value > 0f) {
            val path = Path().apply {
                moveTo(w * 0.28f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.67f)
                lineTo(w * 0.73f, h * 0.36f)
            }
            val measure = PathMeasure().apply { setPath(path, false) }
            val segment = Path()
            measure.getSegment(0f, measure.length * check.value, segment, true)
            drawPath(segment, fg, style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
