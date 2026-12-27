package com.kingpaging.qwelcome

import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val TIMEOUT_MILLIS = 5_000L

/** The mode in Settings against the mode of the phone. Needs the real window and its bars. */
class MainActivityAppearanceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val application: QWelcomeApplication = ApplicationProvider.getApplicationContext()
    private lateinit var originalPreferences: UserPreferences

    @Before
    fun setUp() =
        runBlocking {
            originalPreferences = application.protoDataStore.data.first()
            application.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
            Unit
        }

    @After
    fun tearDown() =
        runBlocking {
            application.protoDataStore.updateData { originalPreferences }
            Unit
        }

    @Test
    fun lightAndDark_winOverThePhone_andKeepTheForm() {
        composeRule
            .onNode(
                hasSetTextAction() and hasText(application.getString(R.string.label_customer_name), substring = true),
            ).performTextInput("Jordan Example")

        listOf(AppearanceMode.DARK, AppearanceMode.LIGHT, AppearanceMode.DARK).forEach { mode ->
            runBlocking { application.appContainer.settingsStore.updateAppearance { it.copy(mode = mode) } }

            composeRule.waitUntil(TIMEOUT_MILLIS) { hasDarkSymbols() == (mode == AppearanceMode.LIGHT) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                composeRule.waitUntil(TIMEOUT_MILLIS) { androidIsDark() == (mode == AppearanceMode.DARK) }
            }
            composeRule.onNode(hasText("Jordan Example")).assertIsDisplayed()
        }
    }

    private fun hasDarkSymbols(): Boolean {
        var result = false
        composeRule.activityRule.scenario.onActivity {
            result = WindowCompat.getInsetsController(it.window, it.window.decorView).isAppearanceLightStatusBars
        }
        return result
    }

    /** What the splash screen and the menu for selected text go by. */
    private fun androidIsDark(): Boolean {
        var night = 0
        composeRule.activityRule.scenario.onActivity {
            night = it.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        }
        return night == Configuration.UI_MODE_NIGHT_YES
    }
}
