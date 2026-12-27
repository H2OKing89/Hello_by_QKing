package com.kingpaging.qwelcome.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The colors of a theme in one mode, named by what they are for. [scheme] spreads them over the many roles of
 * Material, so that a new theme needs only this list. ThemeContrastTest checks that everything stays readable.
 *
 * @param raised a second surface, for example of a button that is switched off
 * @param soft behind the buttons in the bar at the top and what is in use
 * @param label behind words such as "New"
 * @param note behind calm information
 */
internal class ThemeColors(
    val background: Color,
    val surface: Color,
    val raised: Color,
    val border: Color,
    val fieldBorder: Color,
    val text: Color,
    val mutedText: Color,
    val primary: Color,
    val onPrimary: Color,
    val soft: Color,
    val onSoft: Color,
    val label: Color,
    val onLabel: Color,
    val info: Color,
    val note: Color,
    val error: Color,
    val errorSoft: Color,
    val success: Color,
) {
    fun scheme(isDark: Boolean): ColorScheme =
        (if (isDark) darkColorScheme() else lightColorScheme()).copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = soft,
            onPrimaryContainer = onSoft,
            secondary = info,
            onSecondary = background,
            secondaryContainer = label,
            onSecondaryContainer = onLabel,
            tertiary = info,
            onTertiary = background,
            tertiaryContainer = note,
            onTertiaryContainer = text,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = raised,
            onSurfaceVariant = mutedText,
            surfaceTint = primary,
            surfaceBright = surface,
            surfaceDim = raised,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = raised,
            surfaceContainerHighest = raised,
            outline = fieldBorder,
            outlineVariant = border,
            error = error,
            onError = background,
            errorContainer = errorSoft,
            onErrorContainer = text,
            inverseSurface = text,
            inverseOnSurface = background,
            inversePrimary = background,
            scrim = Color.Black,
        )
}

internal val AmberLight =
    ThemeColors(
        background = Color(0xFFFFFFFF),
        surface = Color(0xFFFFFFFF),
        raised = Color(0xFFF5F6F7),
        border = Color(0xFFE5E7EB),
        fieldBorder = Color(0xFF898B8D),
        text = Color(0xFF262626),
        mutedText = Color(0xFF686F7C),
        primary = Color(0xFF986207),
        onPrimary = Color(0xFFF2F2F2),
        soft = Color(0xFFFEF3E2),
        onSoft = Color(0xFF765010),
        label = Color(0xFFF5DCB0),
        onLabel = Color(0xFF262626),
        info = Color(0xFF1C5EA6),
        note = Color(0xFFE8EFF6),
        error = Color(0xFFB42318),
        errorSoft = Color(0xFFF8E9E8),
        success = Color(0xFF146C43),
    )

internal val AmberDark =
    ThemeColors(
        background = Color(0xFF171717),
        surface = Color(0xFF262626),
        raised = Color(0xFF2C2C2C),
        border = Color(0xFF404040),
        fieldBorder = Color(0xFF777777),
        text = Color(0xFFE5E5E5),
        mutedText = Color(0xFFADADAD),
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF000000),
        soft = Color(0xFF4F3E21),
        onSoft = Color(0xFFF0B34C),
        label = Color(0xFF684E22),
        onLabel = Color(0xFFE5E5E5),
        info = Color(0xFF8BB8F2),
        note = Color(0xFF363D47),
        error = Color(0xFFF59289),
        errorSoft = Color(0xFF473634),
        success = Color(0xFF63CD95),
    )

internal val TealLight =
    ThemeColors(
        background = Color(0xFFF0F3F8),
        surface = Color(0xFFFFFFFF),
        raised = Color(0xFFEEF2F8),
        border = Color(0xFFD4DCE9),
        fieldBorder = Color(0xFF78869C),
        text = Color(0xFF172033),
        mutedText = Color(0xFF536179),
        primary = Color(0xFF176D64),
        onPrimary = Color(0xFFFFFFFF),
        soft = Color(0xFFD8F3EC),
        onSoft = Color(0xFF176D64),
        label = Color(0xFFB9E3DA),
        onLabel = Color(0xFF172033),
        info = Color(0xFF165B9B),
        note = Color(0xFFE3EDF6),
        error = Color(0xFFA82539),
        errorSoft = Color(0xFFF7E4E7),
        success = Color(0xFF176B47),
    )

internal val TealDark =
    ThemeColors(
        background = Color(0xFF10141C),
        surface = Color(0xFF191F2B),
        raised = Color(0xFF222A39),
        border = Color(0xFF303A4B),
        fieldBorder = Color(0xFF738099),
        text = Color(0xFFEDF1F8),
        mutedText = Color(0xFFA2AEC0),
        primary = Color(0xFF62E2D0),
        onPrimary = Color(0xFF10141C),
        soft = Color(0xFF193D3B),
        onSoft = Color(0xFF62E2D0),
        label = Color(0xFF2A5F5A),
        onLabel = Color(0xFFEDF1F8),
        info = Color(0xFF95C5FB),
        note = Color(0xFF2A3648),
        error = Color(0xFFF9A0A7),
        errorSoft = Color(0xFF402A33),
        success = Color(0xFF79DCAE),
    )

internal val CyberpunkLight =
    ThemeColors(
        background = Color(0xFFF8F9FA),
        surface = Color(0xFFFFFFFF),
        raised = Color(0xFFF0F0FF),
        border = Color(0xFFDDE4E7),
        fieldBorder = Color(0xFF848889),
        text = Color(0xFF0C0C1D),
        mutedText = Color(0xFF0C0C1D),
        primary = Color(0xFFC20098),
        onPrimary = Color(0xFFFFFFFF),
        soft = Color(0xFFFBE0F5),
        onSoft = Color(0xFF8B0473),
        label = Color(0xFFEAA8E6),
        onLabel = Color(0xFF0C0C1D),
        info = Color(0xFF1C5EA6),
        note = Color(0xFFE8EFF6),
        error = Color(0xFFB42318),
        errorSoft = Color(0xFFF8E9E8),
        success = Color(0xFF146C43),
    )

internal val CyberpunkDark =
    ThemeColors(
        background = Color(0xFF0C0C1D),
        surface = Color(0xFF1E1E3F),
        raised = Color(0xFF252545),
        border = Color(0xFF2E2E5E),
        fieldBorder = Color(0xFF717192),
        text = Color(0xFFFCFDFF),
        mutedText = Color(0xFF9296B2),
        primary = Color(0xFFFF4AD8),
        onPrimary = Color(0xFF0C0C1D),
        soft = Color(0xFF4B185A),
        onSoft = Color(0xFFFE80E4),
        label = Color(0xFF661A6C),
        onLabel = Color(0xFFFCFDFF),
        info = Color(0xFF8BB8F2),
        note = Color(0xFF2F375C),
        error = Color(0xFFF4897F),
        errorSoft = Color(0xFF402F49),
        success = Color(0xFF63CD95),
    )

internal val BubblegumLight =
    ThemeColors(
        background = Color(0xFFF6E6EE),
        surface = Color(0xFFFDEDC9),
        raised = Color(0xFFB2E1EB),
        border = Color(0xFFD04F99),
        fieldBorder = Color(0xFF797979),
        text = Color(0xFF555555),
        mutedText = Color(0xFF5E5E5E),
        primary = Color(0xFF9E3773),
        onPrimary = Color(0xFFFFFFFF),
        soft = Color(0xFFF6D9C2),
        onSoft = Color(0xFF88406A),
        label = Color(0xFFB8B2D0),
        onLabel = Color(0xFF474747),
        info = Color(0xFF1C5EA6),
        note = Color(0xFFE7DFC6),
        error = Color(0xFFB42318),
        errorSoft = Color(0xFFF6D9B7),
        success = Color(0xFF146C43),
    )

internal val BubblegumDark =
    ThemeColors(
        background = Color(0xFF12242E),
        surface = Color(0xFF1C2E38),
        raised = Color(0xFF2F3236),
        border = Color(0xFF324859),
        fieldBorder = Color(0xFF737E85),
        text = Color(0xFFFFFEFE),
        mutedText = Color(0xFFE9B5C1),
        primary = Color(0xFFFBE2A7),
        onPrimary = Color(0xFF12242E),
        soft = Color(0xFF49524E),
        onSoft = Color(0xFFFCEAC1),
        label = Color(0xFF6C6758),
        onLabel = Color(0xFFFFFEFE),
        info = Color(0xFFA2C6F5),
        note = Color(0xFF2E4456),
        error = Color(0xFFF8B1AB),
        errorSoft = Color(0xFF3F3D43),
        success = Color(0xFF7AD5A5),
    )

internal val KitsuneLight =
    ThemeColors(
        background = Color(0xFFFBF7F9),
        surface = Color(0xFFF6F0F2),
        raised = Color(0xFFF0E4E9),
        border = Color(0xFFE3D2D9),
        fieldBorder = Color(0xFF878284),
        text = Color(0xFF20202B),
        mutedText = Color(0xFF62626F),
        primary = Color(0xFF9D4473),
        onPrimary = Color(0xFFFFFFFF),
        soft = Color(0xFFEFDDE5),
        onSoft = Color(0xFF78395D),
        label = Color(0xFFE0B8CC),
        onLabel = Color(0xFF20202B),
        info = Color(0xFF1C5EA6),
        note = Color(0xFFE0E1EA),
        error = Color(0xFFB42318),
        errorSoft = Color(0xFFEFDCDC),
        success = Color(0xFF146C43),
    )

internal val KitsuneDark =
    ThemeColors(
        background = Color(0xFF000000),
        surface = Color(0xFF030306),
        raised = Color(0xFF111116),
        border = Color(0xFF1C1C21),
        fieldBorder = Color(0xFF626265),
        text = Color(0xFFE4E4EB),
        mutedText = Color(0xFF8E8E95),
        primary = Color(0xFFE89DC0),
        onPrimary = Color(0xFF000000),
        soft = Color(0xFF31222B),
        onSoft = Color(0xFFE7B2CD),
        label = Color(0xFF523B49),
        onLabel = Color(0xFFE4E4EB),
        info = Color(0xFF8BB8F2),
        note = Color(0xFF19202C),
        error = Color(0xFFF4897F),
        errorSoft = Color(0xFF2A1819),
        success = Color(0xFF63CD95),
    )

internal val SynthwaveLight =
    ThemeColors(
        background = Color(0xFFFFFFFF),
        surface = Color(0xFFF7F2FB),
        raised = Color(0xFFEFE9F4),
        border = Color(0xFFE0D8E8),
        fieldBorder = Color(0xFF89848E),
        text = Color(0xFF2E1A47),
        mutedText = Color(0xFF6C5B84),
        primary = Color(0xFFB03573),
        onPrimary = Color(0xFFE6E4E9),
        soft = Color(0xFFF8DEF1),
        onSoft = Color(0xFF892D66),
        label = Color(0xFFF4BADD),
        onLabel = Color(0xFF2E1A47),
        info = Color(0xFF1C5EA6),
        note = Color(0xFFE1E3F3),
        error = Color(0xFFB42318),
        errorSoft = Color(0xFFF0DDE4),
        success = Color(0xFF146C43),
    )

internal val SynthwaveDark =
    ThemeColors(
        background = Color(0xFF1A092A),
        surface = Color(0xFF240D3A),
        raised = Color(0xFF2C1641),
        border = Color(0xFF3B1D5A),
        fieldBorder = Color(0xFF78638D),
        text = Color(0xFFF8F8F2),
        mutedText = Color(0xFFAA98B3),
        primary = Color(0xFFFF79C6),
        onPrimary = Color(0xFF1A092A),
        soft = Color(0xFF502356),
        onSoft = Color(0xFFFD9FD3),
        label = Color(0xFF6B3469),
        onLabel = Color(0xFFF8F8F2),
        info = Color(0xFF8BB8F2),
        note = Color(0xFF342857),
        error = Color(0xFFF4897F),
        errorSoft = Color(0xFF452145),
        success = Color(0xFF63CD95),
    )

internal val MatrixLight =
    ThemeColors(
        background = Color(0xFFFFFFFF),
        surface = Color(0xFFF8FEFA),
        raised = Color(0xFFE9F6ED),
        border = Color(0xFFC9F1CF),
        fieldBorder = Color(0xFF79917D),
        text = Color(0xFF05140A),
        mutedText = Color(0xFF14532D),
        primary = Color(0xFF117A38),
        onPrimary = Color(0xFFEBECEB),
        soft = Color(0xFFDDF3E5),
        onSoft = Color(0xFF0D5B2A),
        label = Color(0xFFAADDBC),
        onLabel = Color(0xFF05140A),
        info = Color(0xFF1C5EA6),
        note = Color(0xFFE2EEF2),
        error = Color(0xFFB42318),
        errorSoft = Color(0xFFF1E8E3),
        success = Color(0xFF146C43),
    )

internal val MatrixDark =
    ThemeColors(
        background = Color(0xFF020604),
        surface = Color(0xFF05140A),
        raised = Color(0xFF0D2818),
        border = Color(0xFF0A3B19),
        fieldBorder = Color(0xFF54765E),
        text = Color(0xFFC7F9CC),
        mutedText = Color(0xFFA0E8AF),
        primary = Color(0xFF39FF14),
        onPrimary = Color(0xFF020604),
        soft = Color(0xFF0F430C),
        onSoft = Color(0xFF64FD4B),
        label = Color(0xFF1A6917),
        onLabel = Color(0xFFC7F9CC),
        info = Color(0xFF8BB8F2),
        note = Color(0xFF1A2E2F),
        error = Color(0xFFF4897F),
        errorSoft = Color(0xFF2B271D),
        success = Color(0xFF63CD95),
    )

internal val TokyoNightLight =
    ThemeColors(
        background = Color(0xFFE1E2E7),
        surface = Color(0xFFF1F1F5),
        raised = Color(0xFFCDD0E0),
        border = Color(0xFFAEB4D2),
        fieldBorder = Color(0xFF6F7386),
        text = Color(0xFF2A51AB),
        mutedText = Color(0xFF50567C),
        primary = Color(0xFF1355AD),
        onPrimary = Color(0xFFFFFFFF),
        soft = Color(0xFFD7E0F1),
        onSoft = Color(0xFF1A54AC),
        label = Color(0xFF96B1DC),
        onLabel = Color(0xFF203E84),
        info = Color(0xFF1B5A9F),
        note = Color(0xFFDCE2ED),
        error = Color(0xFFAB2117),
        errorSoft = Color(0xFFEBDCDF),
        success = Color(0xFF13663F),
    )

internal val TokyoNightDark =
    ThemeColors(
        background = Color(0xFF1A1B26),
        surface = Color(0xFF24283B),
        raised = Color(0xFF292E42),
        border = Color(0xFF3B4261),
        fieldBorder = Color(0xFF74798F),
        text = Color(0xFFC0CAF5),
        mutedText = Color(0xFFA9B1D6),
        primary = Color(0xFF8AADF8),
        onPrimary = Color(0xFF16161E),
        soft = Color(0xFF354061),
        onSoft = Color(0xFF9AB6F7),
        label = Color(0xFF415178),
        onLabel = Color(0xFFC0CAF5),
        info = Color(0xFF8BB8F2),
        note = Color(0xFF343F58),
        error = Color(0xFFF5948B),
        errorSoft = Color(0xFF453846),
        success = Color(0xFF63CD95),
    )
