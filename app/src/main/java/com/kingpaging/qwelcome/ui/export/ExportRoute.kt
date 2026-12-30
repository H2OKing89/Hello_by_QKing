package com.kingpaging.qwelcome.ui.export

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.ui.components.IconMessage
import com.kingpaging.qwelcome.ui.components.LineIcon
import com.kingpaging.qwelcome.ui.components.failed
import com.kingpaging.qwelcome.ui.components.worked
import com.kingpaging.qwelcome.viewmodel.export.ExportEvent
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import kotlinx.coroutines.launch

private const val BACKUP_MIME_TYPE = "application/json"

@Suppress("FunctionNaming", "LongMethod")
@Composable
fun ExportRoute(
    viewModel: ExportViewModel,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val saveFileLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
            if (uri == null) {
                viewModel.onFileSaveCancelled()
            } else {
                viewModel.savePendingFileExport(uri)
            }
        }

    fun report(
        message: String,
        saved: Boolean = false,
    ) {
        if (saved) haptic.worked() else haptic.failed()
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            if (saved) {
                snackbarHostState.showSnackbar(IconMessage(message, LineIcon.CHECK))
            } else {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.events.collect { event ->
                try {
                    when (event) {
                        is ExportEvent.RequestFileSave ->
                            if (!openPicker { saveFileLauncher.launch(event.suggestedName) }) {
                                viewModel.onFileSaveCancelled()
                                report(resources.getString(R.string.error_backup_picker))
                            }
                        is ExportEvent.ShareReady ->
                            navigator.shareFile(
                                uri = event.uri,
                                mimeType = BACKUP_MIME_TYPE,
                                fileName = event.fileName,
                                subject = resources.getString(R.string.subject_qwelcome_export),
                            )
                        is ExportEvent.ExportError ->
                            report(event.message ?: resources.getString(R.string.error_export_failed))
                        ExportEvent.FileSaveFailed -> report(resources.getString(R.string.toast_failed_save_file))
                        ExportEvent.FileSaved -> report(resources.getString(R.string.backup_saved), saved = true)
                    }
                } finally {
                    viewModel.onEventHandled(event)
                }
            }
        }
    }

    ExportScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        actions =
            ExportActions(
                onBack = onBack,
                onShareRequested = {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    viewModel.onShareRequested()
                },
                onSaveToFileRequested = {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    viewModel.onSaveToFileRequested()
                },
            ),
    )
}

private fun openPicker(launch: () -> Unit): Boolean =
    try {
        launch()
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
