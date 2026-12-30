package com.kingpaging.qwelcome.viewmodel.export

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.data.ExportResult
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.data.backupFileName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private const val TAG = "ExportViewModel"

enum class ExportUiState { IDLE, SAVING, SHARING }

sealed interface ExportEvent {
    data class ExportError(
        val message: String? = null,
    ) : ExportEvent

    data class ShareReady(
        val uri: Uri,
        val fileName: String,
    ) : ExportEvent

    data class RequestFileSave(
        val suggestedName: String,
    ) : ExportEvent

    data object FileSaved : ExportEvent

    data object FileSaveFailed : ExportEvent
}

class ExportViewModel(
    private val repository: ImportExportRepository,
    private val sharedFiles: SharedFiles,
    private val contentResolver: ContentResolver,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ExportUiState.IDLE)
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ExportEvent>(replay = 1)
    val events: SharedFlow<ExportEvent> = _events.asSharedFlow()

    // Only while Android is choosing the file. A rotation keeps it, a new destination starts fresh.
    private var pendingFileContent: String? = null

    fun onSaveToFileRequested() =
        prepare(ExportUiState.SAVING) { name, json ->
            pendingFileContent = json
            ExportEvent.RequestFileSave(name)
        }

    fun onShareRequested() =
        prepare(ExportUiState.SHARING) { name, json ->
            ExportEvent.ShareReady(sharedFiles.write(name, json), name)
        }

    private fun prepare(
        action: ExportUiState,
        onReady: suspend (String, String) -> ExportEvent,
    ) {
        // Both buttons use the same guard, including while the picker or share sheet is about to open.
        if (!_uiState.compareAndSet(ExportUiState.IDLE, action)) return
        viewModelScope.launch {
            val event =
                try {
                    when (val result = repository.exportFullBackup()) {
                        is ExportResult.Success -> onReady(backupFileName(), result.json)
                        is ExportResult.Error -> ExportEvent.ExportError(result.message)
                    }
                } catch (e: CancellationException) {
                    _uiState.value = ExportUiState.IDLE
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not prepare the backup: ${e.javaClass.simpleName}")
                    ExportEvent.ExportError()
                }
            if (event is ExportEvent.ExportError) _uiState.value = ExportUiState.IDLE
            _events.emit(event)
        }
    }

    fun onFileSaveCancelled() {
        if (pendingFileContent == null) return
        pendingFileContent = null
        _uiState.value = ExportUiState.IDLE
    }

    fun savePendingFileExport(uri: Uri) {
        viewModelScope.launch {
            val content = pendingFileContent
            if (content == null) {
                // Android can return a file after process loss. Never put a different snapshot into it.
                if (_uiState.value == ExportUiState.IDLE) _events.emit(ExportEvent.FileSaveFailed)
                return@launch
            }
            pendingFileContent = null
            val event =
                try {
                    writeFile(uri, content)
                    ExportEvent.FileSaved
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A storage app can throw an arbitrary exception whose message includes the file.
                    Log.w(TAG, "Could not write the backup: ${e.javaClass.simpleName}")
                    ExportEvent.FileSaveFailed
                } finally {
                    _uiState.value = ExportUiState.IDLE
                }
            _events.emit(event)
        }
    }

    private suspend fun writeFile(
        uri: Uri,
        content: String,
    ) = withContext(Dispatchers.IO) {
        // Truncate when replacing a longer backup. Report success only after close also succeeded.
        val stream = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No output stream")
        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun onEventHandled(event: ExportEvent) {
        if (_events.replayCache.lastOrNull() !== event) return
        _events.resetReplayCache()
        if (event is ExportEvent.ShareReady) _uiState.value = ExportUiState.IDLE
    }
}
