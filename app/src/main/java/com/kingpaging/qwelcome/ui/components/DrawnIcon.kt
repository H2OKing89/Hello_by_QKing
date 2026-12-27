@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import com.kingpaging.qwelcome.ui.theme.LocalThemeMotion
import com.kingpaging.qwelcome.ui.theme.ThemeMotion
import com.kingpaging.qwelcome.ui.theme.steps

private const val ICON_GRID = 24f
private const val LINE_WIDTH = 2f
private const val DRAW_MILLIS = 480
private const val WAIT_MILLIS = 140
private const val DRAW_STEPS = 6

/** The outline takes the first part of the time, the check mark inside the rest. */
private const val OUTLINE_PART = 0.55f
private const val HALO_ALPHA = 0.28f
private const val HALO_START = 0.5f
private const val HALO_GROWTH = 1.4f

/** Icons made of lines, for [DrawnIcon]. */
internal enum class LineIcon(
    val outline: String,
    val mark: String,
    val hasHalo: Boolean,
) {
    CHECK(
        outline = "M12 2 a10 10 0 1 1 0 20 a10 10 0 1 1 0 -20",
        mark = "M7.5 12.2 l3 3 l6 -6.5",
        hasHalo = true,
    ),
    SHIELD(
        outline = "M12 2.5 L4 5.5 v6 c0 5 3.4 8.7 8 10 c4.6 -1.3 8 -5 8 -10 v-6 z",
        mark = "M8.5 12 l2.5 2.5 l4.5 -5",
        hasHalo = false,
    ),
}

/** Draws itself line by line, once. Turning the phone does not start it again. */
@Composable
internal fun DrawnIcon(
    icon: LineIcon,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val outline = remember(icon) { PathParser().parsePathString(icon.outline).toPath() }
    val mark = remember(icon) { PathParser().parsePathString(icon.mark).toPath() }
    var isDrawn by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (isDrawn) 1f else 0f) }
    val easing = if (LocalThemeMotion.current == ThemeMotion.TYPEWRITER) steps(DRAW_STEPS) else LinearEasing
    LaunchedEffect(Unit) {
        isDrawn = true
        progress.animateTo(1f, tween(DRAW_MILLIS, WAIT_MILLIS, easing))
    }
    Canvas(modifier) {
        val drawn = progress.value
        scale(size.minDimension / ICON_GRID, pivot = Offset.Zero) {
            if (icon.hasHalo && drawn > 0f && drawn < 1f) {
                drawCircle(
                    tint,
                    radius = ICON_GRID / 2 * (HALO_START + HALO_GROWTH * drawn),
                    center = Offset(ICON_GRID / 2, ICON_GRID / 2),
                    alpha = HALO_ALPHA * (1f - drawn),
                )
            }
            drawPart(outline, drawn / OUTLINE_PART, tint)
            drawPart(mark, (drawn - OUTLINE_PART) / (1f - OUTLINE_PART), tint)
        }
    }
}

private val IconLine = Stroke(LINE_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawPart(
    path: Path,
    fraction: Float,
    color: Color,
) {
    if (fraction <= 0f) return
    if (fraction >= 1f) return drawPath(path, color, style = IconLine)
    val measure = PathMeasure().apply { setPath(path, false) }
    val part = Path()
    measure.getSegment(0f, measure.length * fraction, part)
    drawPath(part, color, style = IconLine)
}
