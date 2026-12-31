package com.kingpaging.qwelcome.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class HelloButtonVisuals(
    val containerColor: Color,
    val contentColor: Color,
    val borderWidth: Dp,
    val borderAlpha: Float,
    val disabledContainerColor: Color,
)

private const val ENABLED_OUTLINE_ALPHA = 0.8f
private const val DISABLED_OUTLINE_ALPHA = 0.24f
private const val LIGHT_ACCENT_LUMINANCE_THRESHOLD = 0.179f

internal fun helloButtonVisuals(
    style: HelloButtonStyle,
    enabled: Boolean,
    accentColor: Color,
    colorScheme: ColorScheme,
) = HelloButtonVisuals(
    containerColor = if (style == HelloButtonStyle.PRIMARY) accentColor else Color.Transparent,
    contentColor = if (style == HelloButtonStyle.PRIMARY) onAccentColor(accentColor, colorScheme) else accentColor,
    borderWidth = if (style == HelloButtonStyle.SECONDARY) 1.dp else 0.dp,
    borderAlpha = if (enabled) ENABLED_OUTLINE_ALPHA else DISABLED_OUTLINE_ALPHA,
    disabledContainerColor =
        if (style == HelloButtonStyle.PRIMARY) {
            colorScheme.surfaceContainerHighest
        } else {
            Color.Transparent
        },
)

private fun onAccentColor(
    accentColor: Color,
    colorScheme: ColorScheme,
): Color =
    when (accentColor) {
        colorScheme.primary -> colorScheme.onPrimary
        colorScheme.error -> colorScheme.onError
        else -> if (accentColor.luminance() > LIGHT_ACCENT_LUMINANCE_THRESHOLD) Color.Black else Color.White
    }
