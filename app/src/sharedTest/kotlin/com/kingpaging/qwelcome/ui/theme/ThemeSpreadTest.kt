package com.kingpaging.qwelcome.ui.theme

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeSpreadTest {
    private val motion =
        object : MotionDurationScale {
            override var scaleFactor = 1f
        }

    @get:Rule
    val composeRule = createComposeRule(effectContext = motion)

    private val spread = ThemeSpread().apply { onPageOpened() }
    private var wanted by mutableStateOf(ShownTheme(HelloTheme.LAVENDER, isDark = false))
    private var pageColor = Color.Unspecified

    @Test
    fun aTappedTheme_isThereInTheEnd_andWhatWasTypedStays() {
        setContent()
        composeRule.onNode(hasSetTextAction()).performTextInput("Jordan Example")

        choose(HelloTheme.MATRIX, isDark = true)

        composeRule.waitForIdle()
        assertShown(HelloTheme.MATRIX.look.dark)
        composeRule.onNode(hasSetTextAction()).assertTextEquals("Jordan Example")
    }

    @Test
    fun aTapDuringTheChange_winsOverTheFirstOne() {
        setContent()
        composeRule.mainClock.autoAdvance = false
        choose(HelloTheme.TEAL)
        composeRule.mainClock.advanceTimeBy(HALFWAY)
        assertShown(HelloTheme.TEAL.look.light)

        choose(HelloTheme.KITSUNE)

        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertShown(HelloTheme.KITSUNE.look.light)
    }

    @Test
    fun oldLook_goesWithThePage() {
        onlyOnAPhone("takes a picture of the screen")
        setContent()
        composeRule.mainClock.autoAdvance = false
        choose(HelloTheme.TEAL)
        // The phone draws and takes the picture in its own time, whatever the clock of the test says.
        composeRule.waitUntil {
            composeRule.mainClock.advanceTimeByFrame()
            spread.isShowingOldLook
        }

        composeRule.runOnUiThread { spread.onPageClosed() }

        composeRule.runOnUiThread { assertFalse(spread.isShowingOldLook) }
    }

    @Test
    fun noPicture_isTakenAfterThePageHasGone() {
        setContent()
        composeRule.mainClock.autoAdvance = false
        choose(HelloTheme.TEAL)
        composeRule.runOnUiThread { spread.onPageClosed() }

        repeat(FRAMES) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.runOnUiThread { assertFalse(spread.isShowingOldLook) }
        }
        assertShown(HelloTheme.TEAL.look.light)
    }

    @Test
    fun aChangeNobodyTapped_happensAtOnce() {
        setContent()
        composeRule.runOnUiThread { spread.startFrom(Offset.Zero) }
        // That tap changed nothing, and the phone turns dark later.
        SystemClock.sleep(LATER)
        composeRule.mainClock.autoAdvance = false

        change(wanted.copy(isDark = true))

        composeRule.mainClock.advanceTimeByFrame()
        assertShown(HelloTheme.LAVENDER.look.dark)
    }

    @Test
    fun withoutAnimations_nothingSpreads() {
        motion.scaleFactor = 0f
        setContent()
        composeRule.mainClock.autoAdvance = false

        choose(HelloTheme.TEAL)

        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        assertShown(HelloTheme.TEAL.look.light)
    }

    private fun choose(
        theme: HelloTheme,
        isDark: Boolean = false,
    ) {
        composeRule.runOnUiThread { spread.startFrom(Offset(50f, 50f)) }
        change(ShownTheme(theme, isDark))
    }

    private fun change(to: ShownTheme) =
        composeRule.runOnUiThread {
            wanted = to
            // Otherwise a stopped clock does not hear of it.
            Snapshot.sendApplyNotifications()
        }

    private fun assertShown(look: ModeLook) =
        composeRule.runOnUiThread { assertEquals(look.scheme.background, pageColor) }

    private fun setContent() {
        composeRule.setContent {
            val layer = rememberGraphicsLayer()
            val shown = spread.themeFor(wanted, layer)
            CyberpunkTheme(theme = shown.theme, darkTheme = shown.isDark) {
                pageColor = MaterialTheme.colorScheme.background
                Box(Modifier.spreading(spread, layer).fillMaxSize()) { BasicTextField(rememberTextFieldState()) }
            }
        }
    }

    private companion object {
        const val HALFWAY = 250L
        const val FRAMES = 20
        const val LATER = 1_100L
    }
}
