package com.kingpaging.qwelcome.viewmodel.settings

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingpaging.qwelcome.BuildConfig
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.AppUpdater
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.data.DownloadEnqueueResult
import com.kingpaging.qwelcome.data.DownloadStatus
import com.kingpaging.qwelcome.data.PendingUpdateDownload
import com.kingpaging.qwelcome.data.PrivacySettings
import com.kingpaging.qwelcome.data.ProfileEdits
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.UpdateCheckResult
import com.kingpaging.qwelcome.data.UpdateProblem
import com.kingpaging.qwelcome.data.VerificationResult
import com.kingpaging.qwelcome.util.ResourceProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "SettingsViewModel"

sealed interface ProfileReadState {
    data object Loading : ProfileReadState

    data object Failed : ProfileReadState

    data class Ready(
        val profile: TechProfile,
    ) : ProfileReadState
}

class SettingsViewModel(
    private val store: SettingsStore,
    private val resourceProvider: ResourceProvider,
    private val appUpdater: AppUpdater,
) : ViewModel() {
    private val profileRetries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val profileState: StateFlow<ProfileReadState> =
        store.techProfileFlow
            .map<TechProfile, ProfileReadState> { ProfileReadState.Ready(it) }
            .retryWhen { error, _ ->
                if (error !is IOException) throw error
                Log.e(TAG, "Could not load profile: ${error.javaClass.simpleName}")
                emit(ProfileReadState.Failed)
                profileRetries.first()
                emit(ProfileReadState.Loading)
                true
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0),
                initialValue = ProfileReadState.Loading,
            )

    val privacySettings: StateFlow<PrivacySettings?> =
        store.privacySettingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    /** Null until it has been read. */
    val appearance: StateFlow<Appearance?> =
        store.appearanceFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    // One-shot settings events (toasts + intents)
    private val _settingsEvents = MutableSharedFlow<SettingsEvent>(replay = 0, extraBufferCapacity = 1)
    val settingsEvents: SharedFlow<SettingsEvent> = _settingsEvents.asSharedFlow()

    fun retryLoadingProfile() {
        if (profileState.value == ProfileReadState.Failed) profileRetries.tryEmit(Unit)
    }

    fun save(edits: ProfileEdits) {
        if (profileState.value !is ProfileReadState.Ready) return
        viewModelScope.launch {
            try {
                store.updateTechProfile(edits)
                _settingsEvents.emit(SettingsEvent.ProfileSaved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save tech profile: ${e.javaClass.simpleName}")
                _settingsEvents.emit(
                    SettingsEvent.ShowToastError(
                        resourceProvider.getString(R.string.toast_failed_save_profile),
                    ),
                )
            }
        }
    }

    fun setScreenCaptureProtectionEnabled(enabled: Boolean) {
        updatePrivacySettings { it.copy(screenCaptureProtectionEnabled = enabled) }
    }

    private fun updatePrivacySettings(transform: (PrivacySettings) -> PrivacySettings) {
        viewModelScope.launch {
            try {
                store.updatePrivacySettings(transform)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save privacy settings", e)
                _settingsEvents.emit(
                    SettingsEvent.ShowToastError(
                        resourceProvider.getString(R.string.toast_failed_save_privacy_settings),
                    ),
                )
            }
        }
    }

    fun setTheme(themeId: String) = updateAppearance { it.copy(themeId = themeId) }

    fun setMode(mode: AppearanceMode) = updateAppearance { it.copy(mode = mode) }

    private fun updateAppearance(transform: (Appearance) -> Appearance) {
        viewModelScope.launch {
            try {
                store.updateAppearance(transform)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save the appearance", e)
                _settingsEvents.emit(
                    SettingsEvent.ShowToastError(
                        resourceProvider.getString(R.string.toast_failed_save_privacy_settings),
                    ),
                )
            }
        }
    }

    // === UPDATE CHECKER ===

    /** Current app version from BuildConfig */
    val currentVersion: String = BuildConfig.VERSION_NAME

    /** Update check state */
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private var recoveryAttempted = false

    /** Reconnect to DownloadManager once when settings is opened after process recreation. */
    fun restorePendingUpdate() {
        onInstallerReturned()
        if (recoveryAttempted || _updateState.value != UpdateState.Idle) return
        recoveryAttempted = true
        _updateState.value = UpdateState.Checking
        viewModelScope.launch {
            try {
                val pending = appUpdater.restorePendingDownload(currentVersion)
                if (pending == null) {
                    _updateState.value = UpdateState.Idle
                } else {
                    monitorDownload(pending.update.toAvailableState(), pending.downloadId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unable to restore the downloaded update", e)
                _updateState.value = UpdateState.Error(describe(UpdateProblem.CHECK_FAILED))
            }
        }
    }

    /** The page is in front again, so the installer was cancelled or has said why it failed. */
    fun onInstallerReturned() {
        val installing = _updateState.value as? UpdateState.Installing ?: return
        _updateState.value = UpdateState.ReadyToInstall(installing.download)
    }

    fun onInstallerLaunchFailed() {
        onInstallerReturned()
        viewModelScope.launch {
            _settingsEvents.emit(
                SettingsEvent.ShowToastError(resourceProvider.getString(R.string.error_update_install_unavailable)),
            )
        }
    }

    /** Check for updates from GitHub Releases */
    fun checkForUpdate() {
        if (_updateState.value.isBusy) return

        _updateState.value = UpdateState.Checking

        viewModelScope.launch {
            applyUpdateCheckResult(appUpdater.checkForUpdate(currentVersion))
        }
    }

    private fun applyUpdateCheckResult(result: UpdateCheckResult) {
        _updateState.value =
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> result.toAvailableState()
                is UpdateCheckResult.UpToDate -> UpdateState.UpToDate
                is UpdateCheckResult.Error -> UpdateState.Error(describe(result.problem))
            }
    }

    fun startUpdateDownload() {
        val available = _updateState.value as? UpdateState.Available ?: return
        _updateState.value = UpdateState.DownloadQueued(available.version, -1L)

        viewModelScope.launch {
            try {
                when (val enqueueResult = appUpdater.enqueueDownload(available.toUpdateAvailable())) {
                    is DownloadEnqueueResult.Failed -> {
                        _updateState.value = available.failed(enqueueResult.problem)
                    }
                    is DownloadEnqueueResult.Started -> {
                        monitorDownload(available, enqueueResult.downloadId)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unable to start the update download", e)
                _updateState.value = available.failed(UpdateProblem.DOWNLOAD_FAILED)
            }
        }
    }

    fun retryInstallAfterPermission() {
        val download =
            when (val state = _updateState.value) {
                is UpdateState.ReadyToInstall -> state.download
                is UpdateState.PermissionRequired -> state.download
                else -> return
            }

        viewModelScope.launch {
            beginInstall(download)
        }
    }

    fun openUnknownSourcesSettingsIntent(): Intent = appUpdater.createUnknownSourcesSettingsIntent()

    private suspend fun monitorDownload(
        available: UpdateState.Available,
        downloadId: Long,
    ) {
        _updateState.value =
            UpdateState.DownloadQueued(
                version = available.version,
                downloadId = downloadId,
            )

        while (true) {
            val status =
                try {
                    appUpdater.getDownloadStatus(downloadId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Unable to follow the update download", e)
                    _updateState.value = available.failed(UpdateProblem.DOWNLOAD_FAILED)
                    return
                }

            when (status) {
                is DownloadStatus.InProgress -> {
                    _updateState.value =
                        if (status.bytesDownloaded <= 0L) {
                            UpdateState.DownloadQueued(
                                version = available.version,
                                downloadId = downloadId,
                            )
                        } else {
                            UpdateState.Downloading(
                                version = available.version,
                                bytesDownloaded = status.bytesDownloaded,
                                totalBytes = status.totalBytes,
                            )
                        }
                    delay(DOWNLOAD_POLL_INTERVAL_MS)
                }
                is DownloadStatus.Succeeded -> {
                    val download =
                        PendingUpdateDownload(downloadId, status.apkPath, available.toUpdateAvailable())
                    _updateState.value =
                        when (val result = verifyDownload(download)) {
                            is VerificationResult.Failed ->
                                UpdateState.Error(describe(UpdateProblem.UNSAFE_FILE))
                            is VerificationResult.Success -> UpdateState.ReadyToInstall(download)
                        }
                    return
                }
                is DownloadStatus.Failed -> {
                    appUpdater.forgetPendingDownload(downloadId)
                    _updateState.value = available.failed(status.problem)
                    return
                }
            }
        }
    }

    /** An error while checking counts as a failed check, so that nothing unchecked gets installed. */
    private suspend fun verifyDownload(download: PendingUpdateDownload): VerificationResult {
        _updateState.value = UpdateState.Verifying(download.update.latestVersion)
        val result =
            try {
                appUpdater.verifyDownloadedApk(download.apkPath, download.update)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unable to check the downloaded update", e)
                VerificationResult.Failed("Unable to check the file")
            }
        if (result is VerificationResult.Failed) {
            Log.e(TAG, "Update refused: ${result.message}")
            appUpdater.forgetPendingDownload(download.downloadId)
        }
        return result
    }

    private suspend fun beginInstall(download: PendingUpdateDownload) {
        try {
            if (!appUpdater.canRequestPackageInstalls()) {
                _updateState.value = UpdateState.PermissionRequired(download)
                return
            }

            // On Android 10 and older other apps can reach the file, so check it again before it is used.
            if (verifyDownload(download) is VerificationResult.Failed) {
                _updateState.value = download.update.toAvailableState()
                _settingsEvents.emit(
                    SettingsEvent.ShowToastError(resourceProvider.getString(R.string.error_update_file_changed)),
                )
                return
            }

            _updateState.value = UpdateState.Installing(download)
            val installIntent = appUpdater.createInstallIntent(download.apkPath)
            if (installIntent == null) {
                onInstallerLaunchFailed()
            } else {
                _settingsEvents.emit(SettingsEvent.LaunchIntent(installIntent))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unable to launch update installer", e)
            _updateState.value = UpdateState.ReadyToInstall(download)
            onInstallerLaunchFailed()
        }
    }

    private fun UpdateCheckResult.UpdateAvailable.toAvailableState(): UpdateState.Available =
        UpdateState.Available(
            version = latestVersion,
            downloadUrl = downloadUrl,
            releaseNotes = releaseNotes,
            assetName = assetName,
            assetSizeBytes = assetSizeBytes,
            sha256Hex = sha256Hex,
        )

    private fun UpdateState.Available.toUpdateAvailable(): UpdateCheckResult.UpdateAvailable =
        UpdateCheckResult.UpdateAvailable(
            latestVersion = version,
            downloadUrl = downloadUrl,
            releaseNotes = releaseNotes,
            assetName = assetName,
            assetSizeBytes = assetSizeBytes,
            sha256Hex = sha256Hex,
        )

    companion object {
        private const val DOWNLOAD_POLL_INTERVAL_MS = 600L
    }

    private fun UpdateState.Available.failed(problem: UpdateProblem) = copy(downloadProblem = describe(problem))

    private fun describe(problem: UpdateProblem): String =
        resourceProvider.getString(
            when (problem) {
                UpdateProblem.NO_CONNECTION -> R.string.error_update_no_connection
                UpdateProblem.GITHUB_BUSY -> R.string.error_update_github_busy
                UpdateProblem.CHECK_FAILED -> R.string.error_update_check_failed
                UpdateProblem.NO_SPACE -> R.string.error_update_no_space
                UpdateProblem.DOWNLOAD_FAILED -> R.string.error_update_download_failed
                UpdateProblem.UNSAFE_FILE -> R.string.error_update_unsafe_file
            },
        )
}

/** State for update checking UI */
sealed class UpdateState {
    val isBusy: Boolean
        get() =
            this is Checking ||
                this is DownloadQueued ||
                this is Downloading ||
                this is Verifying ||
                this is Installing

    object Idle : UpdateState()

    object Checking : UpdateState()

    object UpToDate : UpdateState()

    data class Available(
        val version: String,
        val downloadUrl: String,
        val releaseNotes: String,
        val assetName: String,
        val assetSizeBytes: Long,
        val sha256Hex: String,
        /** Why the last download failed. The download button is the way to try again. */
        val downloadProblem: String? = null,
    ) : UpdateState()

    data class DownloadQueued(
        val version: String,
        val downloadId: Long,
    ) : UpdateState()

    data class Downloading(
        val version: String,
        val bytesDownloaded: Long,
        val totalBytes: Long?,
    ) : UpdateState()

    data class Verifying(
        val version: String,
    ) : UpdateState()

    data class ReadyToInstall(
        val download: PendingUpdateDownload,
    ) : UpdateState()

    data class PermissionRequired(
        val download: PendingUpdateDownload,
    ) : UpdateState()

    data class Installing(
        val download: PendingUpdateDownload,
    ) : UpdateState()

    data class Error(
        val message: String,
    ) : UpdateState()
}

/** One-shot events emitted by [SettingsViewModel]. */
sealed class SettingsEvent {
    /** Successful profile save; consumed only by an active collector. */
    data object ProfileSaved : SettingsEvent()

    /** Informational toast without a buzz. */
    data class ShowToast(
        val message: String,
    ) : SettingsEvent()

    /** Error toast that comes with the buzz for a mistake. */
    data class ShowToastError(
        val message: String,
    ) : SettingsEvent()

    /** Launch an external Android intent (installer/settings). */
    data class LaunchIntent(
        val intent: Intent,
    ) : SettingsEvent()
}
