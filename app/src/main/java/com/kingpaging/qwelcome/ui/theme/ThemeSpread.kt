package com.kingpaging.qwelcome.ui.theme

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import kotlin.math.hypot
import kotlin.math.max

private const val TAP_COUNTS_MILLIS = 1_000L
private const val SPREAD_MILLIS = 520
private const val STEPPED_MILLIS = 420
private const val SPREAD_STEPS = 8
private val Spreading = CubicBezierEasing(0.3f, 0.1f, 0.2f, 1f)

/** What was chosen in Settings, after "System" has become light or dark. */
internal data class ShownTheme(
    val theme: HelloTheme,
    val isDark: Boolean,
)

/**
 * Lets a new theme spread out from the place that was tapped. For that, the app keeps a picture of the old
 * look for half a second, in memory only, and takes a growing circle out of it. A change that nobody tapped,
 * such as the phone turning dark in the evening, happens at once. The picture belongs to the Appearance page and
 * goes with it: it never covers another page, and no page with customer details can be in it.
 */
internal class ThemeSpread {
    private var tap: Tap? = null
    private var isPageOpen = false
    private var isActive by mutableStateOf(false)
    private var oldLook by mutableStateOf<OldLook?>(null)
    private val progress = Animatable(0f)

    val isShowingOldLook: Boolean
        get() = oldLook != null

    fun onPageOpened() {
        isPageOpen = true
    }

    fun onPageClosed() {
        isPageOpen = false
        tap = null
        oldLook = null
    }

    /** @param place the middle of what is tapped, measured from the corner of the window */
    fun startFrom(place: Offset) {
        tap = Tap(place, SystemClock.uptimeMillis())
    }

    /** The theme to draw now. After a tap it stays the old one until the picture of it is taken. */
    @Composable
    fun themeFor(
        wanted: ShownTheme,
        layer: GraphicsLayer,
    ): ShownTheme {
        var shown by remember { mutableStateOf(wanted) }
        LaunchedEffect(wanted) {
            val place = freshTap()?.place
            tap = null
            if (place != null && shown != wanted && motionIsOn()) {
                isActive = true
                val picture = pictureOf(layer).takeIf { isPageOpen }
                progress.snapTo(0f)
                oldLook = picture?.let { OldLook(it, place) }
                shown = wanted
                if (picture != null) {
                    progress.animateTo(
                        1f,
                        wanted.theme.look.motion
                            .spreadSpec(),
                    )
                }
            }
            shown = wanted
            oldLook = null
            isActive = false
        }
        return if (isActive || (shown != wanted && freshTap() != null)) shown else wanted
    }

    /** A tap that changed nothing must not move a later change. */
    private fun freshTap(): Tap? = tap?.takeIf { SystemClock.uptimeMillis() - it.atMillis < TAP_COUNTS_MILLIS }

    /** Null when the phone cannot take the picture. The colors then change at once. */
    private suspend fun pictureOf(layer: GraphicsLayer): ImageBitmap? {
        // From now on everything is drawn through the layer. It is filled after the next frame.
        repeat(2) { withFrameNanos {} }
        if (!isPageOpen) return null
        return try {
            layer.toImageBitmap()
        } catch (_: IllegalStateException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun ContentDrawScope.drawSpreading(layer: GraphicsLayer) {
        if (!isActive) return drawContent()
        layer.record {
            this@drawSpreading.drawContent()
            oldLook?.let { drawAround(it) }
        }
        drawLayer(layer)
    }

    private fun DrawScope.drawAround(old: OldLook) {
        val from = old.place
        val farthest = hypot(max(from.x, size.width - from.x), max(from.y, size.height - from.y))
        val newLook = Path().apply { addOval(Rect(from, farthest * progress.value)) }
        clipPath(newLook, ClipOp.Difference) { drawImage(old.picture) }
    }

    private class Tap(
        val place: Offset,
        val atMillis: Long,
    )

    private class OldLook(
        val picture: ImageBitmap,
        val place: Offset,
    )
}

private fun ThemeMotion.spreadSpec(): AnimationSpec<Float> =
    if (this == ThemeMotion.TYPEWRITER) {
        tween(STEPPED_MILLIS, easing = steps(SPREAD_STEPS))
    } else {
        tween(SPREAD_MILLIS, easing = Spreading)
    }

internal fun Modifier.spreading(
    spread: ThemeSpread,
    layer: GraphicsLayer,
): Modifier = drawWithContent { with(spread) { drawSpreading(layer) } }

/** Null where nothing can spread, for example in a test of one screen. */
internal val LocalThemeSpread = staticCompositionLocalOf<ThemeSpread?> { null }
