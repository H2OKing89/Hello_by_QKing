package com.kingpaging.qwelcome.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingpaging.qwelcome.ui.theme.LocalThemeMotion

private const val NEXT_FIELD_MILLIS = 45

/** Size of the label on the edge of a filled field, compared with the one inside an empty field. */
private const val RAISED_SCALE = 0.75f

private val MiddleOfStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0.5f)

/** The fields that New customer has just emptied, from top to bottom. */
internal val LocalJustCleared = compositionLocalOf { emptyList<IntakeField>() }

internal val CustomerIntakeUiState.filledFields: List<IntakeField>
    get() =
        IntakeField.entries.filter { field ->
            when (field) {
                IntakeField.CUSTOMER_NAME -> customerName
                IntakeField.CUSTOMER_PHONE -> customerPhone
                IntakeField.ACCOUNT_NUMBER -> accountNumber
                IntakeField.SSID -> ssid
                IntakeField.PASSWORD -> if (isOpenNetwork) "" else password
            }.isNotEmpty()
        }

/**
 * Lets the label of a field that was just cleared glide from the edge back into the field. The text field
 * cannot do that: New customer replaces it, so that Ctrl+Z does not bring the previous customer back. The
 * details themselves are gone at once.
 */
@Composable
internal fun Modifier.glideBack(field: IntakeField): Modifier {
    val place = LocalJustCleared.current.indexOf(field)
    if (place < 0) return this
    val motion = LocalThemeMotion.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(motion.arriveMillis, place * NEXT_FIELD_MILLIS, motion.settle))
    }
    val card = MaterialTheme.colorScheme.surface
    return graphicsLayer {
        val raised = 1f - progress.value
        val scale = 1f - (1f - RAISED_SCALE) * raised
        translationY = -raised * (16.dp.toPx() + 12.sp.toPx())
        scaleX = scale
        scaleY = scale
        transformOrigin = MiddleOfStart
    }.drawBehind {
        // Interrupts the edge of the field, as it does for a label that rests there.
        if (progress.value < 1f) drawRect(card)
    }
}
