package com.kingpaging.qwelcome.ui.templates

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.core.DataStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.toProto
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListViewModel
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class TemplateLibrarySearchScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val networkTemplate =
        Template(id = "repair", name = "Repair visit", content = "Hi {{ customer_name }}, use {{ ssid }}.")
    private val otherTemplate =
        Template(id = "appointment", name = "Appointment", content = "Hi {{ customer_name }}, see you soon.")
    private val detailLabel get() = context.getString(R.string.label_placeholder_ssid)

    @Test
    fun theLibraryFindsTemplatesByTheDetailLabelAndByTheOriginalPlaceholder() {
        showLibrary()
        val search = searchField()

        for (query in listOf(detailLabel, "{{ssid}}")) {
            search.performTextReplacement(query)
            composeRule.onNodeWithText(networkTemplate.name).assertIsDisplayed()
            composeRule.onNodeWithText(otherTemplate.name).assertDoesNotExist()
        }
    }

    @Test
    fun typingAPlaceholderOneCharacterAtATime_keepsTheMatchingCardVisible() {
        val viewModel = showLibrary()
        val search = searchField()
        var query = ""

        for (character in "{{ssid}}") {
            query += character
            search.performTextInput(character.toString())
            composeRule.onNodeWithText(networkTemplate.name).assertIsDisplayed()
            assertEquals(query, viewModel.uiState.value.searchQuery)
            if (query.startsWith("{{s")) composeRule.onNodeWithText(otherTemplate.name).assertDoesNotExist()
        }
    }

    @Test
    fun returningFromTheEditor_keepsASearchThatMatchesTheSavedCardsDetailLabel() {
        val savedWasShown = AtomicBoolean(false)
        val viewModel =
            showLibrary(
                query = detailLabel,
                saved = SavedTemplate(networkTemplate.id, isNew = false),
                onSavedShown = { savedWasShown.set(true) },
            )

        composeRule.waitUntil(5_000) { savedWasShown.get() }
        assertEquals(detailLabel, viewModel.uiState.value.searchQuery)
        composeRule.onNodeWithText(networkTemplate.name).assertIsDisplayed()
        composeRule.onNodeWithText(otherTemplate.name).assertDoesNotExist()
    }

    private fun searchField() =
        composeRule.onNode(
            hasContentDescription(context.getString(R.string.content_desc_search_templates)) and hasSetTextAction(),
            useUnmergedTree = true,
        )

    private fun showLibrary(
        query: String = "",
        saved: SavedTemplate? = null,
        onSavedShown: () -> Unit = {},
    ): TemplateListViewModel {
        val prefs =
            UserPreferences
                .newBuilder()
                .addTemplates(networkTemplate.toProto())
                .addTemplates(otherTemplate.toProto())
                .setActiveTemplateId(networkTemplate.id)
                .build()
        val dataStore =
            object : DataStore<UserPreferences> {
                override val data = flowOf(prefs)

                override suspend fun updateData(
                    transform: suspend (UserPreferences) -> UserPreferences,
                ): UserPreferences = error("This test reads settings only")
            }
        val store = SettingsStore(context, dataStore = dataStore)
        val resources = AndroidResourceProvider(context)
        val viewModel = TemplateListViewModel(store, resources, ImportExportRepository(store, resources), SharedFiles(context))
        viewModel.updateSearchQuery(query)

        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(LocalNavigator provides FakeNavigator()) {
                    TemplateListRoute(
                        viewModel = viewModel,
                        onBack = {},
                        onOpenEditor = {},
                        onAddTemplates = {},
                        onTemplateChosen = {},
                        saved = saved,
                        onSavedShown = onSavedShown,
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) { !viewModel.uiState.value.isLoading }
        return viewModel
    }
}
