package com.kingpaging.qwelcome.ui.export

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents.init
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.Intents.release
import androidx.test.espresso.intent.VerificationModes.times
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.QWelcomeApplication
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.ImportValidationResult
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.ImportFixtureProvider
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.export.ExportUiState
import com.kingpaging.qwelcome.viewmodel.export.ExportViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExportRouteActivityResultTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var exportViewModel: ExportViewModel
    private val application = ApplicationProvider.getApplicationContext<QWelcomeApplication>()
    private val haptic = FakeHapticFeedback()
    private val navigator = FakeNavigator()

    @Before
    fun setUp() {
        val container = application.appContainer
        exportViewModel =
            ExportViewModel(
                repository = container.importExportRepository,
                sharedFiles = container.sharedFiles,
                contentResolver = container.contentResolver,
            )
        init()

        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalNavigator provides navigator,
                    LocalHapticFeedback provides haptic,
                ) {
                    ExportRoute(
                        viewModel = exportViewModel,
                        onBack = {},
                    )
                }
            }
        }
    }

    @After
    fun tearDown() {
        release()
    }

    @Test
    fun cancellingDocumentPicker_emitsExactlyOnePickerLaunchPerSaveRequest() {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_CANCELED, null))

        repeat(2) {
            save()
            waitForIdleExport()
        }

        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(2))
        assertTrue(haptic.buzzes.isEmpty())
        composeRule.onNodeWithText("Backup saved to file").assertDoesNotExist()
    }

    @Test
    fun secondSaveRequestBeforeThePickerOpens_opensItOnceWithoutAnError() {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_CANCELED, null))

        composeRule.runOnIdle {
            exportViewModel.onSaveToFileRequested()
            exportViewModel.onSaveToFileRequested()
            exportViewModel.onShareRequested()
        }
        waitForIdleExport()

        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(1))
        assertTrue(haptic.buzzes.isEmpty())
        assertTrue(navigator.fileCalls.isEmpty())
        save()
        waitForIdleExport()
        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(2))
    }

    @Test
    fun stoppedRoute_consumesPendingPickerRequestOnlyOnceAfterRestart() {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_CANCELED, null))

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        exportViewModel.onSaveToFileRequested()
        composeRule.waitUntil(5_000) { exportViewModel.events.replayCache.isNotEmpty() }
        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(0))

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitForIdleExport()
        restart()
        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(1))
    }

    @Test
    fun shareHandsOffOneReadableFileWithoutAnnouncingASave() {
        composeRule.onNodeWithText("Share backup").performScrollTo().performClick()
        waitForIdleExport()
        restart()

        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(0))
        val shared = navigator.fileCalls.single()
        assertEquals("Full backup from Hello by QKing", shared.subject)
        assertEquals(shared.fileName, shared.uri.lastPathSegment)
        assertValidBackup(shared.uri)
        composeRule.onNodeWithText("Backup saved to file").assertDoesNotExist()
        assertTrue(haptic.buzzes.isEmpty())
    }

    @Test
    fun aSuccessfulWriteConfirmsOnceAndProducesAReadableBackup() {
        val uri = runBlocking { application.appContainer.sharedFiles.write("chosen.json", "old".repeat(500)) }
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))

        save()
        waitForMessage("Backup saved to file")
        assertValidBackup(uri)
        restart()

        assertEquals(listOf(HapticFeedbackType.Confirm), haptic.buzzes)
        intended(hasAction(Intent.ACTION_CREATE_DOCUMENT), times(1))
    }

    @Test
    fun aRefusedWriteReportsFailureAndAllowsRetry() {
        val readOnly = ImportFixtureProvider.contentUri(InstrumentationRegistry.getInstrumentation().context)
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(readOnly)))

        save()
        waitForMessage(application.getString(R.string.toast_failed_save_file))

        composeRule.onNodeWithText("Backup saved to file").assertDoesNotExist()
        composeRule.onNodeWithText("Save backup to file").assertIsEnabled()
        composeRule.onNodeWithText("Share backup").assertIsEnabled()
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
    }

    private fun save() {
        composeRule
            .onNodeWithText("Save backup to file")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
    }

    private fun waitForIdleExport() {
        composeRule.waitUntil(5_000) { exportViewModel.uiState.value == ExportUiState.IDLE }
        composeRule.waitForIdle()
    }

    private fun restart() {
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
    }

    private fun waitForMessage(message: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText(message).assertIsDisplayed()
    }

    private fun assertValidBackup(uri: Uri) {
        val content =
            checkNotNull(application.contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() }
        val result = runBlocking { application.appContainer.importExportRepository.validateImport(content) }
        assertTrue(result is ImportValidationResult.ValidFullBackup)
    }
}
