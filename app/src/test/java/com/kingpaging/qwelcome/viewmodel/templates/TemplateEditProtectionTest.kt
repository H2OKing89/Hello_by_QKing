package com.kingpaging.qwelcome.viewmodel.templates

import androidx.datastore.core.DataStoreFactory
import androidx.lifecycle.SavedStateHandle
import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateEditConflict
import com.kingpaging.qwelcome.data.UserPreferencesSerializer
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.testutil.fakeSettingsContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Two independent editor destinations using the same real settings file. */
class TemplateEditProtectionTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val job = SupervisorJob()
    private lateinit var store: SettingsStore
    private val sample = Template(name = "Example", content = "Hello {{ customer_name }}, use {{ ssid }}.")
    private val draft = sample.content + " Older draft."
    private val replacement = sample.content + " Later edit."

    @Before
    fun setup() {
        val data =
            DataStoreFactory.create(
                serializer = UserPreferencesSerializer,
                scope = CoroutineScope(job + Dispatchers.IO),
                produceFile = { folder.root.resolve("editor.pb") },
            )
        store = SettingsStore(fakeSettingsContext(folder.root), data)
        runBlocking { store.saveTemplate(sample) }
    }

    @After
    fun closeStore() = runBlocking { job.cancelAndJoin() }

    @Test
    fun olderEditorKeepsItsDraftAndLeavesTheLaterSaveAlone() = checkCompetingSave(recreate = false)

    @Test
    fun restoredEditorKeepsItsDraftAndLeavesTheLaterSaveAlone() = checkCompetingSave(recreate = true)

    private fun checkCompetingSave(recreate: Boolean) =
        runBlocking {
            withTimeout(8_000) {
                val handle = editorHandle()
                val older = open(handle)
                older.updateContent(draft)
                val newer = open()
                newer.updateTemplate("Later name", replacement)
                newer.uiState.first { it.savedTemplateId == sample.id }
                val saved = store.getTemplate(sample.id)
                assertEquals(replacement, saved?.content)

                val editor = if (recreate) open(restore(handle)) else older
                assertEquals(draft, editor.uiState.value.contentText)
                editor.updateTemplate(editor.uiState.value.name, draft)
                val state = editor.uiState.first { !it.isSaving }
                assertEquals(saved, store.getTemplate(sample.id))
                assertEquals(TemplateEditConflict.CHANGED, state.conflict)
                assertNull(state.savedTemplateId)
                assertEquals(sample.name, state.name)
                assertEquals(draft, state.contentText)
            }
        }

    @Test
    fun simultaneousEditorsHaveOneWinnerAndOneRecoverableDraft() =
        runBlocking {
            withTimeout(8_000) {
                val editors = listOf(open(), open())
                val states =
                    editors
                        .mapIndexed { index, editor ->
                            async {
                                editor.updateTemplate("Name $index", sample.content + " $index")
                                editor.uiState.first { !it.isSaving }
                            }
                        }.awaitAll()

                val winner = states.single { it.isSaveCompleted }
                val blocked = states.single { it.conflict == TemplateEditConflict.CHANGED }
                val stored = store.getUserTemplates().single()
                assertEquals(winner.name, stored.name)
                assertEquals(winner.contentText, stored.content)
                assertNotEquals(stored.content, blocked.contentText)
                assertNull(blocked.savedTemplateId)
            }
        }

    @Test
    fun restoringOnlyANameEditKeepsTheOldTextAfterASharedTemplateReplacesIt() =
        runBlocking {
            val handle = editorHandle()
            open(handle).updateName("Draft name")
            store.setActiveTemplate(sample.id)
            val incoming = sample.copy(content = replacement)
            store.addSharedTemplates(listOf(incoming), mapOf(sample.id to sample))
            assertEquals(replacement, store.getTemplate(sample.id)?.content)

            val restored = open(restore(handle))
            assertEquals(sample.content, restored.uiState.value.contentText)
            assertEquals(TemplateEditConflict.CHANGED, restored.save().conflict)
            assertEquals(replacement, store.getActiveTemplate().content)
        }

    @Test
    fun restoringAnUncontestedDraftPreservesItsRightToSave() =
        runBlocking {
            val handle = editorHandle()
            open(handle).updateContent(draft)
            val other = Template.create("Other", replacement)
            store.saveTemplate(other)
            store.setActiveTemplate(other.id)

            val restored = open(restore(handle))
            assertFalse(restored.uiState.value.hasDetachedDraft)
            assertEquals(sample.id, restored.save().savedTemplateId)
            assertEquals(draft, store.getTemplate(sample.id)?.content)
            assertEquals(other, store.getActiveTemplate())
        }

    @Test
    fun deletedOriginalAfterRecreationCanOnlyBeSavedUnderANewId() =
        runBlocking {
            val handle = editorHandle()
            store.setActiveTemplate(sample.id)
            open(handle).updateContent(draft)
            store.deleteTemplate(sample.id)

            val restored = open(restore(handle))
            assertEquals(TemplateEditConflict.DELETED, restored.save().conflict)
            assertTrue(store.getUserTemplates().isEmpty())
            restored.reloadTemplate()
            assertEquals(draft, restored.uiState.value.contentText)
            restored.saveAsCopy()
            val id = restored.finished().savedTemplateId
            assertNotEquals(sample.id, id)
            assertNull(store.getTemplate(sample.id))
            assertEquals(DEFAULT_TEMPLATE_ID, store.getActiveTemplateId())
            val copy = store.getUserTemplates().single()
            assertEquals(id, copy.id)
            assertEquals(draft, copy.content)
            assertEquals(sample.name, copy.name)
        }

    @Test
    fun conflictAndCopyResultSurviveRecreationEvenWhenTheSourceIsGone() =
        runBlocking {
            val handle = editorHandle()
            val vm = open(handle)
            vm.updateContent(draft)
            store.saveTemplate(sample.copy(content = replacement))
            assertEquals(TemplateEditConflict.CHANGED, vm.save().conflict)
            val nextHandle = restore(handle)
            val restored = open(nextHandle)
            assertEquals(TemplateEditConflict.CHANGED, restored.uiState.value.conflict)

            store.deleteTemplate(sample.id)
            restored.reloadTemplate()
            val deleted = restored.finished()
            assertEquals(TemplateEditConflict.DELETED, deleted.conflict)
            assertEquals(draft, deleted.contentText)
            restored.saveAsCopy()
            val copy = restored.finished()
            assertTrue(copy.isSaveCompleted)
            val reopened = open(restore(nextHandle))
            assertEquals(copy.savedTemplateId, reopened.uiState.value.savedTemplateId)
            assertNull(reopened.uiState.value.conflict)
            reopened.saveAsCopy()
            assertEquals(copy.savedTemplateId, store.getUserTemplates().single().id)
        }

    @Test
    fun reloadDiscardsOnlyAfterReadingTheLatestVersionAndResetsTheDraftAcrossRecreation() =
        runBlocking {
            val handle = editorHandle()
            val vm = open(handle)
            vm.updateContent(draft)
            store.saveTemplate(sample.copy(content = replacement))
            assertEquals(TemplateEditConflict.CHANGED, vm.save().conflict)
            val latest = sample.copy(name = "Latest", content = replacement + "!")
            store.restoreFullBackup(listOf(latest), null, null)
            vm.reloadTemplate()
            val refreshed = vm.finished()
            assertFalse(refreshed.isDirty)
            assertNull(refreshed.conflict)
            assertEquals(latest.name, refreshed.name)
            assertEquals(latest.content, refreshed.contentText)
            val reopened = open(restore(handle))
            assertFalse(reopened.uiState.value.isDirty)
            assertEquals(latest.content, reopened.uiState.value.contentText)
            reopened.updateName("Intentional change")
            assertEquals(sample.id, reopened.save().savedTemplateId)
            assertEquals(latest.content, store.getTemplate(sample.id)?.content)
        }

    @Test
    fun legacyDraftWithoutOriginalVersionNeverAdoptsTheCurrentOneOnRetry() =
        runBlocking {
            val handle = editorHandle()
            handle["editorName"] = "Older"
            handle["editorContent"] = draft
            val old = open(handle)
            assertEquals(TemplateEditConflict.UNVERIFIED, old.save().conflict)
            old.keepEditing()
            old.updateContent(draft + "!")
            val restored = open(restore(handle))
            assertEquals(TemplateEditConflict.UNVERIFIED, restored.save().conflict)
            assertEquals(sample, store.getTemplate(sample.id))
            assertEquals(draft + "!", restored.uiState.value.contentText)
        }

    @Test
    fun anUntouchedOrRevertedEditorOpensTheLatestVersion() =
        runBlocking {
            val handle = editorHandle()
            val vm = open(handle)
            vm.updateName("Trying a name")
            vm.updateName(sample.name)
            store.saveTemplate(sample.copy(content = replacement))

            val restored = open(restore(handle))
            assertFalse(restored.uiState.value.isDirty)
            assertEquals(replacement, restored.uiState.value.contentText)
            restored.updateName("Fresh change")
            assertEquals(sample.id, restored.save().savedTemplateId)
        }

    private suspend fun TemplateEditorViewModel.save(): TemplateEditorUiState {
        updateTemplate(uiState.value.name, uiState.value.contentText)
        return finished()
    }

    private suspend fun TemplateEditorViewModel.finished(): TemplateEditorUiState =
        withTimeout(5_000) { uiState.first { !it.isSaving } }

    private fun editorHandle() = SavedStateHandle(mapOf("templateId" to sample.id))

    private fun restore(handle: SavedStateHandle) =
        SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) })

    private suspend fun open(handle: SavedStateHandle = editorHandle()): TemplateEditorViewModel {
        val editor = TemplateEditorViewModel(handle, store, FakeResourceProvider())
        withTimeout(5_000) { editor.uiState.first { !it.isLoading } }
        return editor
    }
}
