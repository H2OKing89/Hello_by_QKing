package com.kingpaging.qwelcome

import android.app.Dialog
import android.view.View
import android.view.WindowManager
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MILLIS = 10_000L

/** What the whole app leaves behind of a customer, with the real window and settings. */
@RunWith(AndroidJUnit4::class)
class MainActivityPrivacyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val application: QWelcomeApplication = ApplicationProvider.getApplicationContext()
    private lateinit var originalPreferences: UserPreferences

    @Before
    fun setUp() {
        runBlocking {
            originalPreferences = application.protoDataStore.data.first()
            application.protoDataStore.updateData { UserPreferences.getDefaultInstance() }
        }
        // Pictures are blocked until the app knows its settings.
        composeRule.waitUntil(TIMEOUT_MILLIS) { !blocksPictures() }
    }

    @After
    fun tearDown() {
        runBlocking { application.protoDataStore.updateData { originalPreferences } }
    }

    @Test
    fun screenCaptureProtection_reachesTheWindow() {
        setProtection(true)
        composeRule.waitUntil(TIMEOUT_MILLIS) { blocksPictures() }

        setProtection(false)
        composeRule.waitUntil(TIMEOUT_MILLIS) { !blocksPictures() }
    }

    @Test
    fun filledFormAllowsCaptureWhenProtectionIsOff() {
        type(R.string.label_customer_name, "Jordan Example")
        composeRule.waitForIdle()
        assertEquals(false, blocksPictures())
    }

    @Test
    fun protectedFormAndQrHideWhenAnotherWindowTakesFocus() = checkFocusChange(protected = true)

    @Test
    fun unprotectedFormAndQrStayVisibleWhenAnotherWindowTakesFocus() = checkFocusChange(protected = false)

    private fun checkFocusChange(protected: Boolean) {
        setProtection(protected)
        composeRule.waitUntil(TIMEOUT_MILLIS) { blocksPictures() == protected }
        val name = "Jordan Example"
        val network = "Example-Home-5G"
        val password = "fiber-demo-2026"
        val intake =
            composeRule.runOnIdle {
                ViewModelProvider(composeRule.activity)[CustomerIntakeViewModel::class.java].apply {
                    onCustomerNameChanged(name)
                    onSsidChanged(network)
                    onPasswordChanged(password)
                }
            }
        composeRule.onNodeWithText(name).assertIsDisplayed()
        interruptWindow {
            assertVisibleWhenUnfocused(protected, name, network, password)
        }
        composeRule.waitUntilAtLeastOneExists(hasText(name), TIMEOUT_MILLIS)
        composeRule.onNodeWithText(name).assertIsDisplayed()
        composeRule.runOnIdle { intake.onShowQrClicked() }
        val qr = application.getString(R.string.title_wifi_qr_code)
        composeRule.waitUntilAtLeastOneExists(hasContentDescription(qr), TIMEOUT_MILLIS)
        interruptWindow {
            val sign = composeRule.onNodeWithContentDescription(qr)
            if (protected) sign.assertDoesNotExist() else sign.assertIsDisplayed()
            assertVisibleWhenUnfocused(protected, network, password)
        }
        composeRule.waitUntilAtLeastOneExists(hasContentDescription(qr), TIMEOUT_MILLIS)
        composeRule.onNodeWithContentDescription(qr).assertIsDisplayed()
        assertEquals(network, intake.uiState.value.ssid)
        assertEquals(password, intake.uiState.value.password)
    }

    private fun assertVisibleWhenUnfocused(
        protected: Boolean,
        vararg values: String,
    ) {
        for (value in values) {
            val matches = composeRule.onAllNodesWithText(value)
            val indices = matches.fetchSemanticsNodes().indices
            if (protected) {
                assertTrue("Protected content is still exposed", indices.isEmpty())
            } else {
                assertTrue("Expected content is hidden", indices.any { matches[it].isDisplayed() })
            }
        }
    }

    private fun interruptWindow(checkContent: () -> Unit) {
        // A plain window takes focus without launching another app or exposing other Recents cards.
        val dialog =
            composeRule.runOnIdle {
                Dialog(composeRule.activity).apply {
                    setContentView(View(context))
                    show()
                }
            }
        try {
            composeRule.waitUntil(TIMEOUT_MILLIS) {
                composeRule.runOnUiThread { dialog.window?.decorView?.hasWindowFocus() == true }
            }
            composeRule.runOnIdle { assertEquals(Lifecycle.State.RESUMED, composeRule.activity.lifecycle.currentState) }
            checkContent()
        } finally {
            composeRule.runOnUiThread { dialog.dismiss() }
        }
    }

    private fun blocksPictures(): Boolean {
        val flags = composeRule.activity.window.attributes.flags
        return flags and WindowManager.LayoutParams.FLAG_SECURE != 0
    }

    private fun setProtection(on: Boolean) =
        runBlocking {
            application.appContainer.settingsStore.updatePrivacySettings {
                it.copy(screenCaptureProtectionEnabled = on)
            }
        }

    private fun type(
        @StringRes label: Int,
        text: String,
    ) = composeRule
        .onNode(hasSetTextAction() and hasText(application.getString(label), substring = true))
        .performTextInput(text)
}
