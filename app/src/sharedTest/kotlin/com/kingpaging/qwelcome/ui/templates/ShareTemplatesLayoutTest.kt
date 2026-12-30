package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShareTemplatesLayoutTest {
    @get:Rule
    val ui = createComposeRule()

    private val templates =
        List(40) { index ->
            Template(id = "visit-$index", name = "Visit $index", content = "Hello {{ customer_name }}, {{ ssid }}")
        }
    private val list get() = ui.onNodeWithTag(SHARE_LIST_TAG)
    private var availableHeight by mutableStateOf(660.dp)
    private val files = mutableListOf<List<String>>()

    @Test
    fun theLastRowIsReachableAboveTheCountAndBothActionsStayPut() {
        show()
        val action = ui.onNodeWithText("Share as text")
        val before = action.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        list.performScrollToNode(hasText(templates.last().name))
        val last = ui.onNodeWithText(templates.last().name).assertIsDisplayed()
        val count = ui.onNodeWithText("1 selected").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(last.fetchSemanticsNode().boundsInRoot.bottom <= count.boundsInRoot.top)
        assertEquals(before, action.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
        ui.onNodeWithContentDescription("Search templates", useUnmergedTree = true).assertIsDisplayed()
        last.performClick()
        last.assertIsOn()
        ui.onNodeWithText("Share 2 as a file").assertIsDisplayed().performClick()
        assertEquals(listOf(listOf(templates.first().id, templates.last().id)), files)
    }

    @Test
    fun theOpeningTemplateStartsInViewEvenAtTheEndOfALongLibrary() {
        show(openedFor = templates.last())
        ui.onNodeWithText(templates.last().name).assertIsDisplayed().assertIsOn()
        ui.onNodeWithText("1 selected").assertIsDisplayed()
    }

    @Test
    fun atDoubleTextSizeTheHeadingScrollsAwayAndBothActionsAreReachable() {
        availableHeight = 460.dp
        show(scale = 2f)
        ui.onNodeWithText("Share templates").assertIsDisplayed()
        list.performScrollToNode(hasText(templates.last().name))
        ui.onNodeWithText(templates.last().name).assertIsDisplayed().performClick()
        list.performScrollToNode(hasText("Share as text"))
        ui.onNodeWithText("Share templates").assertDoesNotExist()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.onNodeWithText("Share as text").assertIsDisplayed()
        ui.onNodeWithText("Share 2 as a file").assertIsDisplayed()
        list.performScrollToIndex(0)
        ui.onNodeWithText("Share templates").assertIsDisplayed()
        ui.onNodeWithText(templates.first().name).assertIsOn()
    }

    @Test
    fun losingHeightWhileTypingKeepsSearchFocusedAndChoicesIntact() {
        show()
        val field = ui.onNodeWithContentDescription("Search templates", useUnmergedTree = true)
        field.performClick().performTextInput("Visit ")
        ui.runOnIdle { availableHeight = 310.dp }
        field.assertIsFocused().performTextInput("39")
        val last = ui.onNode(hasText(templates.last().name) and isToggleable())
        last.assertIsDisplayed().performClick()
        ui.runOnIdle { availableHeight = 660.dp }
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.onNodeWithText("1 hidden by search").assertIsDisplayed()
        last.assertIsOn()
    }

    private fun show(
        scale: Float = 1f,
        openedFor: Template = templates.first(),
    ) {
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = scale)) {
                CyberpunkTheme {
                    Box(Modifier.width(320.dp).height(availableHeight)) {
                        ShareTemplatesContent(
                            templates,
                            openedFor.id,
                            onShareAsFile = { files += it },
                            onShareAsText = {},
                            onDismiss = {},
                        )
                    }
                }
            }
        }
    }
}
