package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.data.toProto
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class CustomerIntakeTemplateRecoveryTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private val navigator = FakeNavigator()
    private val template =
        Template(
            id = "repair",
            name = "Repair visit",
            content = "Ready, {{ customer_name }}. Use {{ ssid }}.",
        )

    @Test
    fun reloadButton_recoversTheSavedSelectionWithoutOpeningADraft() {
        showIntakeAfterFailedRead()

        composeRule
            .onNodeWithText(appContext.getString(R.string.action_reload_templates))
            .performSemanticsAction(SemanticsActions.OnClick)

        composeRule.onNodeWithText(template.name).assertIsDisplayed()
        assertEquals(0, navigator.shareCalls.size)
        assertEquals(0, navigator.smsCalls.size)
    }

    @Test
    fun shareAfterAReadFailure_waitsForTheTechnicianToSeeTheRecoveredTemplate() {
        showIntakeAfterFailedRead()

        composeRule.onNodeWithText(appContext.getString(R.string.action_reload_templates)).assertIsDisplayed()
        composeRule.onNodeWithText(appContext.getString(R.string.action_fix)).assertDoesNotExist()
        tapShare()

        composeRule.onNodeWithText(template.name).assertIsDisplayed()
        composeRule.onNodeWithText(appContext.getString(R.string.error_intake_template_changed)).assertIsDisplayed()
        composeRule.onNodeWithText(appContext.getString(R.string.action_fix)).assertDoesNotExist()
        assertEquals(0, navigator.shareCalls.size)

        tapShare()
        composeRule.waitUntil(5_000) { navigator.shareCalls.size == 1 }
        assertEquals("Ready, Jordan Example. Use Example-Home-5G.", navigator.shareCalls.single().message)
    }

    private fun showIntakeAfterFailedRead() {
        val preferences =
            UserPreferences
                .newBuilder()
                .addTemplates(template.toProto())
                .setActiveTemplateId(template.id)
                .build()
        val failFirstRead = AtomicBoolean(true)
        val dataStore =
            object : DataStore<UserPreferences> {
                override val data =
                    flow {
                        if (failFirstRead.getAndSet(false)) throw IOException("unavailable")
                        emit(preferences)
                    }

                override suspend fun updateData(
                    transform: suspend (UserPreferences) -> UserPreferences,
                ): UserPreferences = error("This test reads settings only")
            }
        val store = SettingsStore(appContext, dataStore = dataStore)
        val resources = AndroidResourceProvider(appContext)
        val intake =
            CustomerIntakeViewModel(SavedStateHandle(), store, resources).apply {
                onCustomerNameChanged("Jordan Example")
                onCustomerPhoneChanged("5025550123")
                onSsidChanged("Example-Home-5G")
            }
        val selection = TemplateSelectionViewModel(store, resources)
        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides intake,
                    LocalTemplateSelectionViewModel provides selection,
                    LocalNavigator provides navigator,
                ) {
                    CustomerIntakeRoute(onOpenSettings = {})
                }
            }
        }
    }

    private fun tapShare() {
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.action_share))
            .performSemanticsAction(SemanticsActions.OnClick)
    }
}
