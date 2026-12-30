package com.kingpaging.qwelcome.ui

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.datastore.core.DataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.MainActivity
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.toProto
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private const val CUSTOMER_NAME = "Jordan Example"
private const val TIMEOUT_MILLIS = 5_000L

@RunWith(AndroidJUnit4::class)
class MainActivityDraftLifecycleTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val navigator = FakeNavigator()
    private val readsStarted = AtomicInteger()
    private val pendingRead = CompletableDeferred<UserPreferences>()
    private val currentActivity = AtomicReference<MainActivity>()
    private lateinit var viewModel: CustomerIntakeViewModel
    private lateinit var textDraft: Job
    private lateinit var shareDraft: Job
    private lateinit var shownForm: CustomerIntakeUiState

    @Test
    fun openingSettings_cancelsBothDraftsAsSoonAsTheIntakeDestinationChanges() =
        withPendingDrafts { scenario ->
            composeRule
                .onNodeWithContentDescription(application.getString(R.string.content_desc_settings))
                .performSemanticsAction(SemanticsActions.OnClick) { openSettings ->
                    assertTrue(openSettings())
                    // Settings enters in the same activity. The read can finish before the transition does.
                    finishReadAndCheckCancellation()
                }
            scenario.onActivity { assertEquals(Lifecycle.State.RESUMED, it.lifecycle.currentState) }
            assertTrue(navigator.smsCalls.isEmpty() && navigator.shareCalls.isEmpty())

            composeRule
                .onNodeWithContentDescription(application.getString(R.string.content_desc_back))
                .performSemanticsAction(SemanticsActions.OnClick)
            assertFormAndRetry(scenario)
        }

    @Test
    fun switchingAway_discardsPendingTextAndShareAndKeepsTheForm() =
        withPendingDrafts { scenario ->
            scenario.moveToState(Lifecycle.State.CREATED)
            finishReadAndCheckCancellation()
            scenario.moveToState(Lifecycle.State.RESUMED)
            assertFormAndRetry(scenario)
        }

    @Test
    fun rotatingThePhone_cancelsPendingDraftsAndKeepsTheFormInTheRecreatedActivity() =
        withPendingDrafts { scenario ->
            val original = currentActivity.get()
            scenario.onActivity {
                it.requestedOrientation =
                    if (it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    }
            }
            composeRule.waitUntil(TIMEOUT_MILLIS) { currentActivity.get() !== original }

            finishReadAndCheckCancellation()
            // The new activity exists before its window has focus. The form stays covered until then.
            composeRule.waitUntil(TIMEOUT_MILLIS) {
                composeRule.runOnUiThread { currentActivity.get().hasWindowFocus() }
            }
            assertFormAndRetry(scenario)
        }

    @Test
    fun liveRecentsTakingOnlyWindowFocus_cancelsBothDraftsAndKeepsTheForm() =
        withPendingDrafts { scenario ->
            scenario.onActivity {
                it.onWindowFocusChanged(false)
                assertEquals(Lifecycle.State.RESUMED, it.lifecycle.currentState)
            }
            finishReadAndCheckCancellation()
            scenario.onActivity { it.onWindowFocusChanged(true) }
            assertFormAndRetry(scenario)
        }

    @Test
    fun losingTheActivePaneWhileStillResumed_cancelsTheDraftButKeepsTheVisibleForm() =
        withPendingDrafts { scenario ->
            scenario.onActivity {
                // Android can report lost top-resumed status without sending ON_PAUSE in split screen.
                it.onTopResumedActivityChanged(false)
                assertEquals(Lifecycle.State.RESUMED, it.lifecycle.currentState)
            }

            finishReadAndCheckCancellation()
            scenario.onActivity { it.onTopResumedActivityChanged(true) }
            assertFormAndRetry(scenario)
        }

    private fun withPendingDrafts(test: (ActivityScenario<MainActivity>) -> Unit) {
        val installViewModel = InstallIntakeViewModel()
        application.registerActivityLifecycleCallbacks(installViewModel)
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val textButton = application.getString(R.string.action_sms)
                composeRule.waitUntil(TIMEOUT_MILLIS) {
                    composeRule.onAllNodesWithText(textButton).fetchSemanticsNodes().isNotEmpty()
                }
                scenario.onActivity {
                    viewModel = ViewModelProvider(it)[CustomerIntakeViewModel::class.java]
                    viewModel.onCustomerNameChanged(CUSTOMER_NAME)
                    viewModel.onCustomerPhoneChanged("5025550123")
                    viewModel.onSsidChanged("Example-Home-5G")
                    viewModel.onPasswordChanged("fiber-demo-2026")
                    viewModel.onAccountNumberChanged("EX-001")
                    shownForm = viewModel.uiState.value
                    textDraft = viewModel.onSmsClicked(navigator)
                    shareDraft = viewModel.onShareClicked(navigator)
                }
                composeRule.waitUntil(TIMEOUT_MILLIS) { readsStarted.get() == 2 }
                test(scenario)
            }
        } finally {
            application.unregisterActivityLifecycleCallbacks(installViewModel)
        }
    }

    private fun finishReadAndCheckCancellation() {
        assertTrue(textDraft.isCancelled)
        assertTrue(shareDraft.isCancelled)
        val template = Template(id = "repair", name = "Repair", content = "Hello {{ customer_name }}, use {{ ssid }}.")
        pendingRead.complete(
            UserPreferences
                .newBuilder()
                .addTemplates(template.toProto())
                .setActiveTemplateId(template.id)
                .build(),
        )
    }

    private fun assertFormAndRetry(scenario: ActivityScenario<MainActivity>) {
        composeRule.onNodeWithText(CUSTOMER_NAME).assertIsDisplayed()
        scenario.onActivity {
            assertSame(viewModel, ViewModelProvider(it)[CustomerIntakeViewModel::class.java])
            assertEquals(shownForm, viewModel.uiState.value)
            assertTrue(navigator.smsCalls.isEmpty())
            assertTrue(navigator.shareCalls.isEmpty())
            viewModel.onSmsClicked(navigator)
            viewModel.onShareClicked(navigator)
        }
        composeRule.waitUntil(TIMEOUT_MILLIS) { navigator.smsCalls.size == 1 && navigator.shareCalls.size == 1 }
        assertEquals("+15025550123", navigator.smsCalls.single().phoneNumber)
        assertEquals(navigator.smsCalls.single().message, navigator.shareCalls.single().message)
    }

    private inner class InstallIntakeViewModel : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) {
            if (activity !is MainActivity) return
            val factory = viewModelFactory { initializer { createIntakeViewModel() } }
            ViewModelProvider(activity, factory)[CustomerIntakeViewModel::class.java]
            currentActivity.set(activity)
        }

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private fun createIntakeViewModel(): CustomerIntakeViewModel {
        val dataStore =
            object : DataStore<UserPreferences> {
                override val data =
                    flow {
                        readsStarted.incrementAndGet()
                        emit(pendingRead.await())
                    }

                override suspend fun updateData(
                    transform: suspend (UserPreferences) -> UserPreferences,
                ): UserPreferences = error("This test reads settings only")
            }
        return CustomerIntakeViewModel(
            SavedStateHandle(),
            SettingsStore(application, dataStore = dataStore),
            AndroidResourceProvider(application),
        )
    }
}
