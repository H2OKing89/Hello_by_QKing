package com.kingpaging.qwelcome.ui.templates

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.ui.EventEmission
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorEvent
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorViewModel
import kotlinx.coroutines.flow.map

@Suppress("FunctionNaming", "LocalContextGetResourceValueCall", "LongMethod")
@Composable
fun TemplateEditorRoute(
    viewModel: TemplateEditorViewModel,
    onBack: () -> Unit,
    onSaved: (templateId: String, isNew: Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val editorUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val eventEmission by remember(viewModel) {
        viewModel.events.map(::EventEmission)
    }.collectAsStateWithLifecycle(initialValue = null)
    val template = editorUiState.template

    val hasNavigatedBack = remember { mutableStateOf(false) }
    val safeNavigate: () -> Unit =
        remember(onBack) {
            {
                if (!hasNavigatedBack.value) {
                    hasNavigatedBack.value = true
                    onBack()
                }
            }
        }

    if (template == null) {
        if (editorUiState.loadFailed) {
            val hasDraft = editorUiState.hasDetachedDraft
            TemplateLoadError(
                hasDraft = hasDraft,
                onRetry = viewModel::retryLoad,
                onDismiss = if (hasDraft) viewModel::continueDraft else safeNavigate,
            )
        } else if (!editorUiState.isLoading) {
            LaunchedEffect(Unit) { safeNavigate() }
        }
        return
    }

    LaunchedEffect(eventEmission) {
        eventEmission?.event?.let { event ->
            when (event) {
                TemplateEditorEvent.SaveBlocked -> haptic.failed()
                is TemplateEditorEvent.Error -> {
                    haptic.failed()
                    Toast
                        .makeText(
                            context,
                            event.message,
                            Toast.LENGTH_LONG,
                        ).show()
                }
            }
        }
    }

    LaunchedEffect(editorUiState.savedTemplateId) {
        editorUiState.savedTemplateId?.let { id ->
            onSaved(id, template.id != id)
            safeNavigate()
        }
    }

    TemplateEditorScreen(
        editorUiState = editorUiState,
        onCreate = viewModel::createTemplate,
        onUpdate = viewModel::updateTemplate,
        onCancelEditing = safeNavigate,
        onNameChange = viewModel::updateName,
        onContentChange = viewModel::updateContent,
        onNameErrorChange = viewModel::setNameError,
        onToggleDiscardDialog = viewModel::toggleDiscardDialog,
        onSaveCopy = viewModel::saveAsCopy,
        onReload = viewModel::reloadTemplate,
        onKeepEditing = viewModel::keepEditing,
    )
}
