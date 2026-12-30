package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.core.DataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.protoDataStore
import com.kingpaging.qwelcome.data.toProto
import com.kingpaging.qwelcome.di.AppContainer
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.navigation.AppNavGraph
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.resetTemplates
import com.kingpaging.qwelcome.ui.templates.TEMPLATE_CONTENT_FIELD_TEST_TAG
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** Follow Fix through the real editor and back to the same intake form. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakeTemplateFixTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val container = AppContainer(context)
    private val navigator = FakeNavigator()
    private val haptic = FakeHapticFeedback()
    private val clock = FakeTimeProvider()
    private val working = Template("working", "Standard visit", "Hi {{ customer_name }}, use {{ ssid }}.")
    private val broken = Template("broken", "Repair visit", "Hi {{ customer_name }}.")
    private val pickerSnapshot = MutableStateFlow<UserPreferences?>(null)
    private lateinit var intake: CustomerIntakeViewModel

    @After
    fun tearDown() = storeCall { context.resetTemplates() }

    @Test
    fun rejectedChoice_opensThatTemplateAndOnlyUseNowChangesTheSelection() {
        showIntake()
        choose(broken)
        openFix()
        saveRepair()

        waitForText(context.getString(R.string.action_use_now))
        composeRule.onNodeWithText(working.name).assertIsDisplayed()
        assertEquals(listOf(HapticFeedbackType.Reject, HapticFeedbackType.Confirm), haptic.buzzes)
        assertEquals(working.id, activeId())
        text(R.string.action_use_now).performClick()
        waitForText(broken.name)
        assertEquals(broken.id, activeId())
        assertFormAndNoDraft()
    }

    @Test
    fun textAndShareWithABrokenActiveTemplate_canCancelOrRepairAndRequireAFreshTap() {
        showIntake(active = broken)
        text(R.string.action_sms).performClick()
        openFix(R.string.error_template_cannot_send)
        button(R.string.content_desc_back).performClick()
        waitForText(broken.name)
        assertFormAndNoDraft()

        button(R.string.action_share).performClick()
        openFix(R.string.error_template_cannot_send)
        saveRepair()
        waitForText(context.getString(R.string.toast_template_updated, broken.name))
        text(R.string.action_use_now).assertDoesNotExist()
        assertEquals(broken.id, activeId())
        assertFormAndNoDraft()

        button(R.string.action_share).performClick()
        composeRule.waitUntil(TIMEOUT) { composeRule.runOnIdle { navigator.shareCalls.isNotEmpty() } }
        assertEquals("Ready, Jordan Example. Use Example-Home-5G.", navigator.shareCalls.single().message)
    }

    @Test
    fun conflictingRepairCanSaveACopyWithoutChangingTheActiveMessageOrOpeningADraft() {
        showIntake(active = broken)
        button(R.string.action_share).performClick()
        openFix(R.string.error_template_cannot_send)
        val later = broken.copy(content = "Newer, {{ customer_name }}. Use {{ ssid }}.")
        storeCall { container.settingsStore.saveTemplate(later) }

        saveRepair()
        waitForText(context.getString(R.string.action_save_template_copy))
        text(R.string.action_save_template_copy).performClick()
        waitForText(context.getString(R.string.toast_template_created, "Repair visit (2)"))
        waitForText(context.getString(R.string.action_use_now))
        assertEquals(later, storeCall { container.settingsStore.getActiveTemplate() })
        assertFormAndNoDraft()

        text(R.string.action_use_now).performClick()
        waitForText("Repair visit (2)")
        val inUse = storeCall { container.settingsStore.getActiveTemplate() }
        assertEquals("Ready, {{ customer_name }}. Use {{ ssid }}.", inUse.content)
        assertFormAndNoDraft()
    }

    @Test
    fun choosingAWorkingTemplate_dismissesTheOldFix() {
        showIntake()
        choose(broken)
        waitForText(context.getString(R.string.action_fix))

        choose(working)

        text(R.string.action_fix).assertDoesNotExist()
        assertEquals(working.id, activeId())
        assertFormAndNoDraft()
    }

    @Test
    fun undoReplacesFix_andASecondRejectionCannotDisplaceUndoOrQueueAnotherFix() {
        showIntake()
        choose(broken)
        waitForText(context.getString(R.string.action_fix))
        button(R.string.content_desc_new_customer).performClick()
        text(R.string.action_undo).assertIsDisplayed()
        text(R.string.action_fix).assertDoesNotExist()

        composeRule.runOnIdle { haptic.buzzes.clear() }
        choose(broken)
        waitForRejection()

        text(R.string.action_fix).assertDoesNotExist()
        text(R.string.action_undo).performClick()
        text(R.string.action_fix).assertDoesNotExist()
        assertFormAndNoDraft()
    }

    @Test
    fun blockedShare_leavesThePrivacyMessageUntilItFinishes() {
        showIntake(active = broken)
        expireForm()
        text(R.string.intake_cleared_for_privacy).assertIsDisplayed()
        button(R.string.action_share).performClick()
        waitForRejection()

        text(R.string.intake_cleared_for_privacy).assertIsDisplayed()
        assertTrue(intake.uiState.value.clearedForPrivacy)
        text(R.string.action_fix).assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(6_000L)
        text(R.string.intake_cleared_for_privacy).assertDoesNotExist()
        text(R.string.action_fix).assertDoesNotExist()
        assertTrue(navigator.shareCalls.isEmpty())
    }

    @Test
    fun privacyTimeoutInEditor_takesPriorityOverRepairConfirmation() {
        showIntake()
        choose(broken)
        openFix()
        expireForm()
        saveRepair()

        waitForText(context.getString(R.string.intake_cleared_for_privacy))
        text(R.string.action_use_now).assertDoesNotExist()
        assertFalse(intake.uiState.value.hasCustomerData)
        assertTrue(intake.uiState.value.clearedForPrivacy)
        assertEquals(working.id, activeId())
    }

    @Test
    fun renamingWhileFixingWaitsForTheUpdatedName() {
        showIntake(active = broken, delayPicker = true)
        button(R.string.action_share).performClick()
        openFix(R.string.error_template_cannot_send)
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Repaired visit")
        saveRepair()
        waitForText(context.getString(R.string.label_template))
        val saved = storeCall { context.protoDataStore.data.first() }
        assertEquals("Repaired visit", saved.templatesList.single { it.id == broken.id }.name)
        assertEquals(broken.id, saved.activeTemplateId)
        composeRule.onNodeWithText(context.getString(R.string.toast_template_updated, broken.name)).assertDoesNotExist()

        composeRule.runOnIdle { pickerSnapshot.value = saved }
        waitForText("Repaired visit")
        waitForText(context.getString(R.string.toast_template_updated, "Repaired visit"))
        text(R.string.action_use_now).assertDoesNotExist()
        assertEquals(broken.id, activeId())
        assertFormAndNoDraft()
    }

    @Test
    fun aNewCopyStillOffersUseNowWhenIntakeReturnsBeforeThePickerRefreshes() {
        saveCopyBeforePickerRefresh()
        val copyId = refreshPicker()
        waitForText(context.getString(R.string.toast_template_created, "Repair visit (2)"))
        text(R.string.action_use_now).assertIsDisplayed()
        assertEquals(broken.id, activeId())
        assertEquals(listOf(HapticFeedbackType.Confirm), haptic.buzzes)
        assertFormAndNoDraft()

        text(R.string.action_use_now).performClick()
        waitForText("Repair visit (2)")
        assertEquals(copyId, activeId())
        assertFormAndNoDraft()
    }

    @Test
    fun choosingAnotherTemplateCancelsDelayedConfirmation() {
        saveCopyBeforePickerRefresh()
        choose(working)
        waitForText(working.name)
        assertEquals(working.id, activeId())
        text(R.string.action_use_now).assertDoesNotExist()
        assertTrue(haptic.buzzes.isEmpty())
        assertFormAndNoDraft()
    }

    @Test
    fun reloadingAfterAPickerFailureDoesNotReplayTheOldConfirmation() {
        saveCopyBeforePickerRefresh()
        composeRule.runOnIdle { pickerSnapshot.value = null }
        waitForText(context.getString(R.string.action_reload_templates))
        refreshPicker()
        text(R.string.action_reload_templates).performClick()

        waitForText(broken.name)
        text(R.string.action_use_now).assertDoesNotExist()
        assertTrue(haptic.buzzes.isEmpty())
        assertEquals(broken.id, activeId())
        assertFormAndNoDraft()
    }

    @Test
    fun clearingTheFormCancelsDelayedConfirmationAndLeavesUndoAlone() {
        saveCopyBeforePickerRefresh()
        button(R.string.content_desc_new_customer).performClick()
        text(R.string.action_undo).assertIsDisplayed()
        refreshPicker()
        text(R.string.action_use_now).assertDoesNotExist()
        text(R.string.action_undo).performClick()
        assertFormAndNoDraft()
        text(R.string.action_use_now).assertDoesNotExist()
    }

    @Test
    fun pausingIntakeCancelsDelayedConfirmation() {
        saveCopyBeforePickerRefresh()
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        refreshPicker()
        text(R.string.action_use_now).assertDoesNotExist()
        assertTrue(haptic.buzzes.isEmpty())
        assertFormAndNoDraft()
    }

    @Test
    fun aDelayedConfirmationCannotReplaceThePrivacyNotice() {
        saveCopyBeforePickerRefresh()
        expireForm()
        waitForText(context.getString(R.string.intake_cleared_for_privacy))
        refreshPicker()
        text(R.string.intake_cleared_for_privacy).assertIsDisplayed()
        text(R.string.action_use_now).assertDoesNotExist()
        assertTrue(haptic.buzzes.isEmpty())
        assertFalse(intake.uiState.value.hasCustomerData)
    }

    private fun saveCopyBeforePickerRefresh() {
        showIntake(active = broken, delayPicker = true)
        button(R.string.action_share).performClick()
        openFix(R.string.error_template_cannot_send)
        val newer = broken.copy(content = "Newer, {{ customer_name }}. Use {{ ssid }}.")
        storeCall { container.settingsStore.saveTemplate(newer) }
        saveRepair()
        waitForText(context.getString(R.string.action_save_template_copy))
        text(R.string.action_save_template_copy).performClick()
        waitForText(context.getString(R.string.label_template))
        assertFormAndNoDraft()
        text(R.string.action_use_now).assertDoesNotExist()
        assertEquals(newer, storeCall { container.settingsStore.getActiveTemplate() })
        assertEquals(2, pickerSnapshot.value?.templatesCount)
        composeRule.runOnIdle { haptic.buzzes.clear() }
    }

    private fun refreshPicker(): String {
        val latest = storeCall { context.protoDataStore.data.first() }
        assertEquals("Repair visit (2)", latest.templatesList.last().name)
        composeRule.runOnIdle { pickerSnapshot.value = latest }
        composeRule.waitForIdle()
        return latest.templatesList.last().id
    }

    /** Hold back only observation. The editor and the form read and write the real test store. */
    private fun delayedPicker(): SettingsStore {
        val source = context.protoDataStore
        pickerSnapshot.value = storeCall { source.data.first() }
        val held =
            object : DataStore<UserPreferences> by source {
                override val data = pickerSnapshot.map { it ?: throw IOException("Picker unavailable") }

                // A choice made in the picker itself publishes the whole updated library.
                override suspend fun updateData(
                    transform: suspend (UserPreferences) -> UserPreferences,
                ): UserPreferences = source.updateData(transform).also { pickerSnapshot.value = it }
            }
        return SettingsStore(context, held)
    }

    private fun showIntake(
        active: Template = working,
        delayPicker: Boolean = false,
    ) {
        // A restored backup can have a damaged template in use.
        storeCall {
            context.protoDataStore.updateData {
                it
                    .toBuilder()
                    .clearTemplates()
                    .addTemplates(working.toProto())
                    .addTemplates(broken.toProto())
                    .setActiveTemplateId(active.id)
                    .build()
            }
        }
        val store = container.settingsStore
        val resources = container.resourceProvider
        intake =
            CustomerIntakeViewModel(
                SavedStateHandle(),
                store,
                resources,
                clock,
                enableForegroundInactivityTimer = false,
            )
        intake.onCustomerNameChanged("Jordan Example")
        intake.onCustomerPhoneChanged("5025550123")
        intake.onSsidChanged("Example-Home-5G")
        val picker = if (delayPicker) delayedPicker() else store
        composeRule.setContent {
            val selection = viewModel { TemplateSelectionViewModel(picker, resources) }
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides intake,
                    LocalTemplateSelectionViewModel provides selection,
                    LocalNavigator provides navigator,
                    LocalHapticFeedback provides haptic,
                ) {
                    AppNavGraph(rememberNavController(), container)
                }
            }
        }
        waitForText(active.name)
    }

    private fun choose(template: Template) {
        text(R.string.label_template).performClick()
        composeRule.onNode(hasText(template.name) and hasAnyAncestor(isPopup())).performClick()
    }

    private fun openFix(
        @StringRes reason: Int = R.string.error_template_cannot_use,
    ) {
        waitForText(context.getString(R.string.action_fix))
        val networkName = context.getString(R.string.label_placeholder_ssid)
        val missing = context.getString(R.string.error_template_missing_placeholders, networkName)
        composeRule.onNodeWithText(context.getString(reason, broken.name, missing)).assertIsDisplayed()
        text(R.string.action_fix).performClick()
        waitForText(context.getString(R.string.title_edit_template))
        composeRule.onNodeWithText(broken.name).assertIsDisplayed()
        button(R.string.action_save).assertIsNotEnabled()
    }

    private fun saveRepair() {
        text(R.string.action_edit_message).performClick()
        composeRule
            .onNodeWithTag(TEMPLATE_CONTENT_FIELD_TEST_TAG)
            .performTextReplacement("Ready, {{ customer_name }}. Use {{ ssid }}.")
        text(R.string.action_done).performClick()
        button(R.string.action_save).performClick()
    }

    private fun expireForm() {
        clock.advanceBy(10 * 60 * 1_000L)
        composeRule.runOnIdle { intake.checkInactivityTimeout() }
    }

    private fun assertFormAndNoDraft() {
        composeRule.onNodeWithText("Jordan Example").assertIsDisplayed()
        assertEquals("5025550123", intake.uiState.value.customerPhone)
        assertEquals("Example-Home-5G", intake.uiState.value.ssid)
        assertTrue(navigator.shareCalls.isEmpty())
        assertTrue(navigator.smsCalls.isEmpty())
    }

    // A stalled DataStore operation must fail this test instead of blocking the entire screen suite.
    private fun <T> storeCall(block: suspend () -> T): T =
        runBlocking(Dispatchers.IO) { withTimeout(TIMEOUT) { block() } }

    private fun activeId() = storeCall { container.settingsStore.getActiveTemplateId() }

    private fun waitForRejection() {
        composeRule.waitUntil(TIMEOUT) { composeRule.runOnIdle { haptic.buzzes.isNotEmpty() } }
        composeRule.runOnIdle { assertEquals(listOf(HapticFeedbackType.Reject), haptic.buzzes) }
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(TIMEOUT) { composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText(value).assertIsDisplayed()
    }

    private fun text(
        @StringRes id: Int,
    ) = composeRule.onNodeWithText(context.getString(id))

    private fun button(
        @StringRes id: Int,
    ) = composeRule.onNodeWithContentDescription(context.getString(id))

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
