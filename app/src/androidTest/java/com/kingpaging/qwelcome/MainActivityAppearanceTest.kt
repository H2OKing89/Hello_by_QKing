package com.kingpaging.qwelcome

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.core.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val TIMEOUT_MILLIS = 5_000L
private const val HALF = 0.5f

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

    /** Android starts windows again when the mode changes. That must not reach into the next test. */
    @After
    fun tearDown() {
        try {
            runBlocking { application.appContainer.settingsStore.updateAppearance { Appearance() } }
            composeRule.waitUntil(TIMEOUT_MILLIS) { hasDarkSymbols() == !phoneIsDark && androidIsDark() == phoneIsDark }
        } finally {
            runBlocking { application.protoDataStore.updateData { originalPreferences } }
        }
    }

    @Test
    fun lightAndDark_winOverThePhone_andKeepTheForm() {
        composeRule
            .onNode(
                hasSetTextAction() and hasText(application.getString(R.string.label_customer_name), substring = true),
            ).performTextInput("Jordan Example")

        listOf(AppearanceMode.DARK, AppearanceMode.LIGHT, AppearanceMode.DARK, AppearanceMode.SYSTEM).forEach { mode ->
            runBlocking { application.appContainer.settingsStore.updateAppearance { it.copy(mode = mode) } }
            val isDark = if (mode == AppearanceMode.SYSTEM) phoneIsDark else mode == AppearanceMode.DARK

            composeRule.waitUntil(TIMEOUT_MILLIS) { hasDarkSymbols() == !isDark }
            composeRule.waitUntil(TIMEOUT_MILLIS) { backgroundIsDark() == isDark }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                composeRule.waitUntil(TIMEOUT_MILLIS) { androidIsDark() == isDark }
            }
            composeRule.onNode(hasText("Jordan Example")).assertIsDisplayed()
        }

        // Lavender in between, because some light themes have the same white background.
        HelloTheme.entries.flatMap { listOf(it, HelloTheme.LAVENDER) }.forEach { theme ->
            runBlocking { application.appContainer.settingsStore.updateAppearance { it.copy(themeId = theme.id) } }
            composeRule.waitUntil(TIMEOUT_MILLIS) {
                backgroundColor() == (if (phoneIsDark) theme.look.dark else theme.look.light).scheme.background.toArgb()
            }
            composeRule.onNode(hasText("Jordan Example")).assertIsDisplayed()
        }
    }

    /** Resizing a split screen does not start the window again, but Android asks for its colors again. */
    @Test
    fun symbolsInTheBars_stayWhenOnlyTheWindowChanges() {
        runBlocking { application.appContainer.settingsStore.updateAppearance { it.copy(mode = otherThanPhone()) } }
        val darkSymbols = otherThanPhone() == AppearanceMode.LIGHT
        composeRule.waitUntil(TIMEOUT_MILLIS) { hasDarkSymbols() == darkSymbols }
        composeRule.waitForIdle()

        composeRule.activityRule.scenario.onActivity {
            it.window.decorView.dispatchConfigurationChanged(Configuration(it.resources.configuration))
        }

        composeRule.waitForIdle()
        assertEquals(darkSymbols, hasDarkSymbols())
    }

    private fun otherThanPhone(): AppearanceMode = if (phoneIsDark) AppearanceMode.LIGHT else AppearanceMode.DARK

    /** Asks Android, because everything inside the app already follows the mode that was saved before the test. */
    private val phoneIsDark: Boolean by lazy {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("dumpsys uimode")
        val state = ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
        checkNotNull(Regex("mComputedNightMode=(true|false)").find(state)).groupValues[1].toBoolean()
    }

    private fun hasDarkSymbols(): Boolean {
        var result = false
        composeRule.activityRule.scenario.onActivity {
            WindowCompat.getInsetsController(it.window, it.window.decorView).run {
                assertEquals(isAppearanceLightStatusBars, isAppearanceLightNavigationBars)
                result = isAppearanceLightStatusBars
            }
        }
        return result
    }

    private fun backgroundIsDark(): Boolean = backgroundColor().luminance < HALF

    private fun backgroundColor(): Int {
        var result = 0
        composeRule.activityRule.scenario.onActivity {
            result = (it.window.decorView.background as ColorDrawable).color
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
