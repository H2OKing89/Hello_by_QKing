package com.kingpaging.qwelcome.ui.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MessageHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val hostState = SnackbarHostState()
    private var result: SnackbarResult? = null

    @Test
    fun action_canBeTappedWhileTheMessageIsStillArriving() {
        composeRule.mainClock.autoAdvance = false
        show(HelloTheme.LAVENDER)
        composeRule.mainClock.advanceTimeBy(SOON)

        action().performClick()
        composeRule.mainClock.advanceTimeBy(SOON)

        composeRule.runOnUiThread { assertEquals(SnackbarResult.ActionPerformed, result) }
    }

    @Test
    fun typedMessage_isCompleteForAScreenReaderFromTheStart() {
        composeRule.mainClock.autoAdvance = false
        show(HelloTheme.MATRIX)
        composeRule.mainClock.advanceTimeBy(SOON)

        message().assertExists()
    }

    @Test
    fun action_staysBesideTheText() {
        show(HelloTheme.LAVENDER)

        assertTrue(message().getBoundsInRoot().right <= action().getBoundsInRoot().left)
    }

    @Test
    fun message_leavesByItself() {
        show(HelloTheme.SYNTHWAVE)
        message().assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(LONGER_THAN_THE_BAR)

        message().assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(SnackbarResult.Dismissed, result) }
    }

    private fun show(theme: HelloTheme) {
        composeRule.setContent {
            CyberpunkTheme(theme = theme) {
                MessageHost(hostState)
                LaunchedEffect(Unit) { result = hostState.showSnackbar(IconMessage(TEXT, LineIcon.CHECK, ACTION)) }
            }
        }
    }

    private fun message() = composeRule.onNodeWithText(TEXT)

    private fun action() = composeRule.onNodeWithText(ACTION)

    private companion object {
        const val TEXT = "Saved"
        const val ACTION = "Undo"
        const val SOON = 100L
        const val LONGER_THAN_THE_BAR = 6_000L
    }
}
