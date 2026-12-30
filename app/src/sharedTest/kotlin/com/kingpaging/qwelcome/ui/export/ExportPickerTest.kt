package com.kingpaging.qwelcome.ui.export

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.export.ExportUiState
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Exercise the route while a file picker is still open or cannot open on this phone. */
@RunWith(AndroidJUnit4::class)
class ExportPickerTest : ActivityResultRegistryOwner {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val container = AppContainer(context)
    private val viewModel =
        ExportViewModel(container.importExportRepository, container.sharedFiles, context.contentResolver)
    private val haptic = FakeHapticFeedback()
    private val requests = mutableListOf<Int>()
    private var failure: RuntimeException? = null

    override val activityResultRegistry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                val intent = contract.createIntent(context, input)
                assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
                assertEquals("application/json", intent.type)
                assertTrue(intent.getStringExtra(Intent.EXTRA_TITLE).orEmpty().endsWith(".json"))
                requests += requestCode
                failure?.let { throw it }
            }
        }

    @Test
    fun recreationKeepsOnePendingSaveAndCancellingLetsYouRetry() {
        val restoration = showRoute()
        save()
        waitForRequests(1)
        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Share backup").assertIsNotEnabled()
        composeRule.onNodeWithText("Save backup to file").assertIsNotEnabled()
        assertTrue(viewModel.events.replayCache.isEmpty())
        cancelPicker()
        composeRule.onNodeWithText("Share backup").assertIsEnabled()
        save()
        waitForRequests(2)
        cancelPicker()
        assertEquals(ExportUiState.IDLE, viewModel.uiState.value)
        assertTrue(haptic.buzzes.isEmpty())
    }

    @Test
    fun missingOrBlockedPickerReportsOneFailureAndReleasesThePendingSave() {
        showRoute()
        listOf(ActivityNotFoundException(), SecurityException()).forEachIndexed { index, problem ->
            failure = problem
            save()
            waitForRequests(index + 1)
            composeRule.waitUntilExactlyOneExists(hasText("Couldn’t open the file picker.", substring = true), 5_000)
            composeRule.onNodeWithText("Backup saved to file").assertDoesNotExist()
            composeRule.onNodeWithText("Save backup to file").assertIsEnabled()
            composeRule.onNodeWithText("Share backup").assertIsEnabled()
        }
        assertEquals(listOf(HapticFeedbackType.Reject, HapticFeedbackType.Reject), haptic.buzzes)
        failure = null
        save()
        waitForRequests(3)
        cancelPicker()
        assertEquals(ExportUiState.IDLE, viewModel.uiState.value)
        composeRule.onNodeWithText("Couldn’t open the file picker.", substring = true).assertDoesNotExist()
    }

    private fun showRoute(): StateRestorationTester {
        val restoration = StateRestorationTester(composeRule)
        val navigator = FakeNavigator()
        restoration.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalActivityResultRegistryOwner provides this@ExportPickerTest,
                    LocalNavigator provides navigator,
                    LocalHapticFeedback provides haptic,
                ) {
                    ExportRoute(viewModel, onBack = {})
                }
            }
        }
        return restoration
    }

    private fun save() {
        composeRule.onNodeWithText("Save backup to file").performScrollTo().performClick()
    }

    private fun waitForRequests(count: Int) {
        composeRule.waitUntil(5_000) { composeRule.runOnIdle { requests.size == count } }
    }

    private fun cancelPicker() {
        composeRule.runOnIdle {
            assertTrue(activityResultRegistry.dispatchResult(requests.last(), Activity.RESULT_CANCELED, null))
        }
    }
}
