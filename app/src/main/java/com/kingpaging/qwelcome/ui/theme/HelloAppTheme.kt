package com.kingpaging.qwelcome.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.TextStyle

/** Shared color roles for the field workflow. */
val LavenderDarkScheme =
    darkColorScheme(
        primary = Color(0xFFBCA7FF),
        onPrimary = Color(0xFF29164F),
        primaryContainer = Color(0xFF392961),
        onPrimaryContainer = Color(0xFFEADDFF),
        secondary = Color(0xFF85D3E5),
        onSecondary = Color(0xFF003641),
        secondaryContainer = Color(0xFF16434F),
        onSecondaryContainer = Color(0xFFBDECF6),
        tertiary = Color(0xFFB5C4F6),
        onTertiary = Color(0xFF1E2E56),
        tertiaryContainer = Color(0xFF34446E),
        onTertiaryContainer = Color(0xFFDCE3FF),
        background = Color(0xFF0B0F1A),
        onBackground = Color(0xFFF1F3FA),
        surface = Color(0xFF151B2A),
        onSurface = Color(0xFFF1F3FA),
        surfaceVariant = Color(0xFF232C40),
        onSurfaceVariant = Color(0xFFB7C0D3),
        surfaceContainerHighest = Color(0xFF293249),
        surfaceContainerHigh = Color(0xFF20283B),
        surfaceContainer = Color(0xFF1A2233),
        surfaceContainerLow = Color(0xFF121827),
        surfaceContainerLowest = Color(0xFF080C15),
        outline = Color(0xFF8490A8),
        outlineVariant = Color(0xFF364057),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF5A2027),
        onErrorContainer = Color(0xFFFFDAD6),
        inverseSurface = Color(0xFFE3E7F1),
        inverseOnSurface = Color(0xFF202635),
        inversePrimary = Color(0xFF6544B9),
        scrim = Color.Black,
    )

val LavenderLightScheme =
    lightColorScheme(
        primary = Color(0xFF6544B9),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFEADDFF),
        onPrimaryContainer = Color(0xFF29164F),
        secondary = Color(0xFF236B7B),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD1F0F7),
        onSecondaryContainer = Color(0xFF003641),
        tertiary = Color(0xFF4C5D8B),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDCE3FF),
        onTertiaryContainer = Color(0xFF1E2E56),
        background = Color(0xFFF5F6FB),
        onBackground = Color(0xFF1B2130),
        surface = Color.White,
        onSurface = Color(0xFF1B2130),
        surfaceVariant = Color(0xFFE9EDF5),
        onSurfaceVariant = Color(0xFF515C70),
        surfaceContainerHighest = Color(0xFFE1E6F0),
        surfaceContainerHigh = Color(0xFFE8ECF4),
        surfaceContainer = Color(0xFFEEF1F7),
        surfaceContainerLow = Color(0xFFF9FAFD),
        surfaceContainerLowest = Color.White,
        outline = Color(0xFF717D93),
        outlineVariant = Color(0xFFD6DCE8),
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFCE3DF),
        onErrorContainer = Color(0xFF410E0B),
        inverseSurface = Color(0xFF2D3444),
        inverseOnSurface = Color(0xFFF1F3FA),
        inversePrimary = Color(0xFFBCA7FF),
        scrim = Color.Black,
    )

/** What Material has no place for. */
data class HelloExtendedColors(
    val success: Color,
    /** How much of the main color is behind the name of a detail that every message needs. */
    val requiredTint: Float = 0.08f,
    val cardShadow: Shadow? = null,
    val wifiDetail: TextStyle = WifiDetailStyle,
)

val LocalHelloColors =
    compositionLocalOf<HelloExtendedColors> {
        error("No HelloExtendedColors provided. Ensure HelloAppTheme is applied.")
    }

val LocalDarkTheme =
    compositionLocalOf<Boolean> {
        error("No LocalDarkTheme provided. Ensure HelloAppTheme is applied.")
    }

/** Applies the colors, fonts, corners and shadows of [theme]. They belong together. */
@Composable
fun HelloAppTheme(
    theme: HelloTheme = HelloTheme.LAVENDER,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val look = theme.look
    val colors = if (darkTheme) look.dark else look.light
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalHelloColors provides colors.extended,
        LocalThemeMotion provides look.motion,
    ) {
        MaterialTheme(
            colorScheme = colors.scheme,
            motionScheme = look.motion.scheme,
            typography = look.typography,
            shapes = look.shapes,
            content = content,
        )
    }
}

/** The shadow the theme gives its cards, if any. Comes before the card's own background. */
@Composable
internal fun Modifier.cardShadow(shape: Shape): Modifier =
    LocalHelloColors.current.cardShadow?.let { dropShadow(shape, it) } ?: this
