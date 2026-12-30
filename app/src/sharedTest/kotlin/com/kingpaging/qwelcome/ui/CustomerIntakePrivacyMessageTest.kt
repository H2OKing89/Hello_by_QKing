package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The time limit explains the empty form once, in a bar that leaves by itself. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakePrivacyMessageTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private val clock = FakeTimeProvider()
    private var inFront by mutableStateOf(true)
    private lateinit var viewModel: CustomerIntakeViewModel
    private lateinit var templateViewModel: TemplateSelectionViewModel

    @Before
    fun setUp() {
        val settingsStore = SettingsStore(appContext)
        val resourceProvider = AndroidResourceProvider(appContext)
        viewModel =
            CustomerIntakeViewModel(
                SavedStateHandle(),
                settingsStore,
                resourceProvider,
                clock,
                enableForegroundInactivityTimer = false,
            )
        templateViewModel = TemplateSelectionViewModel(settingsStore, resourceProvider)
        composeRule.setContent {
            CyberpunkTheme {
                val host = LocalWindowInfo.current
                val window =
                    remember(host) {
                        object : WindowInfo by host {
                            override val isWindowFocused: Boolean
                                get() = inFront && host.isWindowFocused
                        }
                    }
                CompositionLocalProvider(
                    LocalWindowInfo provides window,
                    LocalCustomerIntakeViewModel provides viewModel,
                    LocalTemplateSelectionViewModel provides templateViewModel,
                    LocalNavigator provides FakeNavigator(),
                ) {
                    CustomerIntakeRoute(onOpenSettings = {})
                }
            }
        }
        nameField().performTextInput("Jordan Example")
        composeRule.waitForIdle()
    }

    @Test
    fun thePrivacyNoticeWaitsWhileALiveRecentsCardKeepsTheActivityResumed() {
        composeRule.runOnIdle { inFront = false }
        reachTheLimit()
        composeRule.mainClock.advanceTimeBy(LONGER_THAN_THE_BAR)
        message().assertDoesNotExist()
        composeRule.runOnIdle {
            assertTrue(viewModel.uiState.value.clearedForPrivacy)
            assertEquals("", viewModel.uiState.value.customerName)
            inFront = true
        }
        message().assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(LONGER_THAN_THE_BAR)
        message().assertDoesNotExist()
    }

    @Test
    fun message_leavesByItselfAndStaysAway() {
        reachTheLimit()
        message().assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(LONGER_THAN_THE_BAR)
        message().assertDoesNotExist()

        leaveTheApp()
        comeBack()
        message().assertDoesNotExist()
    }

    @Test
    fun message_waitsUntilTheAppIsInFront() {
        leaveTheApp()
        reachTheLimit()
        composeRule.mainClock.advanceTimeBy(LONGER_THAN_THE_BAR)

        comeBack()

        message().assertIsDisplayed()
    }

    @Test
    fun message_comesBackWhenTheAppWasLeftTooSoon() {
        reachTheLimit()
        message().assertIsDisplayed()

        leaveTheApp()
        comeBack()

        message().assertIsDisplayed()
    }

    @Test
    fun message_leavesWhenTheNextDetailIsTyped() {
        reachTheLimit()
        message().assertIsDisplayed()

        nameField().performTextInput("C")

        message().assertDoesNotExist()
        composeRule.runOnIdle { assertEquals("C", viewModel.uiState.value.customerName) }
    }

    @Test
    fun message_isNotPushedAwayByATemplateError() {
        reachTheLimit()

        composeRule.runOnUiThread { templateViewModel.selectTemplate("deleted-meanwhile") }
        composeRule.waitForIdle()

        message().assertIsDisplayed()
        composeRule.runOnIdle { assertTrue(viewModel.uiState.value.clearedForPrivacy) }
    }

    private fun reachTheLimit() {
        clock.advanceBy(PRIVACY_LIMIT)
        composeRule.runOnUiThread { viewModel.checkInactivityTimeout() }
        composeRule.waitForIdle()
    }

    private fun leaveTheApp() {
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
    }

    private fun comeBack() {
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        // On a phone, RESUMED can arrive before the window is back in front of the technician.
        val activity = composeRule.activity
        composeRule.waitUntil(5_000) { composeRule.runOnUiThread { activity.hasWindowFocus() } }
        composeRule.waitForIdle()
    }

    private fun message() = composeRule.onNodeWithText(appContext.getString(R.string.intake_cleared_for_privacy))

    private fun nameField() =
        composeRule.onNode(
            hasSetTextAction() and hasText(appContext.getString(R.string.label_customer_name), substring = true),
        )

    private companion object {
        const val PRIVACY_LIMIT = 10 * 60 * 1000L
        const val LONGER_THAN_THE_BAR = 6_000L
    }
}
