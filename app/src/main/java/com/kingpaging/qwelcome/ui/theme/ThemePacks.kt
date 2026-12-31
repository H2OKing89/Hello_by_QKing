package com.kingpaging.qwelcome.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val RAISED_TINT = 0.055f
private const val BORDER_TINT = 0.18f
private const val FIELD_BORDER_TINT = 0.68f
private const val LABEL_TINT = 0.22f
private const val STATUS_TINT = 0.12f

/**
 * Each row lists the page, card, main text, supporting text, action and selected background.
 * These are opaque sRGB colors adapted for Hello. See THIRD_PARTY_NOTICES.txt for sources.
 * Derive secondary surfaces here so that every pack uses the same contrast and state rules.
 */
private class Palette(
    page: Long,
    card: Long,
    ink: Long,
    muted: Long,
    action: Long,
    selected: Long,
) {
    private val background = Color(page)
    private val surface = Color(card)
    private val text = Color(ink)
    private val mutedText = Color(muted)
    private val primary = Color(action)
    private val soft = Color(selected)

    fun colors(dark: Boolean): ThemeColors {
        val error = if (dark) Color(0xFFFFA1AB) else Color(0xFFA52539)
        val info = if (dark) Color(0xFF9BD0FF) else Color(0xFF174C78)
        val success = if (dark) Color(0xFF91E6A6) else Color(0xFF0B603D)
        return ThemeColors(
            background = background,
            surface = surface,
            raised = surface.tinted(text, RAISED_TINT),
            border = surface.tinted(text, BORDER_TINT),
            fieldBorder = surface.tinted(text, FIELD_BORDER_TINT),
            text = text,
            mutedText = mutedText,
            primary = primary,
            onPrimary = background,
            soft = soft,
            onSoft = primary,
            label = surface.tinted(primary, LABEL_TINT),
            onLabel = text,
            info = info,
            note = surface.tinted(info, STATUS_TINT),
            error = error,
            errorSoft = surface.tinted(error, STATUS_TINT),
            success = success,
        )
    }

    private fun Color.tinted(
        color: Color,
        strength: Float,
    ) = color.copy(alpha = strength).compositeOver(this)
}

private val NeutralShadow = softShadow(y = 2.dp, blur = 6.dp, color = Color(0x21161A26))
private val WarmShadow = softShadow(y = 2.dp, blur = 5.dp, color = Color(0x213D2218))
private val RetroShadow = hardShadow(x = 2.dp, y = 2.dp, color = Color(0x52202234))
private val IndigoShadow = softShadow(y = 8.dp, blur = 22.dp, color = Color(0x33181E54))

/** Keep creation of the full Material schemes, type scales and shapes off the startup path. */
private fun pack(
    light: Palette,
    dark: Palette,
    font: FontFamily,
    corner: Dp,
    motion: ThemeMotion = ThemeMotion.GLIDE,
    shadow: Shadow? = NeutralShadow,
): Lazy<ThemeLook> =
    lazy {
        themeLook(
            light = light.colors(dark = false),
            dark = dark.colors(dark = true),
            font = font,
            corner = corner,
            motion = motion,
            shadowOnLight = shadow,
            shadowOnDark = shadow,
        )
    }

internal val AmethystHaze =
    pack(
        light = Palette(0xFFF8F7FA, 0xFFFFFFFF, 0xFF3D3C4F, 0xFF5A576C, 0xFF5F5379, 0xFFF0CBD6),
        dark = Palette(0xFF1A1823, 0xFF232030, 0xFFE0DDEF, 0xFFA09AAD, 0xFFA995C9, 0xFF372E3F),
        font = InterFont,
        corner = 8.dp,
    )

internal val Autobrr =
    pack(
        light = Palette(0xFFF4F8FD, 0xFFFFFFFF, 0xFF142C45, 0xFF51627B, 0xFF095EB2, 0xFFD4EDFB),
        dark = Palette(0xFF101B2C, 0xFF14263D, 0xFFE3EFFD, 0xFF98ABC4, 0xFF56B5FB, 0xFF193F5D),
        font = InterFont,
        corner = 8.dp,
    )

internal val Catppuccin =
    pack(
        light = Palette(0xFFEFF1F5, 0xFFFFFFFF, 0xFF4C4F69, 0xFF5F6275, 0xFF7E35DE, 0xFFE1E4EA),
        dark = Palette(0xFF181825, 0xFF1E1E2E, 0xFFCDD6F4, 0xFFA6ADC8, 0xFFCBA6F7, 0xFF313244),
        font = PoppinsFont,
        corner = 6.dp,
        motion = ThemeMotion.BOUNCE,
    )

internal val CatppuccinLatte =
    pack(
        light = Palette(0xFFEFF1F5, 0xFFF7F8FB, 0xFF494C65, 0xFF5C5F77, 0xFF1C5EE1, 0xFFE3ECFD),
        dark = Palette(0xFF1A1C26, 0xFF14161F, 0xFFDCDFEC, 0xFF9FA4B8, 0xFF74A3FC, 0xFF1C2432),
        font = PoppinsFont,
        corner = 8.dp,
        motion = ThemeMotion.BOUNCE,
    )

internal val CsOffice =
    pack(
        light = Palette(0xFFF1F4F5, 0xFFFFFFFF, 0xFF212B32, 0xFF506173, 0xFF216A4D, 0xFFDBEBED),
        dark = Palette(0xFF161E21, 0xFF202B30, 0xFFF3FAFB, 0xFFADC5CB, 0xFF71C69C, 0xFF224441),
        font = InterFont,
        corner = 4.dp,
        shadow = null,
    )

internal val Darcula =
    pack(
        light = Palette(0xFFF2F2F2, 0xFFFFFFFF, 0xFF242223, 0xFF55565F, 0xFF365E8C, 0xFFF0D4B7),
        dark = Palette(0xFF2B2B2B, 0xFF313335, 0xFFC9D7E7, 0xFFB7BFC7, 0xFFA6C2D7, 0xFF5B4737),
        font = InterFont,
        corner = 4.dp,
        shadow = null,
    )

internal val Dracula =
    pack(
        light = Palette(0xFFF8F8FF, 0xFFFFFFFF, 0xFF282A36, 0xFF4A567D, 0xFF6E5590, 0xFFFED6F0),
        dark = Palette(0xFF282A36, 0xFF21222C, 0xFFF8F8F2, 0xFFADB6D1, 0xFFCAA8FA, 0xFF583C5A),
        font = InterFont,
        corner = 6.dp,
        motion = ThemeMotion.LIGHT,
    )

internal val Ethereal =
    pack(
        light = Palette(0xFFFBF1E9, 0xFFFEF8F3, 0xFF1D2746, 0xFF5D6379, 0xFF5251B2, 0xFFE0E3FB),
        dark = Palette(0xFF060B1E, 0xFF040816, 0xFFFFCEAD, 0xFFC9B8A6, 0xFF7D82D9, 0xFF15162F),
        font = OutfitFont,
        corner = 8.dp,
        motion = ThemeMotion.LIGHT,
    )

internal val Everforest =
    pack(
        light = Palette(0xFFF4EEDE, 0xFFFAF7EC, 0xFF2E3A40, 0xFF59656C, 0xFF196F67, 0xFFCAEBE6),
        dark = Palette(0xFF2D353B, 0xFF21272C, 0xFFD3C6AA, 0xFF9EAAA1, 0xFF7FBBB3, 0xFF263636),
        font = InterFont,
        corner = 8.dp,
    )

internal val FlexokiLight =
    pack(
        light = Palette(0xFFFFFCF0, 0xFFF2EFE4, 0xFF100F0F, 0xFF65635E, 0xFF205EA6, 0xFFDBE9FC),
        dark = Palette(0xFF100F0F, 0xFF191816, 0xFFCECDC3, 0xFF8D8B86, 0xFF5691C4, 0xFF11212F),
        font = InterFont,
        corner = 6.dp,
        shadow = null,
    )

internal val Gruvbox =
    pack(
        light = Palette(0xFFFBF1C7, 0xFFF9F5D7, 0xFF3C3836, 0xFF6D6156, 0xFF276E61, 0xFFCFEAE3),
        dark = Palette(0xFF282828, 0xFF1E1E1E, 0xFFD4BE98, 0xFFBDAE93, 0xFF7DAEA3, 0xFF1E3530),
        font = InterFont,
        corner = 6.dp,
        shadow = WarmShadow,
    )

internal val Hackerman =
    pack(
        light = Palette(0xFFE9F4F7, 0xFFF4FAFC, 0xFF1B2133, 0xFF5F6389, 0xFF27743B, 0xFFD5EFD8),
        dark = Palette(0xFF0B0C16, 0xFF080910, 0xFFDDF7FF, 0xFF9BACC4, 0xFF82FB9C, 0xFF0A180C),
        font = JetBrainsMonoFont,
        corner = 4.dp,
        motion = ThemeMotion.TYPEWRITER,
        shadow = null,
    )

internal val Indigo =
    pack(
        light = Palette(0xFFF4F6FC, 0xFFFFFFFF, 0xFF172051, 0xFF566082, 0xFF4645CC, 0xFFDFDEFF),
        dark = Palette(0xFF0E1326, 0xFF161E3A, 0xFFF0F2FF, 0xFFB0B8DF, 0xFFA6B4FF, 0xFF2F3676),
        font = OutfitFont,
        corner = 10.dp,
        shadow = IndigoShadow,
    )

internal val JadeHorse =
    pack(
        light = Palette(0xFFEDF4EF, 0xFFF6FAF7, 0xFF142620, 0xFF4B675B, 0xFF296B54, 0xFFD2E4DA),
        dark = Palette(0xFF142620, 0xFF0F1E19, 0xFFDFEDE5, 0xFFA7C3B5, 0xFF8BCBB1, 0xFF2B5147),
        font = PoppinsFont,
        corner = 6.dp,
        motion = ThemeMotion.BOUNCE,
    )

internal val Kanagawa =
    pack(
        light = Palette(0xFFF1EDDB, 0xFFF7F5EA, 0xFF2C2C3A, 0xFF626154, 0xFF3F5E9E, 0xFFD5E0F4),
        dark = Palette(0xFF1F1F28, 0xFF17171E, 0xFFDCD7BA, 0xFF959385, 0xFF7E9CD8, 0xFF202736),
        font = InterFont,
        corner = 6.dp,
    )

internal val KanagawaDragon =
    pack(
        light = Palette(0xFFF5F0DF, 0xFFFCF7E7, 0xFF3A3627, 0xFF625D52, 0xFF884221, 0xFFF0DDB6),
        dark = Palette(0xFF1B1B19, 0xFF252522, 0xFFE1D8BE, 0xFFABA595, 0xFFD9A866, 0xFF44372B),
        font = OutfitFont,
        corner = 4.dp,
        motion = ThemeMotion.LIGHT,
        shadow = WarmShadow,
    )

internal val KanagawaLotus =
    pack(
        light = Palette(0xFFF7EFDA, 0xFFFDF9EB, 0xFF42372A, 0xFF655B55, 0xFF914358, 0xFFF1D5CB),
        dark = Palette(0xFF252022, 0xFF342A2B, 0xFFF1E2C7, 0xFFBAA597, 0xFFF7A4A8, 0xFF4B3034),
        font = PoppinsFont,
        corner = 10.dp,
        shadow = WarmShadow,
    )

internal val KanagawaWave =
    pack(
        light = Palette(0xFFF3F3EB, 0xFFFDFBF1, 0xFF20375C, 0xFF595C75, 0xFF2C5990, 0xFFD5EBEC),
        dark = Palette(0xFF181A2C, 0xFF1F2437, 0xFFE1DFC9, 0xFF9EACC3, 0xFF79C6CD, 0xFF203E54),
        font = InterFont,
        corner = 8.dp,
    )

internal val LastHorizon =
    pack(
        light = Palette(0xFFF7F2F1, 0xFFFCF9F8, 0xFF33282B, 0xFF6D6064, 0xFF865449, 0xFFF5DFDA),
        dark = Palette(0xFF0C0B0C, 0xFF090809, 0xFFFAFCFB, 0xFFCFD3CD, 0xFFB59790, 0xFF2B1C19),
        font = PoppinsFont,
        corner = 8.dp,
        shadow = WarmShadow,
    )

internal val Lumon =
    pack(
        light = Palette(0xFFECF5F9, 0xFFF2FCFF, 0xFF16242D, 0xFF506677, 0xFF28698C, 0xFFCFE8F7),
        dark = Palette(0xFF16242D, 0xFF101B21, 0xFFD6E2EE, 0xFF6FA4C9, 0xFF8BC9EB, 0xFF1A2C36),
        font = InterFont,
        corner = 4.dp,
        shadow = null,
    )

internal val Lupine =
    pack(
        light = Palette(0xFFFAFAFA, 0xFFFFFFFF, 0xFF212121, 0xFF606060, 0xFF2E5CD8, 0xFFDEE9FF),
        dark = Palette(0xFF141621, 0xFF0E101A, 0xFFDDDFEA, 0xFF9EA2B2, 0xFF6A97FD, 0xFF1B2135),
        font = OutfitFont,
        corner = 8.dp,
        motion = ThemeMotion.LIGHT,
    )

internal val MatteBlack =
    pack(
        light = Palette(0xFFEBEBEB, 0xFFF5F5F5, 0xFF1E1E1E, 0xFF636363, 0xFF8E5600, 0xFFF3E1D0),
        dark = Palette(0xFF121212, 0xFF0D0D0D, 0xFFBEBEBE, 0xFF8A8A8D, 0xFFE68E0D, 0xFF221609),
        font = InterFont,
        corner = 4.dp,
        shadow = null,
    )

internal val Meridian =
    pack(
        light = Palette(0xFFF5F6FA, 0xFFFFFFFF, 0xFF1B2236, 0xFF515C6C, 0xFF174DCB, 0xFFDFE7FF),
        dark = Palette(0xFF17191E, 0xFF21242C, 0xFFEAEFFD, 0xFF9FAAC3, 0xFF86A9FF, 0xFF223861),
        font = BodyFont,
        corner = 8.dp,
    )

internal val Miasma =
    pack(
        light = Palette(0xFFEEEBDD, 0xFFF7F5EA, 0xFF33332A, 0xFF626251, 0xFF5B6538, 0xFFDDE3C8),
        dark = Palette(0xFF222222, 0xFF1B1B1B, 0xFFC2C2B0, 0xFF949487, 0xFF929A6D, 0xFF242D1D),
        font = InterFont,
        corner = 6.dp,
        shadow = WarmShadow,
    )

internal val Minimal =
    pack(
        light = Palette(0xFFFAFAFA, 0xFFFFFFFF, 0xFF16181A, 0xFF575A5D, 0xFF282A31, 0xFFE2E3EA),
        dark = Palette(0xFF151617, 0xFF222326, 0xFFF1F2F4, 0xFFB2B4BF, 0xFFF1F2F4, 0xFF424549),
        font = BodyFont,
        corner = 4.dp,
        shadow = null,
    )

internal val Monokai =
    pack(
        light = Palette(0xFFFFF9E9, 0xFFFFFDF4, 0xFF2E2A31, 0xFF675765, 0xFFA81557, 0xFFF5E5C0),
        dark = Palette(0xFF22231F, 0xFF2C2D26, 0xFFF5F0DD, 0xFFC2BBA5, 0xFFACE252, 0xFF493045),
        font = JetBrainsMonoFont,
        corner = 4.dp,
        motion = ThemeMotion.TYPEWRITER,
    )

internal val Napster =
    pack(
        light = Palette(0xFFD9DADF, 0xFFFFFFFF, 0xFF161827, 0xFF4D4E5B, 0xFF142D8A, 0xFFFFE797),
        dark = Palette(0xFF181F30, 0xFF252C40, 0xFFFFFCEB, 0xFFC7CAD3, 0xFFFFDF59, 0xFF30467B),
        font = BodyFont,
        corner = 0.dp,
        shadow = RetroShadow,
    )

internal val Nightwalker =
    pack(
        light = Palette(0xFFEEF1FA, 0xFFF8FAFF, 0xFF1F203C, 0xFF515A78, 0xFF514AA8, 0xFFDBE4FE),
        dark = Palette(0xFF0F1325, 0xFF171D35, 0xFFE5EBFF, 0xFF96A5CE, 0xFF979CF7, 0xFF292F58),
        font = OutfitFont,
        corner = 8.dp,
        motion = ThemeMotion.LIGHT,
    )

internal val Nord =
    pack(
        light = Palette(0xFFE5E9F0, 0xFFD8DEE9, 0xFF2E3440, 0xFF4C566A, 0xFF415C64, 0xFFCBDAEA),
        dark = Palette(0xFF2E3440, 0xFF3B4252, 0xFFFEFFFF, 0xFFD8DEE9, 0xFFC9E3EA, 0xFF4A6181),
        font = InterFont,
        corner = 8.dp,
    )

internal val OneDark =
    pack(
        light = Palette(0xFFFAFAFA, 0xFFFFFFFF, 0xFF383A42, 0xFF505764, 0xFF376488, 0xFFE9DDF2),
        dark = Palette(0xFF282C34, 0xFF21252B, 0xFFCBD2DF, 0xFFADB3BE, 0xFF77BAF1, 0xFF474056),
        font = InterFont,
        corner = 6.dp,
    )

internal val OsakaJade =
    pack(
        light = Palette(0xFFF0F0E4, 0xFFF8F8EF, 0xFF1C3027, 0xFF55695D, 0xFF1C6A4C, 0xFFD1ECDE),
        dark = Palette(0xFF111C18, 0xFF0C1512, 0xFFC1C497, 0xFF9E9D88, 0xFF559779, 0xFF12241C),
        font = OutfitFont,
        corner = 6.dp,
    )

internal val Perpetuity =
    pack(
        light = Palette(0xFFE8F0F0, 0xFFF2F7F7, 0xFF0A4A55, 0xFF32696D, 0xFF016B73, 0xFFC9E5E7),
        dark = Palette(0xFF0A1A20, 0xFF0C2025, 0xFF4DE8E8, 0xFF55BFBF, 0xFF4DE8E8, 0xFF123841),
        font = JetBrainsMonoFont,
        corner = 2.dp,
        motion = ThemeMotion.TYPEWRITER,
        shadow = null,
    )

internal val Phosphor =
    pack(
        light = Palette(0xFFEEFAEF, 0xFFF9FFFA, 0xFF112E19, 0xFF326242, 0xFF056F30, 0xFFBFF0CD),
        dark = Palette(0xFF020A03, 0xFF031106, 0xFF2FFD70, 0xFF39B457, 0xFF2FFD70, 0xFF023614),
        font = JetBrainsMonoFont,
        corner = 0.dp,
        motion = ThemeMotion.TYPEWRITER,
        shadow = null,
    )

internal val Retro82 =
    pack(
        light = Palette(0xFFF7F0E2, 0xFFFCF8EF, 0xFF102238, 0xFF46696B, 0xFF9D4A0B, 0xFFFADEC9),
        dark = Palette(0xFF05182E, 0xFF031222, 0xFFF6DCAC, 0xFFA7C9C6, 0xFFFAA968, 0xFF321D0E),
        font = JetBrainsMonoFont,
        corner = 4.dp,
        motion = ThemeMotion.TYPEWRITER,
        shadow = RetroShadow,
    )

internal val Ristretto =
    pack(
        light = Palette(0xFFF7EEEB, 0xFFFDF7F5, 0xFF352929, 0xFF6D5F5F, 0xFFA44428, 0xFFF8DCD4),
        dark = Palette(0xFF2C2525, 0xFF211B1B, 0xFFE6D9DB, 0xFFC3B7B8, 0xFFF38D70, 0xFF3C2924),
        font = PoppinsFont,
        corner = 6.dp,
        shadow = WarmShadow,
    )

internal val RosePine =
    pack(
        light = Palette(0xFFFAF4ED, 0xFFFFFAF5, 0xFF4C476D, 0xFF686480, 0xFF267480, 0xFFE4F2F3),
        dark = Palette(0xFF1A1925, 0xFF22202D, 0xFFDDDCEE, 0xFFA19FB4, 0xFF77C6D4, 0xFF0F2B30),
        font = PoppinsFont,
        corner = 8.dp,
        shadow = WarmShadow,
    )

internal val Solitude =
    pack(
        light = Palette(0xFFEAEDEF, 0xFFF5F7F8, 0xFF272C30, 0xFF586167, 0xFF4C5E69, 0xFFD6E0E8),
        dark = Palette(0xFF101315, 0xFF0C0E10, 0xFFCACCCC, 0xFFA5AEB4, 0xFF818B91, 0xFF162127),
        font = InterFont,
        corner = 8.dp,
    )

internal val Spreadsheet =
    pack(
        light = Palette(0xFFFFFFFF, 0xFFFCFCFB, 0xFF252629, 0xFF646669, 0xFF247649, 0xFFDFF0E4),
        dark = Palette(0xFF1C1D1E, 0xFF232425, 0xFFE5E4E3, 0xFFA0A1A5, 0xFF70B089, 0xFF293A2F),
        font = BodyFont,
        corner = 4.dp,
        shadow = null,
    )

internal val SpreadsheetClassic =
    pack(
        light = Palette(0xFFFFFFFF, 0xFFECF2FC, 0xFF0B0B0B, 0xFF536379, 0xFF385FAB, 0xFFD5E2F6),
        dark = Palette(0xFF141E33, 0xFF212E4A, 0xFFFFFFF5, 0xFFBAC7DF, 0xFF97C0FF, 0xFF344B71),
        font = BodyFont,
        corner = 0.dp,
        shadow = RetroShadow,
    )

internal val Swizzin =
    pack(
        light = Palette(0xFFF0F9FD, 0xFFFEFFFF, 0xFF0A2A38, 0xFF3E6167, 0xFF006C83, 0xFFBDECF2),
        dark = Palette(0xFF0B212B, 0xFF102E3B, 0xFFD9F3F6, 0xFF95C1CD, 0xFF63D4E9, 0xFF15445A),
        font = OutfitFont,
        corner = 8.dp,
    )

internal val Tangerine =
    pack(
        light = Palette(0xFFE8EBED, 0xFFFFFFFF, 0xFF333333, 0xFF5C6371, 0xFFAA3E1F, 0xFFD6E4F0),
        dark = Palette(0xFF1C2433, 0xFF2A3040, 0xFFE5E5E5, 0xFFA6A6A6, 0xFFEC8F75, 0xFF2A3656),
        font = InterFont,
        corner = 12.dp,
        motion = ThemeMotion.BOUNCE,
        shadow = WarmShadow,
    )

internal val Terracotta =
    pack(
        light = Palette(0xFFFAF9F5, 0xFFFAF9F5, 0xFF3D3929, 0xFF666560, 0xFF9F4B2E, 0xFFE9E6DC),
        dark = Palette(0xFF262624, 0xFF262624, 0xFFC3C0B6, 0xFFB7B5A9, 0xFFDC8163, 0xFF1A1915),
        font = BodyFont,
        corner = 8.dp,
        shadow = WarmShadow,
    )

internal val TheKyle =
    pack(
        light = Palette(0xFFFFF5FB, 0xFFFFFFFF, 0xFF38132E, 0xFF70415D, 0xFFA80063, 0xFFFFDBF2),
        dark = Palette(0xFF220F22, 0xFF361531, 0xFFFFE2F6, 0xFFC49BAD, 0xFFFF74C7, 0xFF501F42),
        font = OutfitFont,
        corner = 12.dp,
        motion = ThemeMotion.BOUNCE,
    )

internal val Vantablack =
    pack(
        light = Palette(0xFFF2F2F2, 0xFFFAFAFA, 0xFF090909, 0xFF626262, 0xFF4D4D4D, 0xFFE1E1E1),
        dark = Palette(0xFF000000, 0xFF090909, 0xFFFFFFFF, 0xFF8F8F8F, 0xFF909090, 0xFF262626),
        font = InterFont,
        corner = 4.dp,
        shadow = null,
    )

internal val White =
    pack(
        light = Palette(0xFFFFFFFF, 0xFFF5F5F5, 0xFF000000, 0xFF5A5A5A, 0xFF606060, 0xFFE0E0E0),
        dark = Palette(0xFF1A1A1A, 0xFF141414, 0xFFE8E8E8, 0xFF9A9A9A, 0xFFC0C0C0, 0xFF262626),
        font = InterFont,
        corner = 4.dp,
        shadow = null,
    )
