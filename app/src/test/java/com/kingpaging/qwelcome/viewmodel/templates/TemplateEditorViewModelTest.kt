package com.kingpaging.qwelcome.viewmodel.templates

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MAX_TEMPLATE_NAME_LENGTH
import com.kingpaging.qwelcome.data.NEW_TEMPLATE_ID
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateEditConflict
import com.kingpaging.qwelcome.data.editVersion
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TemplateEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsStore = mockk<SettingsStore>(relaxed = true)
    private val resourceProvider = FakeResourceProvider()
    private val template =
        Template(
            id = "template-id",
            name = "Existing",
            content = "Hello {{ customer_name }}, SSID: {{ ssid }}",
            tags = listOf("Install"),
        )

    @Before
    fun setup() {
        every { settingsStore.defaultTemplateContent } returns template.content
        coEvery { settingsStore.getTemplate(template.id) } returns template
        coEvery { settingsStore.saveTemplateEdit(any(), any(), any(), any()) } returns null
    }

    @Test
    fun `existing template route loads persisted template`() =
        runTest {
            val viewModel = createViewModel(template.id)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertEquals(template, state.template)
            assertEquals(template.name, state.name)
            assertEquals(template.content, state.contentText)
        }

    @Test
    fun `new template route uses default content`() =
        runTest {
            val viewModel = createViewModel(NEW_TEMPLATE_ID)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(NEW_TEMPLATE_ID, state.template?.id)
            assertEquals("", state.name)
            assertEquals(template.content, state.contentText)
        }

    @Test
    fun `missing template route finishes loading without template`() =
        runTest {
            coEvery { settingsStore.getTemplate("missing") } returns null

            val viewModel = createViewModel("missing")
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isLoading)
            assertNull(viewModel.uiState.value.template)
        }

    @Test
    fun `saved draft replaces persisted template fields after recreation`() =
        runTest {
            val savedStateHandle =
                SavedStateHandle(
                    mapOf(
                        "templateId" to template.id,
                        "editorName" to "Restored name",
                        "editorContent" to "Restored {{ customer_name }} on {{ ssid }}",
                        "editorShowDiscardDialog" to true,
                    ),
                )

            val viewModel = TemplateEditorViewModel(savedStateHandle, settingsStore, resourceProvider)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Restored name", state.name)
            assertEquals("Restored {{ customer_name }} on {{ ssid }}", state.contentText)
            assertTrue(state.showDiscardDialog)
        }

    @Test
    fun `draft mutations are written to SavedStateHandle`() =
        runTest {
            val savedStateHandle = SavedStateHandle(mapOf("templateId" to template.id))
            val viewModel = TemplateEditorViewModel(savedStateHandle, settingsStore, resourceProvider)
            advanceUntilIdle()

            viewModel.updateName("Draft")
            viewModel.updateContent("Draft {{ customer_name }} {{ ssid }}")
            viewModel.toggleDiscardDialog(true)

            assertEquals("Draft", savedStateHandle.get<String>("editorName"))
            assertEquals("Draft {{ customer_name }} {{ ssid }}", savedStateHandle.get<String>("editorContent"))
            assertEquals(true, savedStateHandle.get<Boolean>("editorShowDiscardDialog"))
        }

    @Test
    fun `a long paste keeps whole characters and draft spaces across recreation`() =
        runTest {
            val handle = SavedStateHandle(mapOf("templateId" to NEW_TEMPLATE_ID))
            val viewModel = TemplateEditorViewModel(handle, settingsStore, resourceProvider)
            advanceUntilIdle()

            val draft = " " + "🎉".repeat(MAX_TEMPLATE_NAME_LENGTH - 2) + " "
            viewModel.updateName(draft + "extra")
            assertEquals(draft, viewModel.uiState.value.name)

            val recreated = TemplateEditorViewModel(handle, settingsStore, resourceProvider)
            advanceUntilIdle()
            assertEquals(draft, recreated.uiState.value.name)
        }

    @Test
    fun `create allows fifty emoji and drops only the excess after trimming`() =
        runTest {
            val viewModel = createViewModel(NEW_TEMPLATE_ID)
            advanceUntilIdle()
            val name = "🎉".repeat(MAX_TEMPLATE_NAME_LENGTH)

            viewModel.createTemplate("  ${name}extra  ", template.content)
            advanceUntilIdle()

            coVerify { settingsStore.saveTemplate(match { it.name == name }) }
        }

    @Test
    fun `editing the message preserves an imported name ending in an emoji at the limit`() =
        runTest {
            val name = "A".repeat(MAX_TEMPLATE_NAME_LENGTH - 1) + "🎉"
            val imported = template.copy(name = name)
            coEvery { settingsStore.getTemplate(template.id) } returns imported
            val viewModel = createViewModel(template.id)
            advanceUntilIdle()

            viewModel.updateTemplate(viewModel.uiState.value.name, template.content + "!")
            advanceUntilIdle()

            coVerify {
                settingsStore.saveTemplateEdit(template.id, imported.editVersion(), name, template.content + "!")
            }
        }

    @Test
    fun `create saves sanitized template and keeps its ID for the library`() =
        runTest {
            val stored = slot<Template>()
            coEvery { settingsStore.saveTemplate(capture(stored)) } returns Unit
            val savedStateHandle = SavedStateHandle(mapOf("templateId" to NEW_TEMPLATE_ID))
            val viewModel = TemplateEditorViewModel(savedStateHandle, settingsStore, resourceProvider)
            advanceUntilIdle()

            // Nobody listens here, as when the app is in the background.
            viewModel.createTemplate("  New template  ", template.content)
            advanceUntilIdle()

            assertEquals("New template", stored.captured.name)
            assertEquals(stored.captured.id, viewModel.uiState.value.savedTemplateId)

            val recreated = TemplateEditorViewModel(savedStateHandle, settingsStore, resourceProvider)
            advanceUntilIdle()
            assertEquals(stored.captured.id, recreated.uiState.value.savedTemplateId)
        }

    @Test
    fun `update saves existing template and keeps its ID for the library`() =
        runTest {
            val viewModel = createViewModel(template.id)
            advanceUntilIdle()

            val content = "Hi {{customer_name}}, SSID: {{ssid}}"
            viewModel.updateTemplate("Updated", content)
            advanceUntilIdle()

            coVerify { settingsStore.saveTemplateEdit(template.id, template.editVersion(), "Updated", content) }
            coVerify(exactly = 0) { settingsStore.saveTemplate(any()) }
            assertEquals(template.id, viewModel.uiState.value.savedTemplateId)
        }

    @Test
    fun `update emits error when persisted template is missing`() =
        runTest {
            coEvery { settingsStore.getTemplate("missing-template") } returns null
            val viewModel = createViewModel("missing-template")
            advanceUntilIdle()
            val expectedMessage = resourceProvider.getString(R.string.error_template_update_failed)

            viewModel.events.test {
                viewModel.updateTemplate(
                    "Missing",
                    template.content,
                )
                advanceUntilIdle()

                assertEquals(expectedMessage, (awaitItem() as TemplateEditorEvent.Error).message)
                coVerify(exactly = 0) { settingsStore.saveTemplate(any()) }
            }
        }

    @Test
    fun `invalid content emits error without saving`() =
        runTest {
            val viewModel = createViewModel(NEW_TEMPLATE_ID)
            advanceUntilIdle()
            val expectedMessage =
                resourceProvider.getString(
                    R.string.error_template_missing_placeholders,
                    listOf(R.string.label_placeholder_customer, R.string.label_placeholder_ssid)
                        .joinToString { resourceProvider.getString(it) },
                )

            viewModel.events.test {
                viewModel.createTemplate("Invalid", "Missing placeholders")
                advanceUntilIdle()

                assertEquals(expectedMessage, (awaitItem() as TemplateEditorEvent.Error).message)
                assertEquals(expectedMessage, viewModel.uiState.value.contentError)
                coVerify(exactly = 0) { settingsStore.saveTemplate(any()) }
            }
        }

    @Test
    fun `second save is ignored while first write is suspended and after completion`() =
        runTest {
            val writeGate = CompletableDeferred<Unit>()
            coEvery { settingsStore.saveTemplate(any()) } coAnswers { writeGate.await() }
            val viewModel = createViewModel(NEW_TEMPLATE_ID)
            advanceUntilIdle()

            viewModel.createTemplate("New", template.content)
            viewModel.createTemplate("Duplicate", template.content)
            assertTrue(viewModel.uiState.value.isSaving)
            runCurrent()
            coVerify(exactly = 1) { settingsStore.saveTemplate(any()) }

            writeGate.complete(Unit)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSaving)
            assertTrue(viewModel.uiState.value.isSaveCompleted)

            viewModel.createTemplate("Again", template.content)
            advanceUntilIdle()
            coVerify(exactly = 1) { settingsStore.saveTemplate(any()) }
        }

    @Test
    fun `failed write releases save guard for retry`() =
        runTest {
            coEvery { settingsStore.saveTemplate(any()) } throws IOException("Disk full")
            val viewModel = createViewModel(NEW_TEMPLATE_ID)
            advanceUntilIdle()

            viewModel.createTemplate("New", template.content)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSaving)
            assertFalse(viewModel.uiState.value.isSaveCompleted)

            coEvery { settingsStore.saveTemplate(any()) } returns Unit
            viewModel.createTemplate("Retry", template.content)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isSaveCompleted)
            coVerify(exactly = 2) { settingsStore.saveTemplate(any()) }
        }

    @Test
    fun `a failed reload keeps the draft and version until a successful retry`() =
        runTest {
            val handle = SavedStateHandle(mapOf("templateId" to template.id))
            val vm = TemplateEditorViewModel(handle, settingsStore, resourceProvider)
            coEvery { settingsStore.saveTemplateEdit(any(), any(), any(), any()) } returns TemplateEditConflict.CHANGED
            vm.updateTemplate("My draft", template.content)
            coEvery { settingsStore.getTemplate(template.id) } throws IOException("unavailable")

            vm.events.test {
                vm.reloadTemplate()
                val error = resourceProvider.getString(R.string.error_template_reload_failed)
                assertEquals(error, (awaitItem() as TemplateEditorEvent.Error).message)
            }
            assertEquals("My draft", vm.uiState.value.name)
            assertEquals(TemplateEditConflict.CHANGED, vm.uiState.value.conflict)
            assertFalse(vm.uiState.value.isSaving)
            assertEquals(template.editVersion(), handle.get<String>("editorOriginalVersion"))

            val latest = template.copy(name = "Latest")
            coEvery { settingsStore.getTemplate(template.id) } returns latest
            vm.reloadTemplate()
            assertEquals(latest.name, vm.uiState.value.name)
            assertNull(vm.uiState.value.conflict)
            assertEquals(latest.editVersion(), handle.get<String>("editorOriginalVersion"))
        }

    @Test
    fun `a failed initial read can retry without losing or accepting a restored draft`() =
        runTest {
            val handle = SavedStateHandle(mapOf("templateId" to template.id))
            TemplateEditorViewModel(handle, settingsStore, resourceProvider).updateName("Draft")
            coEvery { settingsStore.getTemplate(template.id) } throws IOException("unavailable")

            val restored = TemplateEditorViewModel(handle, settingsStore, resourceProvider)
            assertTrue(restored.uiState.value.loadFailed)
            restored.updateTemplate("Never saved", template.content)
            coVerify(exactly = 0) { settingsStore.saveTemplateEdit(any(), any(), any(), any()) }

            coEvery { settingsStore.getTemplate(template.id) } returns template.copy(name = "Newer")
            restored.retryLoad()
            assertFalse(restored.uiState.value.loadFailed)
            assertTrue(restored.uiState.value.hasDetachedDraft)
            assertEquals("Draft", restored.uiState.value.name)
            assertEquals(template.editVersion(), handle.get<String>("editorOriginalVersion"))
        }

    @Test
    fun `failed copies can retry and repeated taps cannot start a second copy or reload`() =
        runTest {
            val vm = createViewModel(template.id)
            coEvery { settingsStore.saveTemplateEdit(any(), any(), any(), any()) } returns TemplateEditConflict.CHANGED
            vm.updateTemplate("Draft", template.content)
            coEvery { settingsStore.saveTemplateCopy(any(), any()) } throws IOException("unavailable")
            vm.saveAsCopy()
            assertFalse(vm.uiState.value.isSaving)
            assertEquals(TemplateEditConflict.CHANGED, vm.uiState.value.conflict)
            assertEquals("Draft", vm.uiState.value.name)

            val gate = CompletableDeferred<String>()
            coEvery { settingsStore.saveTemplateCopy(any(), any()) } coAnswers { gate.await() }
            vm.saveAsCopy()
            vm.keepEditing()
            vm.reloadTemplate()
            vm.saveAsCopy()
            assertTrue(vm.uiState.value.isSaving)
            assertEquals(TemplateEditConflict.CHANGED, vm.uiState.value.conflict)
            gate.complete("copy")
            advanceUntilIdle()
            vm.saveAsCopy()
            coVerify(exactly = 2) { settingsStore.saveTemplateCopy("Draft", template.content) }
            coVerify(exactly = 1) { settingsStore.getTemplate(template.id) }
            assertEquals("copy", vm.uiState.value.savedTemplateId)
        }

    private fun createViewModel(templateId: String): TemplateEditorViewModel =
        TemplateEditorViewModel(
            SavedStateHandle(mapOf("templateId" to templateId)),
            settingsStore,
            resourceProvider,
        )
}
