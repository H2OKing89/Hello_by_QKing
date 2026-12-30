package com.kingpaging.qwelcome.ui.templates

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateEditConflict
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.UserPreferencesSerializer
import com.kingpaging.qwelcome.navigation.Routes
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class TemplateConflictTest {
    @get:Rule
    val ui = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val job = SupervisorJob()
    private lateinit var store: SettingsStore
    private val haptic = FakeHapticFeedback()
    private val original = Template.create("Visit", "Hi {{ customer_name }}, try {{ ssid }}.")
    private val changed = original.copy(content = original.content + " New version.")
    private val draft = original.content + " My draft."
    private val results = mutableListOf<Pair<String, Boolean>>()
    private var closed = 0
    private var editorInstances = 0

    @Volatile
    private var failRead = false

    @Before
    fun setup() {
        val file =
            DataStoreFactory.create(
                serializer = UserPreferencesSerializer,
                scope = CoroutineScope(job + Dispatchers.IO),
                produceFile = { folder.root.resolve("editor.pb") },
            )
        val data =
            object : DataStore<UserPreferences> by file {
                override val data =
                    flow {
                        if (failRead) throw IOException("unavailable")
                        emitAll(file.data)
                    }
            }
        store = SettingsStore(context, data)
        runBlocking {
            store.saveTemplate(original)
            store.setActiveTemplate(original.id)
        }
    }

    @After
    fun closeStore() = runBlocking { job.cancelAndJoin() }

    @Test
    fun recreatedDraftKeepsBothVersionsAndReturnsTheCopyAsNewOnce() {
        val restoration = edit()
        runBlocking { store.saveTemplate(changed) }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("Edit template")
        save()
        waitFor("Template changed")
        assertEquals(0, closed)
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
        assertEquals(listOf(changed), runBlocking { store.getUserTemplates() })

        restoration.emulateSavedInstanceStateRestore()
        waitFor("Template changed")
        assertEquals(3, editorInstances)
        assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes)
        ui.onNodeWithText("Save as a copy").performClick()
        waitForClose()

        val copy = runBlocking { store.getUserTemplates().last() }
        assertNotEquals(original.id, copy.id)
        assertEquals("Visit (2)", copy.name)
        assertEquals(draft, copy.content)
        assertEquals(changed, runBlocking { store.getActiveTemplate() })
        assertEquals(listOf(copy.id to true), results)
    }

    @Test
    fun keepEditingAndReloadUseTheCorrectTextFieldEvenAfterRecreation() {
        val restoration = edit()
        runBlocking { store.saveTemplate(changed) }
        save()
        waitFor("Template changed")
        ui.onNodeWithText("Keep editing").performClick()
        ui.onNodeWithText("Edit message").performClick()
        field().assertTextContains(draft)
        field().performTextReplacement(draft + " More.")
        ui.onNodeWithText("Done").performClick()
        save()
        waitFor("Template changed")
        val latest = changed.copy(name = "Latest", content = changed.content + " Latest.")
        runBlocking { store.saveTemplate(latest) }
        ui.onNodeWithText("Reload").performClick()
        waitFor(latest.name)
        ui.onNodeWithContentDescription("Save").assertIsNotEnabled()
        ui.onNodeWithText("Edit message").performClick()
        field().assertTextContains(latest.content)
        restoration.emulateSavedInstanceStateRestore()
        waitFor("Done")
        field().assertTextContains(latest.content)
        ui.onNodeWithText("Done").performClick()
        ui.onNode(hasSetTextAction()).performTextReplacement("Reviewed")
        save()
        waitForClose()
        assertEquals(listOf(original.id to false), results)
        val stored = runBlocking { store.getActiveTemplate() }
        assertEquals("Reviewed", stored.name)
        assertEquals(latest.content, stored.content)
    }

    @Test
    fun deletedSourceDoesNotCloseARestoredDraftOrOfferReload() {
        val restoration = edit()
        runBlocking { store.deleteTemplate(original.id) }
        restoration.emulateSavedInstanceStateRestore()
        waitFor("Edit template")
        save()
        waitFor("Template deleted")
        ui.onNodeWithText("Reload").assertDoesNotExist()
        ui.onNodeWithText("Save as a copy").assertIsEnabled()
        ui.onNodeWithText("Keep editing").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Your changes will be lost.").assertIsDisplayed()
        ui.onNodeWithText("Keep editing").performClick()
        assertEquals(0, closed)
        assertNull(runBlocking { store.getTemplate(original.id) })
    }

    @Test
    fun restoredDraftCanKeepEditingWhenTheFirstReadFailsWithoutLosingProtection() {
        val restoration = edit()
        runBlocking { store.saveTemplate(changed) }
        failRead = true
        restoration.emulateSavedInstanceStateRestore()
        waitFor("Try again")
        ui.onNodeWithText("Template deleted").assertDoesNotExist()
        ui.onNodeWithText("Keep editing").performClick()
        waitFor("Edit message")
        ui.onNodeWithText("Edit message").performClick()
        field().assertTextContains(draft)
        ui.onNodeWithText("Done").performClick()
        failRead = false
        save()
        waitFor("Template changed")
        assertEquals(changed, runBlocking { store.getActiveTemplate() })
        assertEquals(0, closed)
    }

    @Test
    fun allChoicesStayReachableAtDoubleTextSize() {
        ui.setContent {
            CyberpunkTheme {
                // A dialog owns its density. Apply the test scale inside that window.
                Dialog(onDismissRequest = {}) {
                    val larger = Density(LocalDensity.current.density, fontScale = 2f)
                    CompositionLocalProvider(LocalDensity provides larger) {
                        Box(Modifier.requiredSize(300.dp, 400.dp)) {
                            TemplateConflictContent(TemplateEditConflict.CHANGED, false, {}, {}, {})
                        }
                    }
                }
            }
        }
        for (label in listOf("Save as a copy", "Reload", "Keep editing")) {
            ui
                .onNodeWithText(label)
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
            val layout = mutableListOf<TextLayoutResult>()
            val text = ui.onNodeWithText(label, useUnmergedTree = true)
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layout)) }
            val density = layout.single().layoutInput.density
            assertEquals(2f, density.fontScale, 0f)
        }
    }

    /** Restore Compose's field state and a fresh view model with only the values Android kept. */
    private fun edit(): StateRestorationTester {
        val restoration = StateRestorationTester(ui)
        restoration.setContent {
            // Drop every view model. Navigation has to reconstruct the editor's SavedStateHandle itself.
            val owner =
                remember {
                    object : ViewModelStoreOwner {
                        override val viewModelStore = ViewModelStore()
                    }
                }
            DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
            CyberpunkTheme {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalHapticFeedback provides haptic) {
                    NavHost(rememberNavController(), startDestination = Routes.TemplateEditor(original.id)) {
                        composable<Routes.TemplateEditor> {
                            val vm =
                                viewModel {
                                    editorInstances++
                                    TemplateEditorViewModel(
                                        createSavedStateHandle(),
                                        store,
                                        AndroidResourceProvider(context),
                                    )
                                }
                            TemplateEditorRoute(
                                viewModel = vm,
                                onBack = { closed++ },
                                onSaved = { id, created -> results += id to created },
                            )
                        }
                    }
                }
            }
        }
        waitFor("Edit message")
        ui.onNodeWithText("Edit message").performClick()
        field().performTextReplacement(draft)
        ui.onNodeWithText("Done").performClick()
        ui.onNodeWithContentDescription("Save").assertIsEnabled()
        return restoration
    }

    private fun save() = ui.onNodeWithContentDescription("Save").performClick()

    private fun field() = ui.onNodeWithTag(TEMPLATE_CONTENT_FIELD_TEST_TAG)

    private fun waitFor(text: String) {
        ui.waitUntil(timeoutMillis = 5_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(text).assertIsDisplayed()
    }

    private fun waitForClose() {
        ui.waitUntil(timeoutMillis = 5_000) { ui.runOnIdle { closed == 1 } }
    }
}
