package com.kingpaging.qwelcome.ui.components

import android.content.Context
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.WifiQrGenerator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val MINUTE_MILLIS = 60_000L
private const val NETWORK_NAME = "Example-Home-5G"
private const val PASSWORD = "fiber-demo-2026"

/** The sheet in its own window, as a customer stands in front of it. */
@RunWith(AndroidJUnit4::class)
class QrCodeBottomSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun screenStaysOnForFiveMinutesAndNoLonger() {
        openSheet()
        assertTrue(keepsScreenOn())

        composeRule.mainClock.advanceTimeBy(4 * MINUTE_MILLIS)
        assertTrue(keepsScreenOn())

        composeRule.mainClock.advanceTimeBy(MINUTE_MILLIS)
        assertFalse(keepsScreenOn())
    }

    @Test
    fun handleHasANameAndRoomForAFinger() {
        openSheet()
        composeRule
            .onNodeWithContentDescription("Drag handle")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun hiddenProtectedNetwork_describesItsNamePasswordAndManualEntry() {
        openSheet(isHiddenNetwork = true)

        assertHiddenDetails(PASSWORD)
    }

    @Test
    fun hiddenOpenNetwork_saysNoPasswordEvenIfAnOldPasswordWasSupplied() {
        openSheet(isHiddenNetwork = true, securityType = WifiQrGenerator.SecurityType.OPEN)

        assertHiddenDetails(context.getString(R.string.strings_qr_artwork_open_password))
    }

    @Test
    fun closeButtonDismissesTheSheetWithoutAnOutputAction() {
        var closed = false
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeBottomSheet(NETWORK_NAME, PASSWORD, onDismiss = { closed = true })
            }
        }
        composeRule.onNodeWithContentDescription("Close").assertHasClickAction().performClick()
        assertTrue(closed)
    }

    @Test
    fun invalidCredentialsOfferOnlyAnExplanationAndClose() {
        var closed = false
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeBottomSheet(NETWORK_NAME, "short", onDismiss = { closed = true })
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.error_qr_invalid_credentials)).assertIsDisplayed()
        composeRule.onNodeWithText(NETWORK_NAME).assertDoesNotExist()
        composeRule.onNodeWithText("short").assertDoesNotExist()
        composeRule.onNodeWithText("Save").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Wi-Fi QR code").assertDoesNotExist()
        composeRule.onNodeWithText("Close").performClick()
        assertTrue(closed)
    }

    private fun assertHiddenDetails(password: String) {
        composeRule.waitUntilExactlyOneExists(hasContentDescription("Wi-Fi QR code"), timeoutMillis = 5_000)
        composeRule.onNodeWithText("Hidden network. Enter the network name manually if needed.").assertIsDisplayed()
        composeRule.onNode(hasText("Network name") and hasText(NETWORK_NAME)).assertIsDisplayed()
        composeRule.onNode(hasText("Password") and hasText(password)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(NETWORK_NAME, substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(PASSWORD, substring = true).assertDoesNotExist()
        if (password != PASSWORD) composeRule.onNodeWithText(PASSWORD).assertDoesNotExist()
    }

    private fun openSheet(
        isHiddenNetwork: Boolean = false,
        securityType: WifiQrGenerator.SecurityType = WifiQrGenerator.DEFAULT_SECURITY_TYPE,
    ) {
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeBottomSheet(
                    ssid = NETWORK_NAME,
                    password = PASSWORD,
                    securityType = securityType,
                    isHiddenNetwork = isHiddenNetwork,
                    onDismiss = {},
                )
            }
        }
    }

    /** What the sheet's window asks Android for. */
    private fun keepsScreenOn(): Boolean {
        val sheet = composeRule.onNodeWithText(context.getString(R.string.action_save)).fetchSemanticsNode().root
        return (sheet as ViewRootForTest).view.keepScreenOn
    }
}
