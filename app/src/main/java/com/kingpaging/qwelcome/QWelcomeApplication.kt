package com.kingpaging.qwelcome

import android.app.Application
import android.app.UiModeManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.StartupCoordinator
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.data.replaceDamagedSettings
import com.kingpaging.qwelcome.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Application class for Hello by QKing, called Q Welcome up to version 2.7.3. */
class QWelcomeApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(this) }

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val startupCoordinator by lazy {
        StartupCoordinator(
            scope = applicationScope,
            initialize = { protoDataStore.data.first() },
            replaceDamagedSettings = { replaceDamagedSettings(this) },
        )
    }

    /** The saved appearance, or null until the settings could be opened. */
    internal val appearance: StateFlow<Appearance?> by lazy {
        flow {
            startupCoordinator.state.first { it == AppStartupState.Ready }
            emitAll(appContainer.settingsStore.appearanceFlow)
        }.stateIn(applicationScope, SharingStarted.Eagerly, null)
    }

    /**
     * Says whether the first picture of a window still has to wait for the saved appearance, so that nobody
     * sees the app in other colors first. Never for long, and not when the settings cannot be opened.
     */
    internal fun waitForAppearance(): () -> Boolean {
        val end = SystemClock.uptimeMillis() + LONGEST_WAIT_MILLIS
        return {
            appearance.value == null &&
                startupCoordinator.state.value !is AppStartupState.Failed &&
                SystemClock.uptimeMillis() < end
        }
    }

    /** For what Android draws by itself: the splash screen and the menu for selected text. */
    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun tellAndroidTheMode() {
        val uiModeManager = getSystemService(UiModeManager::class.java)
        appearance.filterNotNull().map { it.mode }.distinctUntilChanged().collect { mode ->
            uiModeManager.setApplicationNightMode(
                when (mode) {
                    // Means "like the phone" here, not "by the time of day".
                    AppearanceMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    AppearanceMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    AppearanceMode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        startupCoordinator.retry()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) applicationScope.launch { tellAndroidTheMode() }
        applicationScope.launch {
            try {
                QrCodeImageService(this@QWelcomeApplication).pruneExpiredShares()
            } catch (exception: SecurityException) {
                Log.w(TAG, "Failed to prune expired QR shares", exception)
            }
            appContainer.sharedFiles.pruneExpired()
        }
    }

    companion object {
        private const val TAG = "QWelcomeApplication"
        private const val LONGEST_WAIT_MILLIS = 1_000L
    }
}
