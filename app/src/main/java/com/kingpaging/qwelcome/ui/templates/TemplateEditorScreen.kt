package com.kingpaging.qwelcome.ui.templates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.window.Dialog
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorUiState

@Suppress("FunctionNaming", "LongParameterList")
@Composable
fun TemplateEditorScreen(
    editorUiState: TemplateEditorUiState,
    onCreate: (name: String, content: String) -> Unit,
    onUpdate: (name: String, content: String) -> Unit,
    onCancelEditing: () -> Unit,
    onNameChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onNameErrorChange: (Int?) -> Unit,
    onToggleDiscardDialog: (Boolean) -> Unit,
    onSaveCopy: () -> Unit,
    onReload: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    val template = editorUiState.template ?: return
    key(template.id, editorUiState.revision) {
        TemplateEditorContent(
            template = template,
            editorUiState = editorUiState,
            onCreate = onCreate,
            onUpdate = onUpdate,
            onCancelEditing = onCancelEditing,
            onNameChange = onNameChange,
            onContentChange = onContentChange,
            onNameErrorChange = onNameErrorChange,
            onToggleDiscardDialog = onToggleDiscardDialog,
        )
    }
    editorUiState.conflict?.let { conflict ->
        val busy = editorUiState.isSaving
        Dialog(onDismissRequest = { if (!busy) onKeepEditing() }) {
            TemplateConflictContent(conflict, busy, onSaveCopy, onReload, onKeepEditing)
        }
    }
}
