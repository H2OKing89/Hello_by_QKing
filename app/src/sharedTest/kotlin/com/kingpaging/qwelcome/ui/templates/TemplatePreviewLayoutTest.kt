package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.MAX_SHARED_CONTENT_LENGTH
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TemplatePreviewLayoutTest {
    @get:Rule
    val ui = createComposeRule()

    @Test
    fun aSharedTemplateWithThousandsOfLineBreaks_canRenderToTheEnd() {
        val first = "Hi {{ customer_name }}"
        val last = "Network: {{ ssid }}"
        val breaks = MAX_SHARED_CONTENT_LENGTH - first.length - last.length
        showPreview(first + "\n".repeat(breaks) + last)

        val preview = scrollToEnd()
        val layouts = mutableListOf<TextLayoutResult>()
        preview.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertTrue(layout.lineCount > breaks)
        assertTrue(!layout.hasVisualOverflow)
    }

    @Test
    fun largeText_scrollToTheLastLine_thenTapThePreviewToEditTheOriginal() {
        val message = "Hi {{ customer_name }}\n\n" + "Line\n".repeat(40) + "Network: {{ ssid }}"
        showPreview(message)
        scrollToEnd().performTouchInput { click() }
        ui.onNodeWithTag(TEMPLATE_CONTENT_FIELD_TEST_TAG).assertIsDisplayed().assertTextContains(message)
    }

    private fun scrollToEnd(): SemanticsNodeInteraction {
        val preview = ui.onNodeWithText("Network: Network name", substring = true, useUnmergedTree = true)
        val page = ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
        page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 4_000_000f) }

        preview.assertIsDisplayed()
        assertTrue(preview.getUnclippedBoundsInRoot().bottom <= preview.getBoundsInRoot().bottom + 1.dp)
        return preview
    }

    private fun showPreview(message: String) {
        val template = Template(name = "Welcome visit", content = message)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CyberpunkTheme(theme = HelloTheme.INDIGO, darkTheme = true) {
                    Box(Modifier.requiredSize(320.dp, 560.dp)) {
                        TemplateEditorScreen(
                            editorUiState =
                                TemplateEditorUiState(
                                    template = template,
                                    isLoading = false,
                                    name = template.name,
                                    contentText = template.content,
                                ),
                            onCreate = { _, _ -> },
                            onUpdate = { _, _ -> },
                            onCancelEditing = {},
                            onNameChange = {},
                            onContentChange = {},
                            onNameErrorChange = {},
                            onToggleDiscardDialog = {},
                            onSaveCopy = {},
                            onReload = {},
                            onKeepEditing = {},
                        )
                    }
                }
            }
        }
    }
}
