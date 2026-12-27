package com.kingpaging.qwelcome.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.floor

private const val TYPED_STEPS = 5
private const val SHEET_STEPS = 7
private const val SHEET_MILLIS = 300

/**
 * How things move in a theme. It belongs to the theme like the font, so there is no setting for it. Android's
 * "Remove animations" stops all of it, because every movement here runs through Compose.
 *
 * @param settle how something slows down when it arrives
 * @param arriveMillis how long that takes
 * @param scheme the same for what Material moves itself: sheets, switches, the labels of the fields
 */
enum class ThemeMotion(
    internal val settle: Easing,
    internal val arriveMillis: Int,
    internal val scheme: MotionScheme,
) {
    GLIDE(settle = SoftStop, arriveMillis = 260, scheme = MotionScheme.standard()),

    /** Goes a little too far and comes back. */
    BOUNCE(
        settle = TooFarAndBack,
        arriveMillis = 420,
        scheme = MotionScheme.expressive(),
    ),

    /** Glides too, with a streak of light. */
    LIGHT(settle = SoftStop, arriveMillis = 260, scheme = MotionScheme.standard()),

    /** Moves in jumps, and text appears letter by letter. */
    TYPEWRITER(settle = steps(TYPED_STEPS), arriveMillis = 240, scheme = SteppedSheets),
}

val LocalThemeMotion = staticCompositionLocalOf { ThemeMotion.GLIDE }

private val TooFarAndBack = CubicBezierEasing(0.3f, 1.75f, 0.45f, 1f)
private val SoftStop = CubicBezierEasing(0.18f, 0.86f, 0.24f, 1f)

internal fun steps(count: Int) = Easing { if (it >= 1f) 1f else floor(it * count) / count }

private object SteppedSheets : MotionScheme by MotionScheme.standard() {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = tween(SHEET_MILLIS, easing = steps(SHEET_STEPS))
}

/** False while Android's "Remove animations" is on. */
internal suspend fun motionIsOn(): Boolean = currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f
