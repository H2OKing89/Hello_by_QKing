package com.kingpaging.qwelcome.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.ui.theme.LocalThemeMotion
import com.kingpaging.qwelcome.ui.theme.ThemeMotion
import kotlin.math.hypot

private const val CALM_MILLIS = 950
private const val LIGHT_MILLIS = 1_500
private const val BLINK_MILLIS = 480
private const val WAIT_MILLIS = 200

// Three flashes within a second can harm people with epilepsy.
private const val BLINKS = 2
private const val LIT_PART = 0.5f
private const val FULL_TURN = 360f
private const val FADE_FROM = 0.85f
private const val SMALL_SIGN = 0.86f
private val RingWidth = 3.dp
private val Circling = CubicBezierEasing(0.35f, 0.05f, 0.22f, 1f)

/**
 * Greets the finished sign once, the way the theme moves. Everything is drawn around the sign and never over
 * it, so a camera can read the code from the first moment. Only a bouncing theme moves the sign itself, for less
 * than half a second. Turning the phone does not start it again.
 */
@Composable
internal fun Modifier.greetSign(
    isReady: Boolean,
    shape: Shape,
): Modifier {
    val motion = LocalThemeMotion.current
    var isGreeted by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (isGreeted) 1f else 0f) }
    LaunchedEffect(isReady) {
        if (!isReady) return@LaunchedEffect
        isGreeted = true
        progress.animateTo(1f, motion.greeting())
    }
    val color = MaterialTheme.colorScheme.primary
    return when (motion) {
        ThemeMotion.BOUNCE ->
            graphicsLayer {
                val scale = if (isReady) SMALL_SIGN + (1f - SMALL_SIGN) * progress.value else 1f
                scaleX = scale
                scaleY = scale
            }
        ThemeMotion.TYPEWRITER ->
            drawBehind {
                if (isLitWhileBlinking(progress.value)) inRing(shape) { drawRect(color, size = it) }
            }
        ThemeMotion.GLIDE, ThemeMotion.LIGHT ->
            drawBehind {
                if (progress.value > 0f && progress.value < 1f) drawLightAround(shape, color, progress.value)
            }
    }
}

private fun ThemeMotion.greeting(): AnimationSpec<Float> =
    when (this) {
        ThemeMotion.GLIDE -> tween(CALM_MILLIS, WAIT_MILLIS, Circling)
        ThemeMotion.LIGHT -> tween(LIGHT_MILLIS, WAIT_MILLIS, Circling)
        ThemeMotion.BOUNCE -> tween(arriveMillis, easing = settle)
        ThemeMotion.TYPEWRITER -> tween(BLINK_MILLIS, WAIT_MILLIS, LinearEasing)
    }

private fun isLitWhileBlinking(progress: Float): Boolean =
    progress > 0f && progress < 1f && progress * BLINKS % 1f < LIT_PART

private fun DrawScope.drawLightAround(
    shape: Shape,
    color: Color,
    progress: Float,
) = inRing(shape) { ring ->
    val middle = Offset(ring.width / 2, ring.height / 2)
    val reach = hypot(ring.width, ring.height)
    val light =
        Brush.sweepGradient(
            0.25f to Color.Transparent,
            0.48f to color,
            0.57f to Color.White,
            0.6f to color,
            0.64f to Color.Transparent,
            center = middle,
        )
    rotate(FULL_TURN * progress, middle) {
        drawRect(
            light,
            topLeft = middle - Offset(reach, reach),
            size = Size(reach * 2, reach * 2),
            alpha = ((1f - progress) / (1f - FADE_FROM)).coerceAtMost(1f),
        )
    }
}

/** Draws into the outline of the sign made larger by [RingWidth]. The sign covers all but the edge. */
private fun DrawScope.inRing(
    shape: Shape,
    draw: DrawScope.(Size) -> Unit,
) {
    val edge = RingWidth.toPx()
    val ring = Size(size.width + edge * 2, size.height + edge * 2)
    val outline = Path().apply { addOutline(shape.createOutline(ring, layoutDirection, this@inRing)) }
    translate(-edge, -edge) { clipPath(outline) { draw(ring) } }
}
