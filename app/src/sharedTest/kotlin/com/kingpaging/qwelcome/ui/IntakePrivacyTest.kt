package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.HelloAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IntakePrivacyTest {
    @get:Rule
    val ui = createComposeRule()

    private val form = TestWindow()
    private val menu = TestWindow()
    private var protectionOn by mutableStateOf(true)
    private var menuOpen by mutableStateOf(false)
    private var taps = 0
    private var compositions = 0

    @Test
    fun leavingTheWindowHidesDetailsAndActionsAndKeepsTheSameFormOnReturn() {
        show()
        details().assertIsDisplayed()
        ui.runOnIdle { form.isWindowFocused = false }
        details().assertDoesNotExist()
        notice().assertIsDisplayed()
        ui.onRoot().performTouchInput { click() }
        ui.runOnIdle { form.isWindowFocused = true }
        notice().assertDoesNotExist()
        details().assertIsDisplayed()
        assertEquals(0, taps)
        ui.onRoot().performTouchInput { click() }
        ui.runOnIdle {
            assertEquals(1, taps)
            assertEquals(1, compositions)
        }
    }

    @Test
    fun aMenuCountsOnlyWhileItIsOpenAndFocused() {
        show()
        val choices = ui.onNodeWithText("Visit choices")
        ui.runOnIdle {
            menuOpen = true
            form.isWindowFocused = false
        }
        details().assertIsDisplayed()
        choices.assertIsDisplayed()
        notice().assertDoesNotExist()
        ui.runOnIdle { menu.isWindowFocused = false }
        details().assertDoesNotExist()
        choices.assertDoesNotExist()
        notice().assertIsDisplayed()
        ui.runOnIdle { menu.isWindowFocused = true }
        details().assertIsDisplayed()
        choices.assertIsDisplayed()
        ui.runOnIdle { menuOpen = false }
        choices.assertDoesNotExist()
        details().assertDoesNotExist()
        notice().assertIsDisplayed()
    }

    @Test
    fun aMenuThatLeavesFocusOnTheAnchorIsUsableAndHidesWhenTheAnchorLosesFocus() {
        show()
        ui.runOnIdle {
            menu.isWindowFocused = false
            menuOpen = true
        }
        ui.onNodeWithText("Visit choices").assertIsDisplayed()
        details().assertIsDisplayed()
        ui.runOnIdle { form.isWindowFocused = false }
        ui.onNodeWithText("Visit choices").assertDoesNotExist()
        details().assertDoesNotExist()
        notice().assertIsDisplayed()
    }

    @Test
    fun turningProtectionOffRevealsTheSameUnfocusedFormAndMenu() {
        show()
        val choices = ui.onNodeWithText("Visit choices")
        ui.runOnIdle {
            menuOpen = true
            form.isWindowFocused = false
            menu.isWindowFocused = false
        }
        details().assertDoesNotExist()
        choices.assertDoesNotExist()
        ui.runOnIdle { protectionOn = false }
        details().assertIsDisplayed()
        choices.assertIsDisplayed()
        notice().assertDoesNotExist()
        ui.runOnIdle { protectionOn = true }
        details().assertDoesNotExist()
        choices.assertDoesNotExist()
        ui.runOnIdle { assertEquals(1, compositions) }
    }

    @Test
    fun theCoverReplacesActualPixelsAsWellAsAccessibilityLabels() {
        onlyOnAPhone("Compares the rendered window before and after focus changes.")
        show()
        fun sample() = ui.onRoot().captureToImage().toPixelMap()[20, 20]
        val visible = sample()
        ui.runOnIdle { form.isWindowFocused = false }
        notice().assertIsDisplayed()
        assertNotEquals(visible, sample())
        ui.runOnIdle { form.isWindowFocused = true }
        details().assertIsDisplayed()
        assertEquals(visible, sample())
    }

    private fun show() {
        ui.setContent {
            HelloAppTheme {
                CompositionLocalProvider(
                    LocalWindowInfo provides form,
                    LocalScreenCaptureProtection provides protectionOn,
                ) {
                    IntakeBackdrop(hasDetails = true, showingQr = false) {
                        remember { ++compositions }
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary).clickable { taps++ }) {
                            Text("Jordan Example")
                        }
                        if (menuOpen) {
                            Popup {
                                CompositionLocalProvider(LocalWindowInfo provides menu) {
                                    IntakeMenuWindow(form) { Text("Visit choices", Modifier.size(180.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun details() = ui.onNodeWithText("Jordan Example")

    private fun notice() = ui.onNodeWithText("Customer details hidden")

    private class TestWindow : WindowInfo {
        override var isWindowFocused by mutableStateOf(true)
    }
}
