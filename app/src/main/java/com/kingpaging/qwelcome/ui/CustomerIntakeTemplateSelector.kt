@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.HelloButton
import com.kingpaging.qwelcome.ui.components.HelloButtonStyle
import com.kingpaging.qwelcome.ui.components.NeonDropdownMenuBox
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionUiState

@Suppress("LongMethod", "LongParameterList")
@Composable
internal fun CustomerIntakeTemplateSelector(
    templateUiState: TemplateSelectionUiState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPasteTemplate: () -> Unit,
    onTemplateSelected: (String) -> Unit,
    onManageTemplates: () -> Unit,
    onReloadTemplates: () -> Unit,
) {
    if (templateUiState.hasLoadError) {
        TemplateLoadError(onReloadTemplates)
        return
    }
    if (templateUiState.templates.isEmpty()) return

    val activeTemplate = templateUiState.activeTemplate
    val otherTemplates = templateUiState.templates.filterNot { it.id == activeTemplate?.id }
    val menuTemplates = listOfNotNull(activeTemplate) + otherTemplates
    // Reopening the picker starts at its actions, even after scrolling down on the previous visit.
    val menuScroll = key(expanded) { rememberScrollState() }

    NeonDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { onExpandedChange(it) },
        selectedText = activeTemplate?.name ?: stringResource(R.string.error_template_not_found),
        label = { Text(stringResource(R.string.label_template)) },
        modifier = Modifier.fillMaxWidth(),
        scrollState = menuScroll,
    ) {
        // First, because below a long list nobody would see it. Shared messages name this entry.
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.action_paste_template),
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            onClick = onPasteTemplate,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.action_manage_templates),
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            onClick = onManageTemplates,
        )

        HorizontalDivider()

        menuTemplates.forEach { template ->
            key(template.id) {
                val isActive = template.id == activeTemplate?.id
                DropdownMenuItem(
                    text = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Two lines, or the "(2)" that tells two templates apart is cut off.
                            Text(
                                template.name,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isActive) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    onClick = { onTemplateSelected(template.id) },
                    modifier = Modifier.semantics { selected = isActive },
                )
            }
        }
    }
}

@Composable
private fun TemplateLoadError(onReloadTemplates: () -> Unit) {
    Column {
        Text(
            stringResource(R.string.error_intake_templates_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        HelloButton(onClick = onReloadTemplates, style = HelloButtonStyle.TERTIARY) {
            Text(stringResource(R.string.action_reload_templates))
        }
    }
}
