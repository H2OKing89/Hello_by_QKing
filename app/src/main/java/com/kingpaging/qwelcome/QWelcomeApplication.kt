package com.kingpaging.qwelcome

import android.app.Application
import android.app.UiModeManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.StartupCoordinator
import com.kingpaging.qwelcome.data.fromProto
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.data.replaceDamagedSettings
import com.kingpaging.qwelcome.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Application class for Hello by QKing, called Q Welcome up to version 2.7.3. */
class QWelcomeApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(this) }

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val startupCoordinator by lazy {
        StartupCoordinator(
            scope = applicationScope,
            initialize = {
                mutableAppearance.value = Appearance.fromProto(protoDataStore.data.first().appearance)
            },
            replaceDamagedSettings = { replaceDamagedSettings(this) },
        )
    }

    private val mutableAppearance = MutableStateFlow<Appearance?>(null)

    /** The saved appearance. Null only until [startupCoordinator] is ready, so the app never shows in another one. */
    internal val appearance = mutableAppearance.asStateFlow()

    private suspend fun followAppearance() {
        startupCoordinator.state.first { it == AppStartupState.Ready }
        appContainer.settingsStore.appearanceFlow.collect { mutableAppearance.value = it }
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
        applicationScope.launch { followAppearance() }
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
    }
}
