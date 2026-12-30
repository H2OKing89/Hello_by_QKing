@file:Suppress("PackageNaming")

package com.kingpaging.qwelcome.ui.import_pkg

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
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
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.testutil.ImportFixtureProvider
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportRouteActivityResultTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var importViewModel: ImportViewModel
    private lateinit var addTemplatesViewModel: AddTemplatesViewModel
    private var leftImport = false

    @Before
    fun setUp() {
        val application = ApplicationProvider.getApplicationContext<QWelcomeApplication>()
        val container = application.appContainer
        importViewModel =
            ImportViewModel(
                repository = container.importExportRepository,
                resourceProvider = container.resourceProvider,
            )
        addTemplatesViewModel = AddTemplatesViewModel(container.importExportRepository)
        init()

        composeRule.setContent {
            CyberpunkTheme {
                ImportRoute(
                    viewModel = importViewModel,
                    addTemplatesViewModel = addTemplatesViewModel,
                    onBack = { leftImport = true },
                    onImportComplete = {},
                )
            }
        }
    }

    @After
    fun tearDown() {
        release()
    }

    @Test
    fun selectedFileUri_isReadAndItsTemplatesAreShown() {
        chooseTheFixtureFile()

        composeRule.onNodeWithText("Fixture Template").assertIsDisplayed()
        intended(hasAction(Intent.ACTION_OPEN_DOCUMENT), times(1))
    }

    @Test
    fun profileOnlyBackupIsReviewedInSettingsAndRestoredOnlyAfterConfirm() {
        val application = ApplicationProvider.getApplicationContext<QWelcomeApplication>()
        val store = application.appContainer.settingsStore
        val before = runBlocking { store.getRestorableSettings() }
        val uri = ImportFixtureProvider.profileBackupUri(InstrumentationRegistry.getInstrumentation().context)
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(uri)))
        try {
            runBlocking { store.saveTechProfile(TechProfile()) }
            composeRule.onNodeWithText("Select file").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Ready to import").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Jordan Example", substring = true).performScrollTo().assertIsDisplayed()
            assertEquals(TechProfile(), runBlocking { store.getTechProfile() })

            composeRule.onNodeWithText("Confirm").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Your backup has been restored.").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(TechProfile(name = "Jordan Example"), runBlocking { store.getTechProfile() })
            assertEquals(before.templates, runBlocking { store.getRestorableSettings() }.templates)
            intended(hasAction(Intent.ACTION_OPEN_DOCUMENT), times(1))
        } finally {
            runBlocking {
                store.saveTechProfile(before.profile)
                store.setActiveTemplate(before.inUseId)
            }
        }
    }

    @Test
    fun backBeforeAdding_returnsToTheChoiceOfFile() {
        chooseTheFixtureFile()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

        composeRule
            .onNodeWithText(composeRule.activity.getString(R.string.action_select_file))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Fixture Template").assertDoesNotExist()
        assertFalse(leftImport)
        assertFalse(composeRule.activity.isFinishing)
    }

    private fun chooseTheFixtureFile() {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT))
            .respondWith(
                ActivityResult(
                    Activity.RESULT_OK,
                    Intent().setData(
                        ImportFixtureProvider.contentUri(
                            InstrumentationRegistry.getInstrumentation().context,
                        ),
                    ),
                ),
            )

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.action_select_file)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule
                .onAllNodesWithText("Fixture Template")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun stoppedRoute_consumesPendingPickerRequestOnlyOnceAfterRestart() {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT))
            .respondWith(ActivityResult(Activity.RESULT_CANCELED, null))

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        importViewModel.onOpenFileRequest()
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        intended(hasAction(Intent.ACTION_OPEN_DOCUMENT), times(1))
    }
}
