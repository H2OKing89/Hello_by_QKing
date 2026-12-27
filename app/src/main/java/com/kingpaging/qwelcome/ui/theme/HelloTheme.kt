package com.kingpaging.qwelcome.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R

/** The themes in Settings, in this order. Never change an [id]: it is what the phone has saved. */
enum class HelloTheme(
    val id: String,
    @StringRes val nameResource: Int,
    internal val look: ThemeLook,
) {
    /** What everybody sees who has not picked a theme. */
    LAVENDER(
        id = "lavender",
        nameResource = R.string.theme_lavender,
        look =
            ThemeLook(
                light = ModeLook(CyberLightScheme, CyberExtendedColors(CyberColors.SuccessLight, requiredTint = 0.16f)),
                dark = ModeLook(CyberDarkScheme, CyberExtendedColors(CyberColors.SuccessDark, requiredTint = 0.22f)),
                typography = CyberTypography,
                shapes = CyberShapes,
                motion = ThemeMotion.GLIDE,
            ),
    ),
    AMBER_MINIMAL(
        id = "amber-minimal",
        nameResource = R.string.theme_amber_minimal,
        look =
            themeLook(
                light = AmberLight,
                dark = AmberDark,
                font = InterFont,
                corner = 6.dp,
                motion = ThemeMotion.GLIDE,
                shadowOnLight = AmberShadow,
                shadowOnDark = AmberShadow,
            ),
    ),
    TEAL(
        id = "teal",
        nameResource = R.string.theme_teal,
        look =
            themeLook(
                light = TealLight,
                dark = TealDark,
                font = PoppinsFont,
                corner = 4.dp,
                motion = ThemeMotion.GLIDE,
                shadowOnLight = TealShadow,
                shadowOnDark = TealShadow,
            ),
    ),
    CYBERPUNK(
        id = "cyberpunk",
        nameResource = R.string.theme_cyberpunk,
        look =
            themeLook(
                light = CyberpunkLight,
                dark = CyberpunkDark,
                font = OutfitFont,
                corner = 8.dp,
                motion = ThemeMotion.LIGHT,
                shadowOnLight = CyberpunkShadow,
                shadowOnDark = CyberpunkShadow,
            ),
    ),
    BUBBLEGUM(
        id = "bubblegum",
        nameResource = R.string.theme_bubblegum,
        look =
            themeLook(
                light = BubblegumLight,
                dark = BubblegumDark,
                font = PoppinsFont,
                corner = 6.dp,
                motion = ThemeMotion.BOUNCE,
                shadowOnLight = BubblegumShadow,
                shadowOnDark = BubblegumNightShadow,
            ),
    ),
    KITSUNE(
        id = "kitsune",
        nameResource = R.string.theme_kitsune,
        look =
            themeLook(
                light = KitsuneLight,
                dark = KitsuneDark,
                font = InterFont,
                corner = 8.dp,
                motion = ThemeMotion.BOUNCE,
                shadowOnLight = KitsuneShadow,
            ),
    ),
    SYNTHWAVE(
        id = "synthwave",
        nameResource = R.string.theme_synthwave,
        look =
            themeLook(
                light = SynthwaveLight,
                dark = SynthwaveDark,
                font = InterFont,
                corner = 8.dp,
                motion = ThemeMotion.LIGHT,
                shadowOnLight = SynthwaveShadow,
                shadowOnDark = SynthwaveNightShadow,
            ),
    ),
    MATRIX(
        id = "matrix",
        nameResource = R.string.theme_matrix,
        look =
            themeLook(
                light = MatrixLight,
                dark = MatrixDark,
                font = JetBrainsMonoFont,
                corner = 0.dp,
                motion = ThemeMotion.TYPEWRITER,
            ),
    ),
    TOKYO_NIGHT(
        id = "tokyo-night",
        nameResource = R.string.theme_tokyo_night,
        look =
            themeLook(
                light = TokyoNightLight,
                dark = TokyoNightDark,
                font = InterFont,
                corner = 8.dp,
                motion = ThemeMotion.GLIDE,
                shadowOnLight = TokyoNightShadow,
                shadowOnDark = TokyoNightNightShadow,
            ),
    ),
    ;

    companion object {
        fun byId(id: String): HelloTheme = entries.firstOrNull { it.id == id } ?: LAVENDER
    }
}

/** Everything a theme decides. */
@Immutable
internal class ThemeLook(
    val light: ModeLook,
    val dark: ModeLook,
    val typography: Typography,
    val shapes: Shapes,
    val motion: ThemeMotion,
)

/** The part of a theme that differs between light and dark. */
@Immutable
internal class ModeLook(
    val scheme: ColorScheme,
    val extended: CyberExtendedColors,
)

/** 12 dp for what is tapped or typed in, menus and pop-up bars, 16 for cards, 28 for sheets and dialogs. */
private val CyberShapes =
    Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/** The shadows of Qui and of the design lab, one layer each. */
private val AmberShadow = softShadow(y = 4.dp, blur = 8.dp, color = Color(0x1A000000))
private val TealShadow = hardShadow(x = 0.dp, y = 2.dp, color = Color(0x400A685E))
private val CyberpunkShadow = softShadow(y = 4.dp, blur = 8.dp, color = Color(0x1A000000))
private val BubblegumShadow = hardShadow(x = 3.dp, y = 3.dp, color = Color(0xFFD04F99))
private val BubblegumNightShadow = hardShadow(x = 3.dp, y = 3.dp, color = Color(0xFF324859))
private val KitsuneShadow = softShadow(y = 1.dp, blur = 3.dp, color = Color(0x1A7D5C6B))
private val SynthwaveShadow = softShadow(y = 2.dp, blur = 4.dp, color = Color(0x0D000000))
private val SynthwaveNightShadow = softShadow(y = 2.dp, blur = 4.dp, color = Color(0x1A000000))
private val TokyoNightShadow = softShadow(y = 2.dp, blur = 6.dp, color = Color(0x1F1A1B26))
private val TokyoNightNightShadow = softShadow(y = 2.dp, blur = 6.dp, color = Color(0x66000000))

/** @param corner for buttons and fields. Cards, sheets and dialogs follow from it. */
@Suppress("LongParameterList")
private fun themeLook(
    light: ThemeColors,
    dark: ThemeColors,
    font: FontFamily,
    corner: Dp,
    motion: ThemeMotion,
    shadowOnLight: Shadow? = null,
    shadowOnDark: Shadow? = null,
): ThemeLook {
    val control = RoundedCornerShape(corner)
    val card = RoundedCornerShape(corner * CARD_CORNERS)
    return ThemeLook(
        light = ModeLook(light.scheme(isDark = false), extended(light, shadowOnLight)),
        dark = ModeLook(dark.scheme(isDark = true), extended(dark, shadowOnDark)),
        typography = typographyIn(font),
        shapes = Shapes(control, control, card, card, RoundedCornerShape(corner * SHEET_CORNERS)),
        motion = motion,
    )
}

private fun extended(
    colors: ThemeColors,
    shadow: Shadow?,
) = CyberExtendedColors(
    success = colors.success,
    cardShadow = shadow,
    wifiDetail = WifiDetailStyle.copy(fontFamily = JetBrainsMonoFont),
)

private fun softShadow(
    y: Dp,
    blur: Dp,
    color: Color,
) = Shadow(radius = blur, color = color, spread = (-1).dp, offset = DpOffset(0.dp, y))

private fun hardShadow(
    x: Dp,
    y: Dp,
    color: Color,
) = Shadow(radius = 0.dp, color = color, offset = DpOffset(x, y))

private const val CARD_CORNERS = 1.5f
private const val SHEET_CORNERS = 3f
