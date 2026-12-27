package com.kingpaging.qwelcome.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TEXT = 4.5f
private const val OUTLINE = 3f

/** The app is used outdoors, so a theme may look like anything, but everything in it stays readable. */
class ThemeContrastTest {
    @Test
    fun `every theme is readable in light and dark`() {
        val problems =
            HelloTheme.entries.flatMap { theme ->
                listOf("light" to theme.look.light, "dark" to theme.look.dark).flatMap { (mode, look) ->
                    pairs(look.scheme, look.extended).mapNotNull { pair ->
                        val contrast = contrast(pair.front.compositeOver(pair.back), pair.back)
                        "$theme $mode ${pair.name}: %.2f".format(contrast).takeIf { contrast < pair.atLeast }
                    }
                }
            }

        assertEquals("", problems.joinToString("\n"))
    }

    private class Pair(
        val name: String,
        val front: Color,
        val back: Color,
        val atLeast: Float = TEXT,
    )

    private fun pairs(
        colors: ColorScheme,
        extended: CyberExtendedColors,
    ): List<Pair> =
        with(colors) {
            val pages = listOf("page" to background, "card" to surface, "row" to surfaceContainer)
            pages.flatMap { (name, back) ->
                listOf(
                    Pair("text on $name", onSurface, back),
                    Pair("grey text on $name", onSurfaceVariant, back),
                    Pair("link on $name", primary, back),
                    Pair("error on $name", error, back),
                    Pair("done on $name", extended.success, back),
                    Pair("field on $name", outline, back, OUTLINE),
                )
            } +
                listOf(
                    Pair("text on a raised card", onSurface, surfaceContainerHigh),
                    Pair("grey text on a raised card", onSurfaceVariant, surfaceContainerHigh),
                    Pair("grey label", onSurfaceVariant, surfaceContainerHighest),
                    Pair("button", onPrimary, primary),
                    Pair("soft button", onPrimaryContainer, primaryContainer),
                    Pair("text on the card in use", onSurface, primaryContainer),
                    Pair("grey text on the card in use", onSurfaceVariant, primaryContainer),
                    Pair("link on the card in use", primary, primaryContainer),
                    Pair("label", onSecondaryContainer, secondaryContainer),
                    Pair("note", onTertiaryContainer, tertiaryContainer),
                    Pair("delete button", onError, error),
                    Pair("error box", onErrorContainer, errorContainer),
                    Pair("message bar", inverseOnSurface, inverseSurface),
                    Pair("action in the message bar", inversePrimary, inverseSurface),
                    Pair("needed detail", primary, primary.copy(alpha = extended.requiredTint).compositeOver(surface)),
                )
        }

    private fun contrast(
        front: Color,
        back: Color,
    ): Float {
        val light = maxOf(front.luminance(), back.luminance())
        val dark = minOf(front.luminance(), back.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }
}
