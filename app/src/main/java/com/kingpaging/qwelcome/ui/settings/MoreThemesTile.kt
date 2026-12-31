@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.ui.theme.LocalDarkTheme

@Composable
internal fun MoreThemesTile(
    active: HelloTheme?,
    onChoose: (HelloTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val state = stringResource(if (expanded) R.string.state_expanded else R.string.state_collapsed)
    Box(modifier, propagateMinConstraints = true) {
        Surface(
            onClick = { expanded = true },
            modifier =
                Modifier.fillMaxWidth().semantics {
                    selected = active != null
                    stateDescription = state
                },
            shape = MaterialTheme.shapes.medium,
            color = colors.background,
            contentColor = colors.onBackground,
            border = if (active != null) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outline),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
            ) {
                TilePreview(active)
                Row(
                    modifier = Modifier.heightIn(min = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.appearance_more_themes),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.primary,
                    )
                }
            }
        }
        ThemeMenu(active, expanded, onDismiss = { expanded = false }, onChoose = onChoose)
    }
}

@Composable
private fun ThemeMenu(
    active: HelloTheme?,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onChoose: (HelloTheme) -> Unit,
) {
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    LaunchedEffect(expanded) { if (expanded) scroll.scrollTo(0) }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(304.dp).heightIn(max = 384.dp).selectableGroup(),
        scrollState = scroll,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
    ) {
        // The popup has its own window. Keep the same text scale as the screen that opened it.
        CompositionLocalProvider(LocalDensity provides density) {
            Text(
                pluralStringResource(R.plurals.appearance_theme_count, HelloTheme.more.size, HelloTheme.more.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
            HorizontalDivider()
            // Pin the current choice above the alphabetical list, even when reopening Settings.
            val choices = if (active == null) HelloTheme.more else listOf(active) + (HelloTheme.more - active)
            choices.forEach { choice ->
                ThemeOption(choice, choice == active) {
                    onDismiss()
                    onChoose(choice)
                }
            }
        }
    }
}

@Composable
private fun TilePreview(active: HelloTheme?) {
    Box(Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.Center) {
        if (active == null) {
            Box(Modifier.width(116.dp).height(76.dp)) {
                Swatch(HelloTheme.INDIGO, Modifier.align(Alignment.TopStart))
                Swatch(HelloTheme.EVERFOREST, Modifier.align(Alignment.Center))
                Swatch(HelloTheme.ROSE_PINE, Modifier.align(Alignment.BottomEnd))
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Swatch(active, Modifier.height(32.dp))
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).size(18.dp),
                    )
                }
                Text(
                    stringResource(active.nameResource),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ThemeOption(
    theme: HelloTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(if (isSelected) colors.primaryContainer else colors.surface)
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(theme)
        Text(
            stringResource(theme.nameResource),
            modifier = Modifier.weight(1f),
            color = colors.onSurface,
            style = theme.look.typography.titleSmall,
        )
        if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary)
    }
}

/** The page, text and two buttons in the same mode as the larger previews. */
@Composable
private fun Swatch(
    theme: HelloTheme,
    modifier: Modifier = Modifier,
) {
    val look = theme.look
    val colors = if (LocalDarkTheme.current) look.dark.scheme else look.light.scheme
    val shape = look.shapes.small
    Column(
        modifier =
            modifier
                .size(60.dp, 36.dp)
                .background(colors.background, shape)
                .border(1.dp, colors.outline, shape)
                .padding(8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.size(28.dp, 3.dp).background(colors.onBackground, shape))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f).height(12.dp).background(colors.primary, shape))
            Box(Modifier.size(12.dp).background(colors.primaryContainer, shape))
        }
    }
}
