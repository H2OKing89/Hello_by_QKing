@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.ui.theme.LocalDarkTheme
import com.kingpaging.qwelcome.ui.theme.LocalThemeSpread
import com.kingpaging.qwelcome.ui.theme.cardShadow

private const val LARGE_TEXT_SCALE = 1.5f

// The last slot opens the menu and doubles as the preview for a choice from it.
private val tiles = HelloTheme.featured + listOf(null)

/** Every tap changes the whole app at once, so there is nothing to save. */
@Composable
internal fun SettingsAppearanceSection(
    appearance: Appearance,
    onSetMode: (AppearanceMode) -> Unit,
    onSetTheme: (HelloTheme) -> Unit,
) {
    ModeChoice(appearance.mode, onSetMode)
    val current = HelloTheme.byId(appearance.themeId)
    val spread = LocalThemeSpread.current
    DisposableEffect(spread) {
        spread?.onPageOpened()
        onDispose { spread?.onPageClosed() }
    }
    val columns = if (LocalDensity.current.fontScale >= LARGE_TEXT_SCALE) 1 else 2
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tiles.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { theme ->
                    var place by remember { mutableStateOf(Offset.Zero) }
                    val tile =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { place = it.boundsInWindow().center }
                    val choose = { choice: HelloTheme ->
                        if (choice != current) spread?.startFrom(place)
                        onSetTheme(choice)
                    }
                    if (theme == null) {
                        MoreThemesTile(
                            active = current.takeIf { it in HelloTheme.more },
                            onChoose = choose,
                            modifier = tile,
                        )
                    } else {
                        CyberpunkTheme(theme = theme, darkTheme = LocalDarkTheme.current) {
                            ThemeTile(
                                name = stringResource(theme.nameResource),
                                isSelected = theme == current,
                                onClick = { choose(theme) },
                                modifier = tile,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChoice(
    current: AppearanceMode,
    onSetMode: (AppearanceMode) -> Unit,
) {
    val modes = AppearanceMode.entries
    val spread = LocalThemeSpread.current
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        modes.forEachIndexed { index, mode ->
            var place by remember { mutableStateOf(Offset.Zero) }
            SegmentedButton(
                selected = mode == current,
                onClick = {
                    if (mode != current) spread?.startFrom(place)
                    onSetMode(mode)
                },
                shape =
                    SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = modes.size,
                        baseShape = MaterialTheme.shapes.small,
                    ),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                icon = {},
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .onGloballyPositioned { place = it.boundsInWindow().center },
            ) {
                Text(stringResource(mode.nameResource))
            }
        }
    }
}

private val AppearanceMode.nameResource: Int
    @StringRes get() =
        when (this) {
            AppearanceMode.SYSTEM -> R.string.appearance_system
            AppearanceMode.LIGHT -> R.string.appearance_light
            AppearanceMode.DARK -> R.string.appearance_dark
        }

/** Drawn in the theme it stands for. */
@Composable
private fun ThemeTile(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Surface(
        modifier =
            modifier
                .clip(shape)
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
        shape = shape,
        color = colors.background,
        contentColor = colors.onBackground,
        border = if (isSelected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outline),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
        ) {
            TinyForm()
            Row(
                modifier = Modifier.heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (isSelected) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** A card with a field and two buttons, like the form the app is about. */
@Composable
private fun TinyForm() {
    val colors = MaterialTheme.colorScheme
    val card = MaterialTheme.shapes.medium
    val control = MaterialTheme.shapes.small
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .cardShadow(card)
                .background(colors.surface, card)
                .border(1.dp, colors.outlineVariant, card)
                .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(24.dp).border(1.dp, colors.outline, control),
            contentAlignment = Alignment.CenterStart,
        ) {
            Line(48.dp, colors.onSurfaceVariant, Modifier.padding(start = 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TinyButton(colors.primary, colors.onPrimary, Modifier.weight(1f))
            TinyButton(colors.primaryContainer, colors.onPrimaryContainer, Modifier.width(32.dp))
        }
    }
}

@Composable
private fun TinyButton(
    color: Color,
    contentColor: Color,
    modifier: Modifier,
) {
    Box(
        modifier = modifier.height(24.dp).background(color, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Line(16.dp, contentColor)
    }
}

/** Stands for a word. */
@Composable
private fun Line(
    width: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) = Box(modifier.size(width, 3.dp).background(color))
