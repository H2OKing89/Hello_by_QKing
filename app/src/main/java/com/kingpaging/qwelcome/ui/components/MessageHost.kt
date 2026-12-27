@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.ui.theme.LocalThemeMotion
import com.kingpaging.qwelcome.ui.theme.ThemeMotion
import kotlinx.coroutines.delay
import java.text.Bidi

private const val SHORT_MILLIS = 4_000L
private const val LONG_MILLIS = 10_000L
private const val LEAVE_MILLIS = 170
private const val APPEAR_MILLIS = 120
private const val LETTER_MILLIS = 16
private const val LONGEST_TYPING_MILLIS = 700
private const val TYPING_WAIT_MILLIS = 180
private const val STREAK_MILLIS = 700
private const val STREAK_WAIT_MILLIS = 120
private const val STREAK_WIDTH = 0.6f
private val Leaving = CubicBezierEasing(0.44f, 0f, 0.88f, 0.54f)
private val Streaking = CubicBezierEasing(0.24f, 0.62f, 0.38f, 1f)

/** A message with an icon that draws itself. */
internal class IconMessage(
    override val message: String,
    val icon: LineIcon,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
) : SnackbarVisuals {
    override val withDismissAction = false
}

/**
 * Shows the messages of [hostState] like Material's SnackbarHost, but lets them come up from the lower edge the
 * way the theme moves. Material offers no place to change that.
 */
@Composable
internal fun MessageHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val current = hostState.currentSnackbarData
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(current) {
        if (current != null) {
            delay(current.visuals.millisOnScreen(accessibility))
            current.dismiss()
        }
    }
    val motion = LocalThemeMotion.current
    AnimatedContent(
        targetState = current,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            ContentTransform(
                targetContentEnter =
                    fadeIn(tween(APPEAR_MILLIS)) +
                        slideInVertically(tween(motion.arriveMillis, easing = motion.settle)) { it },
                initialContentExit =
                    fadeOut(tween(LEAVE_MILLIS, easing = Leaving)) +
                        slideOutVertically(tween(LEAVE_MILLIS, easing = Leaving)) { it / 2 },
                sizeTransform = null,
            )
        },
        contentAlignment = Alignment.BottomCenter,
        label = "message",
    ) { data ->
        // The bar would hand the width of the page on to its button.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            if (data != null) Message(data, isCurrent = data == hostState.currentSnackbarData)
        }
    }
}

private fun SnackbarVisuals.millisOnScreen(accessibility: AccessibilityManager?): Long {
    val millis =
        when (duration) {
            SnackbarDuration.Short -> SHORT_MILLIS
            SnackbarDuration.Long -> LONG_MILLIS
            SnackbarDuration.Indefinite -> Long.MAX_VALUE
        }
    // Android has a setting for people who need more time.
    return accessibility?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = millis,
        containsIcons = true,
        containsText = true,
        containsControls = actionLabel != null,
    ) ?: millis
}

@Composable
private fun Message(
    data: SnackbarData,
    isCurrent: Boolean,
) {
    val action = data.visuals.actionLabel
    Snackbar(
        modifier =
            Modifier
                .semantics {
                    if (isCurrent) liveRegion = LiveRegionMode.Polite
                    dismiss {
                        data.dismiss()
                        true
                    }
                }.padding(12.dp)
                .streakOfLight(SnackbarDefaults.shape),
        action =
            if (action != null) {
                {
                    TextButton(
                        onClick = data::performAction,
                        colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                    ) { Text(action) }
                }
            } else {
                null
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            (data.visuals as? IconMessage)?.let { DrawnIcon(it.icon, Modifier.size(20.dp)) }
            TypedText(data.visuals.message)
        }
    }
}

/**
 * In a theme that types, the letters appear one by one. The text itself is there from the start. A name that is
 * written from right to left appears at once, because the letters would come in the wrong order.
 */
@Composable
private fun TypedText(text: String) {
    val isRightToLeft = remember(text) { Bidi.requiresBidi(text.toCharArray(), 0, text.length) }
    if (LocalThemeMotion.current != ThemeMotion.TYPEWRITER || isRightToLeft) return Text(text)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val typed = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val millis = (text.length * LETTER_MILLIS).coerceAtMost(LONGEST_TYPING_MILLIS)
        typed.animateTo(1f, tween(millis, TYPING_WAIT_MILLIS, LinearEasing))
    }
    Text(
        text,
        onTextLayout = { layout = it },
        modifier =
            Modifier.drawWithContent {
                val lines = layout
                if (typed.value >= 1f ||
                    lines == null
                ) {
                    drawContent()
                } else {
                    drawUpTo((text.length * typed.value).toInt(), lines)
                }
            },
    )
}

private fun ContentDrawScope.drawUpTo(
    letter: Int,
    lines: TextLayoutResult,
) {
    val line = lines.getLineForOffset(letter)
    val top = lines.getLineTop(line)
    clipRect(bottom = top) { this@drawUpTo.drawContent() }
    clipRect(top = top, right = lines.getHorizontalPosition(letter, true), bottom = lines.getLineBottom(line)) {
        this@drawUpTo.drawContent()
    }
}

/** One pass along the lower edge, in the main color of the theme. */
@Composable
private fun Modifier.streakOfLight(shape: Shape): Modifier {
    if (LocalThemeMotion.current != ThemeMotion.LIGHT) return this
    val color = MaterialTheme.colorScheme.primary
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(STREAK_MILLIS, STREAK_WAIT_MILLIS, Streaking)) }
    return drawWithContent {
        drawContent()
        if (progress.value > 0f && progress.value < 1f) {
            val width = size.width * STREAK_WIDTH
            val left = (size.width + width) * progress.value - width
            val height = 3.dp.toPx()
            val bar = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithContent)) }
            clipPath(bar) {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, color, Color.White, color, Color.Transparent),
                        startX = left,
                        endX = left + width,
                    ),
                    topLeft = Offset(left, size.height - height),
                    size = Size(width, height),
                )
            }
        }
    }
}
