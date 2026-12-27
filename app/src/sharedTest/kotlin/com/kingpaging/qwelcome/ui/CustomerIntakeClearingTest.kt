package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.di.LocalCustomerIntakeViewModel
import com.kingpaging.qwelcome.di.LocalNavigator
import com.kingpaging.qwelcome.di.LocalTemplateSelectionViewModel
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** While the labels glide back into the fields, the form is already the one of the next customer. */
@RunWith(AndroidJUnit4::class)
class CustomerIntakeClearingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val appContext: Context = ApplicationProvider.getApplicationContext()
    private lateinit var viewModel: CustomerIntakeViewModel

    @Before
    fun setUp() {
        val settingsStore = SettingsStore(appContext)
        val resourceProvider = AndroidResourceProvider(appContext)
        viewModel =
            CustomerIntakeViewModel(
                SavedStateHandle(),
                settingsStore,
                resourceProvider,
                FakeTimeProvider(),
                enableForegroundInactivityTimer = false,
            )
        val templateViewModel = TemplateSelectionViewModel(settingsStore, resourceProvider)
        composeRule.setContent {
            CyberpunkTheme {
                CompositionLocalProvider(
                    LocalCustomerIntakeViewModel provides viewModel,
                    LocalTemplateSelectionViewModel provides templateViewModel,
                    LocalNavigator provides FakeNavigator(),
                ) {
                    CustomerIntakeRoute(onOpenSettings = {})
                }
            }
        }
        field(R.string.label_customer_name).performTextInput("Jordan Example")
        field(R.string.label_customer_phone).performTextInput("5025550123")
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun oldDetails_areGoneBeforeTheLabelsMove() {
        startNextCustomer()

        composeRule.onAllNodesWithText("Jordan Example", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("555", substring = true).assertCountEquals(0)
    }

    @Test
    fun nextCustomer_canBeTypedWhileTheLabelsMove() {
        startNextCustomer()

        field(R.string.label_customer_name).performTextInput("Casey Example")

        composeRule.mainClock.autoAdvance = true
        composeRule.runOnIdle {
            assertEquals("Casey Example", viewModel.uiState.value.customerName)
            assertEquals("", viewModel.uiState.value.customerPhone)
        }
    }

    private fun startNextCustomer() {
        composeRule
            .onNodeWithContentDescription(appContext.getString(R.string.content_desc_new_customer))
            .performClick()
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
    }

    private fun field(
        @StringRes label: Int,
    ) = composeRule.onNode(hasSetTextAction() and hasText(appContext.getString(label), substring = true))
}
