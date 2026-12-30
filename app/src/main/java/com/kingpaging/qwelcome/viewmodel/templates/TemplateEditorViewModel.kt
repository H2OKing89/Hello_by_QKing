package com.kingpaging.qwelcome.viewmodel.templates

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateEditConflict
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.data.takeCodePoints
import com.kingpaging.qwelcome.data.trimTemplateName
import com.kingpaging.qwelcome.util.ResourceProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "TemplateEditorViewModel"

data class TemplateEditorUiState(
    val template: Template? = null,
    val isLoading: Boolean = true,
    val name: String = "",
    val contentText: String = "",
    val nameError: Int? = null,
    val contentError: String? = null,
    val showDiscardDialog: Boolean = false,
    /** What was stored. A state and not an event, because the app may be in the background when storing ends. */
    val savedTemplateId: String? = null,
    val isSaving: Boolean = false,
    val loadFailed: Boolean = false,
    val hasDetachedDraft: Boolean = false,
    val conflict: TemplateEditConflict? = null,
    val revision: Int = 0,
) {
    val isDirty: Boolean
        get() = hasDetachedDraft || (template != null && (name != template.name || contentText != template.content))

    val isSaveCompleted: Boolean get() = savedTemplateId != null
    val acceptsAction: Boolean get() = !isSaving && !isSaveCompleted
}

sealed class TemplateEditorEvent {
    data object SaveBlocked : TemplateEditorEvent()

    data class Error(
        val message: String,
    ) : TemplateEditorEvent()
}

@Suppress("TooManyFunctions", "TooGenericExceptionCaught")
class TemplateEditorViewModel(
    savedStateHandle: SavedStateHandle,
    private val settingsStore: SettingsStore,
    private val resourceProvider: ResourceProvider,
) : ViewModel() {
    private val draft = SavedTemplateDraft(savedStateHandle)
    private val templateId = draft.templateId

    private val _uiState = MutableStateFlow(TemplateEditorUiState())
    val uiState: StateFlow<TemplateEditorUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TemplateEditorEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<TemplateEditorEvent> = _events.asSharedFlow()

    init {
        load()
    }

    fun retryLoad() {
        if (_uiState.value.loadFailed) load()
    }

    private fun load() {
        _uiState.value = TemplateEditorUiState()
        viewModelScope.launch {
            try {
                val template =
                    if (templateId == NEW_TEMPLATE_ID) {
                        Template(id = NEW_TEMPLATE_ID, name = "", content = settingsStore.defaultTemplateContent)
                    } else {
                        settingsStore.getTemplate(templateId)
                    }
                showTemplate(template)
            } catch (_: IOException) {
                _uiState.value =
                    TemplateEditorUiState(isLoading = false, loadFailed = true, hasDetachedDraft = draft.hasDraft)
            }
        }
    }

    /** A failed read cannot confirm deletion. Let the user work on their draft until Save can check again. */
    fun continueDraft() {
        if (!_uiState.value.loadFailed || !draft.hasDraft) return
        val state = draft.open(stored = null)
        show(state.copy(conflict = null, contentError = problemsIn(state.contentText)))
    }

    private fun showTemplate(
        template: Template?,
        reload: Boolean = false,
    ) {
        val state = draft.open(template, reload)
        show(state.copy(contentError = problemsIn(state.contentText)))
    }

    private fun show(state: TemplateEditorUiState) {
        draft.write(state)
        _uiState.value = state
    }

    fun updateName(name: String) {
        show(_uiState.value.copy(name = name.takeCodePoints(), nameError = null))
    }

    fun updateContent(content: String) {
        val state = _uiState.value
        if (content != state.contentText) show(state.copy(contentText = content, contentError = problemsIn(content)))
    }

    fun setNameError(nameError: Int?) {
        _uiState.update { it.copy(nameError = nameError) }
    }

    fun toggleDiscardDialog(show: Boolean = !_uiState.value.showDiscardDialog) {
        show(_uiState.value.copy(showDiscardDialog = show))
    }

    fun createTemplate(
        name: String,
        content: String,
    ) {
        if (templateId != NEW_TEMPLATE_ID || !canSave(name, content)) return
        runAction(R.string.error_template_create_failed) {
            val template = Template.create(name.trimTemplateName(), content)
            settingsStore.saveTemplate(template)
            markSaved(template.id)
        }
    }

    fun updateTemplate(
        name: String,
        content: String,
    ) {
        val state = _uiState.value
        if (templateId == NEW_TEMPLATE_ID || state.conflict != null || !canSave(name, content)) return
        // Capture both fields even if the last text change has not reached the editor's snapshotFlow yet.
        show(state.copy(name = name, contentText = content))
        runAction(R.string.error_template_update_failed) {
            if (state.template == null) {
                emitError(R.string.error_template_update_failed)
                return@runAction
            }
            val conflict = settingsStore.saveTemplateEdit(templateId, draft.originalVersion, name, content)
            if (conflict == null) {
                markSaved(templateId)
            } else {
                showConflict(conflict)
            }
        }
    }

    fun keepEditing() {
        val state = _uiState.value
        if (!state.isSaving) show(state.copy(conflict = null))
    }

    fun saveAsCopy() {
        val state = _uiState.value
        if (state.conflict == null || !canSave(state.name, state.contentText)) return
        runAction(R.string.error_template_create_failed) {
            markSaved(settingsStore.saveTemplateCopy(state.name, state.contentText))
        }
    }

    fun reloadTemplate() {
        val state = _uiState.value
        if (state.conflict == null || state.conflict == TemplateEditConflict.DELETED) return
        runAction(R.string.error_template_reload_failed) {
            val latest = settingsStore.getTemplate(templateId)
            if (latest == null) {
                showConflict(TemplateEditConflict.DELETED)
            } else {
                showTemplate(latest, reload = true)
            }
        }
    }

    private suspend fun showConflict(conflict: TemplateEditConflict) {
        show(_uiState.value.copy(conflict = conflict, hasDetachedDraft = true))
        _events.emit(TemplateEditorEvent.SaveBlocked)
    }

    private fun runAction(
        failure: Int,
        action: suspend () -> Unit,
    ) {
        val state = _uiState.value
        if (!state.acceptsAction) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.e(TAG, "Template action failed: ${exception.javaClass.simpleName}")
                emitError(failure)
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun canSave(
        name: String,
        content: String,
    ): Boolean {
        val state = _uiState.value
        return when {
            state.isLoading || state.loadFailed || !state.acceptsAction -> false
            name.isBlank() -> {
                setNameError(R.string.error_name_required)
                false
            }
            else -> validateContent(content)
        }
    }

    private fun validateContent(content: String): Boolean {
        val message = problemsIn(content) ?: return true
        _uiState.update { it.copy(contentError = message) }
        viewModelScope.launch { _events.emit(TemplateEditorEvent.Error(message)) }
        return false
    }

    private fun problemsIn(content: String): String? =
        TemplateProblems.of(content).takeUnless { it.isEmpty }?.describe(resourceProvider)

    private fun markSaved(id: String) {
        show(_uiState.value.copy(savedTemplateId = id, conflict = null))
    }

    private suspend fun emitError(messageResId: Int) {
        _events.emit(TemplateEditorEvent.Error(resourceProvider.getString(messageResId)))
    }
}
