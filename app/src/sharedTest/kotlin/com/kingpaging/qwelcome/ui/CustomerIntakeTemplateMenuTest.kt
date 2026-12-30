package com.kingpaging.qwelcome.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.templates.TemplateSelectionUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerIntakeTemplateMenuTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val templates =
        List(30) { index ->
            Template(id = "visit-$index", name = "Visit ${index + 1}", content = "Hi {{ customer_name }}, use {{ ssid }}.")
        }
    private val active = templates.last()
    private var openedLibrary = false
    private var pasteRequested = false
    private var selectedId: String? = null

    @Test
    fun longMenu_showsActionsThenTheActiveTemplateAndKeepsTheOtherTemplatesInOrder() {
        setUpMenu()
        openMenu()

        val paste = menuItem(context.getString(R.string.action_paste_template)).assertIsDisplayed()
        val manage = menuItem(context.getString(R.string.action_manage_templates)).assertIsDisplayed()
        val current = menuItem(active.name).assertIsDisplayed().assertIsSelected()
        val first = menuItem(templates.first().name)
        val second = menuItem(templates[1].name)

        val tops = listOf(paste, manage, current, first, second).map { it.getUnclippedBoundsInRoot().top }
        assertTrue(tops.zipWithNext().all { (before, after) -> before < after })
        composeRule.onAllNodes(hasText(active.name) and hasAnyAncestor(isPopup())).assertCountEquals(1)

        manage.performClick()
        composeRule.runOnIdle { assertTrue(openedLibrary) }
        openMenu()
        menuItem(context.getString(R.string.action_paste_template)).performClick()
        composeRule.runOnIdle { assertTrue(pasteRequested) }
    }

    @Test
    fun reopeningAfterScrolling_startsAtTheActionsAgain() {
        setUpMenu()
        openMenu()
        val nearEnd = templates[templates.lastIndex - 1]
        menuItem(nearEnd.name).performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(nearEnd.id, selectedId) }

        openMenu()
        menuItem(context.getString(R.string.action_manage_templates)).assertIsDisplayed()
    }

    private fun setUpMenu() {
        composeRule.setContent {
            CyberpunkTheme {
                var expanded by remember { mutableStateOf(false) }
                CustomerIntakeTemplateSelector(
                    templateUiState = TemplateSelectionUiState(templates, active.id, isLoading = false),
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    onPasteTemplate = {
                        pasteRequested = true
                        expanded = false
                    },
                    onTemplateSelected = {
                        selectedId = it
                        expanded = false
                    },
                    onManageTemplates = {
                        openedLibrary = true
                        expanded = false
                    },
                    onReloadTemplates = {},
                )
            }
        }
    }

    private fun openMenu() {
        composeRule.onNodeWithText(context.getString(R.string.label_template)).performClick()
    }

    private fun menuItem(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isPopup()))
}
