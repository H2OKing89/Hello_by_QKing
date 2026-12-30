package com.kingpaging.qwelcome.viewmodel.templates

import androidx.lifecycle.SavedStateHandle
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.editConflict
import com.kingpaging.qwelcome.data.editVersion

private const val KEY_NAME = "editorName"
private const val KEY_CONTENT = "editorContent"
private const val KEY_VERSION = "editorOriginalVersion"
private const val KEY_REVISION = "editorRevision"
private const val KEY_CONFLICT = "editorShowConflict"
private const val KEY_DISCARD = "editorShowDiscardDialog"
private const val KEY_SAVED_ID = "editorSavedTemplateId"

/** Keep the two draft fields together. Never give an older draft the version read during recreation. */
internal class SavedTemplateDraft(
    private val handle: SavedStateHandle,
) {
    val templateId: String = checkNotNull(handle["templateId"])
    val originalVersion: String? get() = handle[KEY_VERSION]

    val hasDraft: Boolean get() = handle.get<String>(KEY_NAME) != null || handle.get<String>(KEY_CONTENT) != null
    private val revision: Int get() = handle[KEY_REVISION] ?: 0

    fun open(
        stored: Template?,
        reload: Boolean = false,
    ): TemplateEditorUiState {
        if (!reload && hasDraft) return restore(stored)

        val version = stored?.takeUnless { it.id == NEW_TEMPLATE_ID }?.editVersion()
        if (reload || version != originalVersion) {
            // A new text field prevents Compose from restoring the old text and its Undo history.
            handle[KEY_REVISION] = revision + 1
        }
        handle[KEY_VERSION] = version
        return TemplateEditorUiState(
            template = stored,
            isLoading = false,
            name = stored?.name.orEmpty(),
            contentText = stored?.content.orEmpty(),
            savedTemplateId = handle[KEY_SAVED_ID],
            revision = revision,
        )
    }

    private fun restore(stored: Template?): TemplateEditorUiState {
        val name = handle[KEY_NAME] ?: stored?.name.orEmpty()
        val content = handle[KEY_CONTENT] ?: stored?.content.orEmpty()
        val conflict = if (templateId == NEW_TEMPLATE_ID) null else stored.editConflict(originalVersion)
        return TemplateEditorUiState(
            template = stored ?: Template(id = templateId, name = name, content = content),
            isLoading = false,
            name = name,
            contentText = content,
            showDiscardDialog = handle[KEY_DISCARD] ?: false,
            savedTemplateId = handle[KEY_SAVED_ID],
            hasDetachedDraft = conflict != null,
            conflict = conflict.takeIf { handle.get<Boolean>(KEY_CONFLICT) == true },
            revision = revision,
        )
    }

    fun write(state: TemplateEditorUiState) {
        val dirty = state.isDirty
        handle[KEY_NAME] = state.name.takeIf { dirty }
        handle[KEY_CONTENT] = state.contentText.takeIf { dirty }
        handle[KEY_DISCARD] = state.showDiscardDialog
        handle[KEY_CONFLICT] = state.conflict != null
        handle[KEY_SAVED_ID] = state.savedTemplateId
    }
}
