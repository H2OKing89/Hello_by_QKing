@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.TemplateEditConflict
import com.kingpaging.qwelcome.ui.components.HelloButton
import com.kingpaging.qwelcome.ui.components.HelloButtonStyle

@Composable
internal fun TemplateConflictContent(
    conflict: TemplateEditConflict,
    busy: Boolean,
    onSaveCopy: () -> Unit,
    onReload: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    val (title, message) =
        when (conflict) {
            TemplateEditConflict.CHANGED -> R.string.editor_changed_title to R.string.editor_changed_body
            TemplateEditConflict.DELETED -> R.string.editor_deleted_title to R.string.editor_deleted_body
            TemplateEditConflict.UNVERIFIED -> R.string.editor_unverified_title to R.string.editor_unverified_body
        }
    val heading = stringResource(title)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.imePadding().semantics { paneTitle = heading },
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surface,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(heading, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
            HelloButton(onSaveCopy, Modifier.fillMaxWidth(), enabled = !busy) {
                Text(stringResource(R.string.action_save_template_copy))
            }
            if (conflict != TemplateEditConflict.DELETED) {
                HelloButton(
                    onReload,
                    Modifier.fillMaxWidth(),
                    color = colors.error,
                    enabled = !busy,
                    style = HelloButtonStyle.SECONDARY,
                ) {
                    Text(stringResource(R.string.action_reload_template))
                }
            }
            HelloButton(onKeepEditing, Modifier.fillMaxWidth(), enabled = !busy, style = HelloButtonStyle.TERTIARY) {
                Text(stringResource(R.string.action_keep_editing))
            }
        }
    }
}

@Composable
internal fun TemplateLoadError(
    hasDraft: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.imePadding(),
        onDismissRequest = onDismiss,
        text = { Text(stringResource(R.string.error_template_load_failed)) },
        confirmButton = { HelloButton(onRetry) { Text(stringResource(R.string.startup_retry)) } },
        dismissButton = {
            HelloButton(onDismiss, style = HelloButtonStyle.TERTIARY) {
                Text(stringResource(if (hasDraft) R.string.action_keep_editing else R.string.action_close))
            }
        },
    )
}
