@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.HelloButton
import com.kingpaging.qwelcome.ui.components.HelloButtonStyle

@Composable
internal fun ShareHeading(
    searchable: Boolean,
    compact: Boolean,
    query: String,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.share_templates_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
        }
    }
    ShareHint(R.string.share_templates_hint, Modifier.padding(horizontal = 16.dp))
    if (searchable) {
        TemplateSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onClear = { onQueryChange("") },
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp),
            placeholder = stringResource(if (compact) R.string.share_search_short else R.string.label_search_templates),
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun ShareActions(
    selected: List<String>,
    compact: Boolean,
    onShareAsFile: (List<String>) -> Unit,
    onShareAsText: (String) -> Unit,
) {
    val count = selected.size
    val padding = PaddingValues(horizontal = if (compact) 8.dp else 16.dp, vertical = 12.dp)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HelloButton(
            onClick = { onShareAsFile(selected) },
            enabled = count > 0,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = padding,
        ) {
            if (!compact) {
                Icon(Icons.Outlined.Description, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(pluralStringResource(R.plurals.share_as_file, maxOf(count, 1), count), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(4.dp))
        ShareHint(R.string.share_as_file_hint, centered = true)
        Spacer(Modifier.height(8.dp))
        HelloButton(
            onClick = { selected.singleOrNull()?.let(onShareAsText) },
            enabled = count == 1,
            style = HelloButtonStyle.SECONDARY,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = padding,
        ) {
            if (!compact) {
                Icon(Icons.AutoMirrored.Outlined.Chat, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(R.string.share_as_text), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(4.dp))
        ShareHint(if (count == 1) R.string.share_as_text_hint else R.string.share_as_text_one, centered = true)
    }
}

@Composable
internal fun SelectionCount(
    count: Int,
    hidden: Int,
) {
    HorizontalDivider()
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            pluralStringResource(R.plurals.share_selected_count, count, count),
            style = MaterialTheme.typography.titleMedium,
        )
        if (hidden > 0) {
            Text(
                pluralStringResource(R.plurals.share_hidden_count, hidden, hidden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ShareHint(
    @StringRes text: Int,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    Text(
        stringResource(text),
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
    )
}
