package com.kingpaging.qwelcome.ui.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.core.DataStore
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.toProto
import com.kingpaging.qwelcome.di.LocalSettingsViewModel
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeAppUpdater
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.settings.SettingsViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** Exercise the same selection, profile draft and save callbacks as the Settings screen. */
@RunWith(AndroidJUnit4::class)
class SettingsSignatureTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences = MutableStateFlow(UserPreferences.getDefaultInstance())
    private val visit = Template("visit", "Home visit", "Hi {{customer_name}}, use {{ssid}}.")
    private val signed = visit.copy(content = visit.content + "\n{{\u00a0tech_signature\t}}")

    @Test
    fun builtInTemplate_explainsHowToCustomizeACopyAndSavingLeavesItAlone() {
        showSettings()
        openProfile()
        assertHint(R.string.settings_profile_signature_builtin, "Default")

        nameField().performScrollTo().performTextReplacement("Jordan Example")
        saveProfile()

        assertHint(R.string.settings_profile_signature_builtin, "Default")
        val saved = preferences.value
        assertEquals("Jordan Example", saved.techProfile.name)
        assertEquals("", saved.activeTemplateId)
        assertEquals(0, saved.templatesCount)
    }

    @Test
    fun signatureDetail_distinguishesEmptyUnsavedSavedAndClearedProfiles() {
        select(signed)
        showSettings()
        openProfile()
        assertHint(R.string.settings_profile_signature_setup)

        nameField().performScrollTo().performTextReplacement("Jordan Example")
        assertHint(R.string.settings_profile_signature_pending)
        saveProfile()
        assertHint(R.string.settings_profile_signature_included)

        nameField().performScrollTo().performTextReplacement("   ")
        assertHint(R.string.settings_profile_signature_clearing)
        saveProfile()
        assertHint(R.string.settings_profile_signature_setup)
        assertEquals(visit.id, preferences.value.activeTemplateId)
    }

    @Test
    fun changesToTheTemplateInUse_refreshTheHintAndKeepTheDraft() {
        select(visit.copy(name = "Default", content = visit.content + " Signature: tech_signature"))
        showSettings()
        openProfile()
        assertHint(R.string.settings_profile_signature_missing, "Default")
        nameField().performScrollTo().performTextReplacement("Jordan Example")

        select(signed)
        assertHint(R.string.settings_profile_signature_pending)
        select(visit)
        assertHint(R.string.settings_profile_signature_missing)
        select(signed.copy(id = "other", name = "Follow-up"))
        assertHint(R.string.settings_profile_signature_pending, "Follow-up")
        nameField().assertTextContains("Jordan Example")
        assertEquals("", preferences.value.techProfile.name)
    }

    @Test
    fun overview_onlyOffersSetupWhenEverySignatureLineIsBlank() {
        select(signed)
        showSettings()
        text(R.string.settings_profile_setup).assertIsDisplayed()
        text(R.string.settings_profile_setup_hint).assertIsDisplayed()

        setProfile(TechProfile(name = "Jordan Example"))
        composeRule.onNodeWithText("Jordan Example").assertIsDisplayed()
        text(R.string.settings_profile_setup_hint).assertDoesNotExist()

        setProfile(TechProfile(dept = "Example Fiber"))
        composeRule.onNodeWithText("Example Fiber").assertIsDisplayed()
        text(R.string.settings_profile_setup).assertDoesNotExist()
        openProfile()
        assertHint(R.string.settings_profile_signature_included)
    }

    @Test
    fun savedSignaturePreview_trimsDetailsAndSkipsBlankLines() {
        select(signed)
        setProfile(TechProfile("  Jordan Example  ", "   ", "  Example Fiber "))
        showSettings()
        openProfile()
        assertHint(R.string.settings_profile_signature_included)
        composeRule.onNodeWithText("Jordan Example\nExample Fiber").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun brokenTemplate_withSignatureStillNeedsRepair() {
        select(signed.copy(content = signed.content + " {{ pasword }}"))
        setProfile(TechProfile(dept = "Example Fiber"))
        showSettings()
        openProfile()
        assertHint(R.string.settings_profile_signature_blocked)
        text(R.string.settings_profile_signature_included, visit.name).assertDoesNotExist()
    }

    @Test
    fun missingSelection_doesNotClaimDefaultIsInUse() {
        preferences.value =
            preferences.value
                .toBuilder()
                .setActiveTemplateId("missing")
                .build()
        showSettings()
        text(R.string.settings_templates_summary).assertExists()
        text(R.string.text_currently_using_template, "Default").assertDoesNotExist()
        openProfile()
        text(R.string.settings_profile_editor_description).assertIsDisplayed()
        text(R.string.settings_profile_signature_builtin, "Default").assertDoesNotExist()
    }

    @Test
    fun readFailure_omitsTheOldTemplateAdviceAndKeepsTheDraft() {
        select(signed)
        val available = MutableStateFlow(true)
        showSettings(readsWhile(available))
        openProfile()
        nameField().performScrollTo().performTextReplacement("Jordan Example")
        assertHint(R.string.settings_profile_signature_pending)

        available.value = false

        text(R.string.settings_profile_editor_description).performScrollTo().assertIsDisplayed()
        text(R.string.settings_profile_signature_pending, visit.name).assertDoesNotExist()
        text(R.string.settings_profile_signature_builtin, "Default").assertDoesNotExist()
        nameField().assertTextContains("Jordan Example")
    }

    @Test
    fun failedFirstRead_offersReloadInsteadOfSetupAndRetriesUntilTheProfileLoads() {
        val original = TechProfile("Jordan Example", "Technician", "Example Fiber")
        setProfile(original)
        val available = MutableStateFlow(false)
        showSettings(readsWhile(available))

        text(R.string.error_profile_read).assertIsDisplayed()
        text(R.string.settings_profile_setup).assertDoesNotExist()
        text(R.string.settings_profile_edit).assertDoesNotExist()
        text(R.string.action_reload_profile).performClick()
        text(R.string.error_profile_read).assertIsDisplayed()
        assertEquals(original.toProto(), preferences.value.techProfile)

        available.value = true
        text(R.string.action_reload_profile).performClick()
        composeRule.onNodeWithText(original.name).assertIsDisplayed()
        openProfile()
        nameField().assertTextContains(original.name)
        text(R.string.settings_profile_saved_status).assertIsDisplayed()
        text(R.string.action_save_profile).assertDoesNotExist()
    }

    @Test
    fun savingNameAfterReadFailurePreservesUntouchedFields() {
        select(signed)
        val original = TechProfile(title = "Technician", dept = "Example Fiber")
        setProfile(original)
        val available = MutableStateFlow(true)
        showSettings(readsWhile(available))
        openProfile()
        composeRule.onNodeWithText("Technician\nExample Fiber").performScrollTo().assertIsDisplayed()
        nameField().performScrollTo().performTextReplacement("Jordan Example")
        assertHint(R.string.settings_profile_signature_pending)
        available.value = false
        text(R.string.error_profile_read).assertIsDisplayed()
        text(R.string.settings_profile_saved_status).assertDoesNotExist()
        text(R.string.action_save_profile).assertDoesNotExist()
        nameField().assertTextContains("Jordan Example")
        composeRule.onNodeWithText("Jordan Example\nTechnician\nExample Fiber").assertExists()
        assertEquals(original.toProto(), preferences.value.techProfile)

        available.value = true
        text(R.string.action_reload_profile).performClick()
        assertHint(R.string.settings_profile_signature_pending)
        assertEquals(original.toProto(), preferences.value.techProfile)
        saveProfile()
        assertEquals(original.copy(name = "Jordan Example").toProto(), preferences.value.techProfile)
    }

    @Test
    fun savingAfterReload_keepsAnUntouchedFieldThatChangedJustBeforeTheWrite() {
        val original = TechProfile(title = "Technician")
        setProfile(original)
        val available = MutableStateFlow(true)
        showSettings(readsWhile(available)) {
            // Another write completed after the draft was displayed, before this transaction read it.
            setProfile(original.copy(dept = "Example Fiber"))
        }
        openProfile()
        nameField().performScrollTo().performTextReplacement("Jordan Example")
        available.value = false
        text(R.string.error_profile_read).assertIsDisplayed()
        available.value = true
        text(R.string.action_reload_profile).performClick()
        saveProfile()

        val expected = original.copy(name = "Jordan Example", dept = "Example Fiber")
        assertEquals(expected.toProto(), preferences.value.techProfile)
        composeRule.onNodeWithText("Jordan Example\nTechnician\nExample Fiber").assertExists()
    }

    @Test
    fun retry_keepsAnIntentionalClearAndPicksUpNewValuesForUntouchedFields() {
        val original = TechProfile(name = "Jordan Example")
        setProfile(original)
        val available = MutableStateFlow(true)
        showSettings(readsWhile(available))
        openProfile()
        nameField().performScrollTo().performTextReplacement("")
        available.value = false
        text(R.string.error_profile_read).assertIsDisplayed()
        text(R.string.action_save_profile).assertDoesNotExist()

        val latest = original.copy(title = "Technician", dept = "Example Fiber")
        setProfile(latest)
        available.value = true
        text(R.string.action_reload_profile).performClick()
        composeRule.waitUntilExactlyOneExists(hasText("Technician\nExample Fiber"), timeoutMillis = 5_000)
        saveProfile()
        assertEquals(latest.copy(name = "").toProto(), preferences.value.techProfile)
    }

    private fun readsWhile(available: Flow<Boolean>) =
        available.combine(preferences) { readable, settings ->
            if (!readable) throw IOException("unavailable")
            settings
        }

    private fun select(template: Template) {
        preferences.value =
            preferences.value
                .toBuilder()
                .clearTemplates()
                .addTemplates(template.toProto())
                .setActiveTemplateId(template.id)
                .build()
    }

    private fun setProfile(profile: TechProfile) {
        preferences.value =
            preferences.value
                .toBuilder()
                .setTechProfile(profile.toProto())
                .build()
    }

    private fun showSettings(
        reads: Flow<UserPreferences> = preferences,
        beforeWrite: () -> Unit = {},
    ) {
        val dataStore =
            object : DataStore<UserPreferences> {
                override val data = reads

                override suspend fun updateData(
                    transform: suspend (UserPreferences) -> UserPreferences,
                ): UserPreferences {
                    beforeWrite()
                    return transform(preferences.value).also { preferences.value = it }
                }
            }
        val store = SettingsStore(context, dataStore)
        val resources = AndroidResourceProvider(context)
        composeRule.setContent {
            val settings = viewModel { SettingsViewModel(store, resources, FakeAppUpdater()) }
            val selection = viewModel { TemplateSelectionViewModel(store, resources) }
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalSettingsViewModel provides settings,
                    LocalTemplateSelectionViewModel provides selection,
                ) {
                    SettingsRoute(onBack = {})
                }
            }
        }
    }

    private fun openProfile() {
        text(R.string.settings_profile_edit).performScrollTo().performClick()
    }

    private fun saveProfile() {
        // Reloading a draft restores the action only when the new profile has arrived.
        val save = text(R.string.action_save_profile)
        composeRule.waitUntil(timeoutMillis = 5_000) { save.isDisplayed() }
        save.performClick()
        // Saving dismisses the keyboard while the profile update reaches the screen.
        val saved = text(R.string.settings_profile_saved_status)
        composeRule.waitUntil(timeoutMillis = 5_000) { saved.isDisplayed() }
    }

    private fun assertHint(
        @StringRes id: Int,
        name: String = visit.name,
    ) {
        text(id, name).performScrollTo().assertIsDisplayed()
    }

    private fun nameField() =
        composeRule.onNode(hasText(context.getString(R.string.label_tech_name)) and hasSetTextAction())

    private fun text(
        @StringRes id: Int,
        vararg args: String,
    ) = composeRule.onNodeWithText(context.getString(id, *args))
}
