@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.theme

import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.data.AppStartupState
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import kotlinx.coroutines.flow.StateFlow

private const val LONGEST_WAIT_MILLIS = 1_000L

/** Shows a whole window in the saved appearance: the content, the color behind it and the bars of the phone. */
internal class ThemedWindow(
    private val activity: ComponentActivity,
    private val savedAppearance: StateFlow<Appearance?>,
    private val startup: StateFlow<AppStartupState>,
) {
    private val end = SystemClock.uptimeMillis() + LONGEST_WAIT_MILLIS
    private var isDark: Boolean? = null
    private var hasSavedAppearance = false

    /**
     * Whether the first picture has to wait, so that nobody sees the app in other colors first. Goes by what
     * [Content] has really built. Never for long, and not when the settings cannot be opened.
     */
    fun isWaiting(): Boolean =
        !hasSavedAppearance && startup.value !is AppStartupState.Failed && SystemClock.uptimeMillis() < end

    /** For a window without a splash screen, which can wait by itself. */
    fun holdFirstPicture() {
        val content = activity.findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (isWaiting()) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }

    /** Android asks again for the color of the symbols whenever the window changes, for example its size. */
    fun drawBehindBars() {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark ?: it.isNight() }
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    @Composable
    fun Content(content: @Composable () -> Unit) {
        val saved by savedAppearance.collectAsStateWithLifecycle()
        val appearance = saved ?: Appearance()
        val darkTheme =
            when (appearance.mode) {
                AppearanceMode.SYSTEM -> isSystemInDarkTheme()
                AppearanceMode.LIGHT -> false
                AppearanceMode.DARK -> true
            }
        val spread = remember { ThemeSpread() }
        val layer = rememberGraphicsLayer()
        val shown = spread.themeFor(ShownTheme(HelloTheme.byId(appearance.themeId), darkTheme), layer)
        CyberpunkTheme(theme = shown.theme, darkTheme = shown.isDark) {
            val background = MaterialTheme.colorScheme.background.toArgb()
            DisposableEffect(shown.isDark, background) {
                showBehindContent(shown.isDark, background)
                onDispose {}
            }
            CompositionLocalProvider(LocalThemeSpread provides spread) {
                Box(Modifier.spreading(spread, layer), propagateMinConstraints = true) { content() }
            }
        }
        SideEffect { if (saved != null) hasSavedAppearance = true }
    }

    private fun showBehindContent(
        darkTheme: Boolean,
        background: Int,
    ) {
        isDark = darkTheme
        activity.window.setBackgroundDrawable(background.toDrawable())
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).run {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    private fun Resources.isNight(): Boolean =
        configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
