package com.kingpaging.qwelcome.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kingpaging.qwelcome.R

val DisplayFont = FontFamily.SansSerif
val BodyFont = FontFamily.SansSerif

val CyberTypography =
    Typography(
        displayLarge = TextStyle(fontFamily = DisplayFont, fontSize = 57.sp, lineHeight = 64.sp),
        displayMedium = TextStyle(fontFamily = DisplayFont, fontSize = 45.sp, lineHeight = 52.sp),
        displaySmall = TextStyle(fontFamily = DisplayFont, fontSize = 36.sp, lineHeight = 44.sp),
        headlineLarge =
            TextStyle(
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 36.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 32.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = DisplayFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                lineHeight = 30.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = DisplayFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 28.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = BodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 24.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = BodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        bodyLarge = TextStyle(fontFamily = BodyFont, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = BodyFont, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = BodyFont, fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge =
            TextStyle(
                fontFamily = BodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = BodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = BodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            ),
    )

/**
 * For Wi-Fi names and passwords, which are compared with the router label sign by sign. In a
 * fixed-width font I, l and 1 look different, and "fi" is not joined into one sign.
 */
val WifiDetailStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 18.sp, lineHeight = 24.sp)

/** A font of a theme with all weights in one file, cut to Latin letters. For others Android takes its own font. */
@OptIn(ExperimentalTextApi::class)
private fun themeFont(
    @FontRes file: Int,
) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(file, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

internal val InterFont = themeFont(R.font.inter)
internal val OutfitFont = themeFont(R.font.outfit)

/** Cut without its ligatures, which would draw "->" or "!=" in a password as one sign. */
internal val JetBrainsMonoFont = themeFont(R.font.jetbrains_mono)
internal val PoppinsFont =
    FontFamily(
        Font(R.font.poppins_regular, FontWeight.Normal),
        Font(R.font.poppins_medium, FontWeight.Medium),
        Font(R.font.poppins_semibold, FontWeight.SemiBold),
        Font(R.font.poppins_bold, FontWeight.Bold),
    )

/** The sizes of [CyberTypography] in another font. */
internal fun typographyIn(font: FontFamily): Typography =
    with(CyberTypography) {
        Typography(
            displayLarge = displayLarge.copy(fontFamily = font),
            displayMedium = displayMedium.copy(fontFamily = font),
            displaySmall = displaySmall.copy(fontFamily = font),
            headlineLarge = headlineLarge.copy(fontFamily = font),
            headlineMedium = headlineMedium.copy(fontFamily = font),
            headlineSmall = headlineSmall.copy(fontFamily = font),
            titleLarge = titleLarge.copy(fontFamily = font),
            titleMedium = titleMedium.copy(fontFamily = font),
            titleSmall = titleSmall.copy(fontFamily = font),
            bodyLarge = bodyLarge.copy(fontFamily = font),
            bodyMedium = bodyMedium.copy(fontFamily = font),
            bodySmall = bodySmall.copy(fontFamily = font),
            labelLarge = labelLarge.copy(fontFamily = font),
            labelMedium = labelMedium.copy(fontFamily = font),
            labelSmall = labelSmall.copy(fontFamily = font),
        )
    }
