@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.ui.components.HelloButton

private const val SEARCH_AFTER = 5
internal const val SHARE_LIST_TAG = "share_template_list"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareTemplatesSheet(
    templates: List<Template>,
    openedForId: String,
    onShareAsFile: (List<String>) -> Unit,
    onShareAsText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // The modal owns a separate window. Keep its saved choices with the library during recreation.
    val contentState = rememberSaveableStateHolder()
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        contentState.SaveableStateProvider(openedForId) {
            Column(Modifier.imePadding()) {
                ShareTemplatesContent(templates, openedForId, onShareAsFile, onShareAsText, onDismiss)
            }
        }
    }
}

@Composable
internal fun ShareTemplatesContent(
    templates: List<Template>,
    openedForId: String,
    onShareAsFile: (List<String>) -> Unit,
    onShareAsText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val eligible =
        remember(templates) {
            templates.filter { TemplateProblems.of(it.content).isEmpty }.mapTo(linkedSetOf()) { it.id }
        }
    var checked by rememberSaveable(openedForId) { mutableStateOf(listOf(openedForId)) }
    var query by rememberSaveable(openedForId) { mutableStateOf("") }
    var previewId by rememberSaveable(openedForId) { mutableStateOf<String?>(null) }
    val names = templateDetailNames()
    // Start with the template whose menu opened the sheet. Checking more rows never rearranges them.
    val ordered = remember(templates, openedForId) { templates.sortedByDescending { it.id == openedForId } }
    val results = remember(ordered, query, names) { ordered.filter { it.matchesLibraryQuery(query, names) } }
    // Keep library order and recheck availability even when a row is hidden by search.
    val chosen = eligible.intersect(checked.toSet())
    val hidden = chosen.size - results.count { it.id in chosen }
    LaunchedEffect(eligible) { checked = checked.filter { it in eligible } }

    val listState = rememberLazyListState()
    val searchable = templates.size > SEARCH_AFTER || query.isNotEmpty()
    ShareLayout(
        state = listState,
        fill = searchable,
        header = { compact ->
            ShareHeading(searchable, compact, query, onDismiss) {
                query = it
                listState.requestScrollToItem(0)
            }
        },
        count = { SelectionCount(chosen.size, hidden) },
        actions = { compact -> ShareActions(chosen.toList(), compact, onShareAsFile, onShareAsText) },
    ) {
        if (results.isEmpty()) {
            item {
                Text(
                    stringResource(if (templates.isEmpty()) R.string.share_no_templates else R.string.share_no_matches),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(results, key = { "template:${it.id}" }) { template ->
            ShareableTemplate(
                template = template,
                selected = template.id in chosen,
                enabled = template.id in eligible,
                onToggle = { checked = if (it) checked + template.id else checked - template.id },
                onPreview = { previewId = template.id },
            )
        }
    }
    templates.firstOrNull { it.id == previewId }?.let { template ->
        SharePreview(template, onDismiss = { previewId = null })
    }
}

/** Dock only when the measured heading and actions leave room for three 48 dp rows and their gaps. */
@Composable
private fun ShareLayout(
    state: LazyListState,
    fill: Boolean,
    header: @Composable (Boolean) -> Unit,
    count: @Composable () -> Unit,
    actions: @Composable (Boolean) -> Unit,
    rows: LazyListScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        var headingHeight by remember { mutableIntStateOf(0) }
        var countHeight by remember { mutableIntStateOf(0) }
        var actionsHeight by remember { mutableIntStateOf(0) }
        val compact = maxWidth / LocalDensity.current.fontScale < 300.dp
        val room = constraints.maxHeight - headingHeight - countHeight - actionsHeight
        val dock = room >= with(LocalDensity.current) { 156.dp.roundToPx() }
        val bar = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
        val selection: @Composable () -> Unit = {
            Column(bar.onSizeChanged { countHeight = it.height }) { count() }
        }
        val footer: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().onSizeChanged { actionsHeight = it.height }) { actions(compact) }
        }
        Column {
            ShareList(
                state = state,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = fill).testTag(SHARE_LIST_TAG),
                heading = { Column(bar.onSizeChanged { headingHeight = it.height }) { header(compact) } },
            ) {
                // Keep the same search field when the keyboard opens. In a short window the
                // count takes its place as the sticky header once the heading scrolls away.
                if (!dock) stickyHeader(key = "selection") { selection() }
                rows()
                if (!dock) item(key = "actions") { footer() }
            }
            if (dock) {
                selection()
                footer()
            }
        }
    }
}

/** Search is inside the pinned heading. Compose can try to scroll that heading above the start
 * of the list to reveal its own field. The sheet would take the unused scroll as a downward drag. */
@Composable
private fun ShareList(
    state: LazyListState,
    modifier: Modifier,
    heading: @Composable () -> Unit,
    rows: LazyListScope.() -> Unit,
) {
    val standard = LocalBringIntoViewSpec.current
    val listScroll =
        remember(state, standard) {
            object : BringIntoViewSpec by standard {
                override fun calculateScrollDistance(
                    offset: Float,
                    size: Float,
                    containerSize: Float,
                ): Float {
                    val distance = standard.calculateScrollDistance(offset, size, containerSize)
                    return if (distance < 0f && !state.canScrollBackward) 0f else distance
                }
            }
        }
    CompositionLocalProvider(LocalBringIntoViewSpec provides listScroll) {
        LazyColumn(state = state, modifier = modifier) {
            stickyHeader(key = "heading") {
                // The search field still scrolls its own text horizontally.
                CompositionLocalProvider(LocalBringIntoViewSpec provides standard) { heading() }
            }
            rows()
        }
    }
}

@Composable
private fun ShareableTemplate(
    template: Template,
    selected: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onPreview: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .clip(MaterialTheme.shapes.small)
                .background(if (selected) colors.primaryContainer else colors.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = onToggle)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = selected, enabled = enabled, onCheckedChange = null)
            Column {
                Text(
                    template.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                )
                if (!enabled) ShareHint(R.string.share_needs_fixing)
            }
        }
        IconButton(onClick = onPreview) {
            Icon(
                Icons.Default.Visibility,
                contentDescription = stringResource(R.string.content_desc_preview_named_template, template.name),
                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Read-only inspection keeps the list and its focus in place underneath. */
@Composable
private fun SharePreview(
    template: Template,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    template.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(readableTemplate(template.content), style = MaterialTheme.typography.bodyLarge)
            }
        },
        confirmButton = { HelloButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
