@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.theme

import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Applies the saved appearance to a whole [window]: to the content, to the color behind it, and to the
 * symbols in the bars of the phone, which otherwise follow the phone and not the app.
 */
@Composable
internal fun WindowTheme(
    window: Window,
    savedAppearance: StateFlow<Appearance?>,
    content: @Composable () -> Unit,
) {
    val saved by savedAppearance.collectAsStateWithLifecycle()
    val appearance = saved ?: Appearance()
    val isDark =
        when (appearance.mode) {
            AppearanceMode.SYSTEM -> isSystemInDarkTheme()
            AppearanceMode.LIGHT -> false
            AppearanceMode.DARK -> true
        }
    CyberpunkTheme(theme = HelloTheme.byId(appearance.themeId), darkTheme = isDark) {
        val background = MaterialTheme.colorScheme.background.toArgb()
        DisposableEffect(window, isDark, background) {
            window.setBackgroundDrawable(background.toDrawable())
            WindowCompat.getInsetsController(window, window.decorView).run {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
            onDispose {}
        }
        content()
    }
}
