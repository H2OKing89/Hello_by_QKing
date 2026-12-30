package com.kingpaging.qwelcome.ui.import_pkg

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.core.DataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.ExportResult
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.SharedRead
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferencesSerializer
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportEvent
import com.kingpaging.qwelcome.viewmodel.import_pkg.ImportViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** A real export, the confirmation screen and the write all use the same isolated preferences. */
@RunWith(AndroidJUnit4::class)
class BackupRestoreOutcomeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val job = SupervisorJob()
    private lateinit var store: SettingsStore
    private lateinit var repository: ImportExportRepository

    @Before
    fun setup() {
        val data =
            DataStoreFactory.create(
                serializer = UserPreferencesSerializer,
                scope = CoroutineScope(job + Dispatchers.IO),
                produceFile = { folder.root.resolve("restore.pb") },
            )
        store = SettingsStore(context, dataStore = data)
        repository = ImportExportRepository(store, AndroidResourceProvider(context))
    }

    @After
    fun closeStore() = runBlocking { job.cancelAndJoin() }

    @Test
    fun emptyBackupNamesTheNewSelectionAndKeepsMyProfileAndTemplates() =
        runBlocking {
            val empty = export()
            val other = Template(id = "other", name = "Other message", content = "{{ customer_name }} {{ ssid }}")
            store.saveTemplate(other)
            store.saveTechProfile(TechProfile(name = "Jordan Example"))
            store.setActiveTemplate(other.id)
            val before = store.getRestorableSettings()
            assertEquals(other.id, before.inUseId)

            restore(empty, "“Default” is in use now")

            assertEquals(before.copy(inUseId = DEFAULT_TEMPLATE_ID), store.getRestorableSettings())
        }

    @Test
    fun emptyBackupWithDefaultAlreadyInUseSaysNothingChanged() =
        runBlocking {
            val empty = export()
            store.saveTechProfile(TechProfile(name = "Jordan Example"))
            val before = store.getRestorableSettings()

            restore(empty, "Nothing changed.")

            assertEquals(before, store.getRestorableSettings())
        }

    @Test
    fun pastedProfileBackupStillNeedsConfirmationAndKeepsItsOwnSpaces() =
        runBlocking {
            val profile = TechProfile(name = "Jordan\u00A0Example", dept = "Example Fiber")
            store.saveTechProfile(profile)
            val original = export()
            val paste = original.replaceFirst("\n ", "\n\u00A0")
            assertNotEquals(original, paste)
            store.saveTechProfile(TechProfile())
            assertEquals(SharedRead.BackupWithoutTemplates, repository.readShared(paste))

            restore(paste, "Your backup has been restored.", "Your profile was restored")

            assertEquals(profile, store.getTechProfile())
        }

    @Test
    fun damagedPasteSuggestsTheOriginalFileWithoutOfferingToRestore() =
        runBlocking {
            store.saveTechProfile(TechProfile(name = "Jordan Example"))
            val before = store.getRestorableSettings()
            val damaged = export().replace("\n ", "\n\u00A0").replace("\"templates\"", "\"missing\"")

            paste(damaged)

            val hint = "Try the original file or another backup."
            composeRule.waitUntilExactlyOneExists(hasText(hint, substring = true), 5_000)
            composeRule.onNodeWithText(hint, substring = true).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Jordan Example", substring = true).assertDoesNotExist()
            composeRule.onNodeWithText("Confirm").assertDoesNotExist()
            assertEquals(before, store.getRestorableSettings())
        }

    private suspend fun export() = (repository.exportFullBackup() as ExportResult.Success).json

    private suspend fun restore(
        text: String,
        completion: String,
        toast: String = completion,
    ) {
        val before = store.getRestorableSettings()
        val model = paste(text)
        composeRule.waitUntilExactlyOneExists(hasText("Ready to import"), 5_000)
        assertEquals(before, store.getRestorableSettings())
        composeRule.onNodeWithText("Confirm").performScrollTo().performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Import complete"), 5_000)
        composeRule.onNodeWithText(completion).assertIsDisplayed()
        composeRule.onNodeWithText("Your templates are ready to use.").assertDoesNotExist()
        val event = model.events.replayCache.single() as ImportEvent.ImportSuccess
        assertEquals(toast, importSuccessMessage(context.resources, event.summary))
    }

    private fun paste(text: String): ImportViewModel {
        val model = ImportViewModel(repository, AndroidResourceProvider(context))
        composeRule.setContent {
            CyberpunkTheme {
                ImportScreen(
                    uiState = model.uiState.collectAsState().value,
                    onBack = {},
                    onImportComplete = {},
                    onOpenFile = {},
                    onPaste = { model.onPasteContent(text) },
                    onConfirm = model::onImportConfirmed,
                    onCancel = model::reset,
                )
            }
        }
        composeRule.onNodeWithText("Paste from clipboard").performScrollTo().performClick()
        return model
    }
}
