package com.kingpaging.qwelcome.ui.components

import android.content.Context
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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

        assertSignDescription(PASSWORD)
    }

    @Test
    fun hiddenOpenNetwork_saysNoPasswordEvenIfAnOldPasswordWasSupplied() {
        openSheet(isHiddenNetwork = true, securityType = WifiQrGenerator.SecurityType.OPEN)

        assertSignDescription(context.getString(R.string.strings_qr_artwork_open_password))
    }

    private fun assertSignDescription(password: String) {
        val description =
            "Wi-Fi sign. The network $NETWORK_NAME is hidden. " +
                "Enter the network name manually if needed. Password: $password."
        composeRule.waitUntilExactlyOneExists(
            hasContentDescription(NETWORK_NAME, substring = true),
            timeoutMillis = 5_000,
        )
        composeRule.onNodeWithContentDescription(description).assertIsDisplayed()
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
