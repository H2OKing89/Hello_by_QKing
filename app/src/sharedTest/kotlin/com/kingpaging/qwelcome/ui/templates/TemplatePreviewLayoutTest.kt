package com.kingpaging.qwelcome.ui.templates

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.MAX_SHARED_CONTENT_LENGTH
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import com.kingpaging.qwelcome.viewmodel.templates.TemplateEditorUiState
import com.kingpaging.qwelcome.viewmodel.templates.TemplateListUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TemplatePreviewLayoutTest {
    @get:Rule
    val ui = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val theme = mutableStateOf(HelloTheme.INDIGO)
    private val typefaces =
        listOf(HelloTheme.LAVENDER, HelloTheme.MATRIX, HelloTheme.TOKYO_NIGHT, HelloTheme.TEAL, HelloTheme.INDIGO)

    @Test
    fun doubleTextSize_keepsCreateAndEditHeadingsWholeBesideTheirActions() {
        val creating = mutableStateOf(true)
        showAtDoubleSize {
            TemplateEditorTopBar(creating.value, canSave = true, onBack = {}, onSave = {})
        }
        for (look in typefaces) {
            theme.value = look
            creating.value = true
            assertHeadingFits(R.string.title_create_template, R.string.action_create)
            creating.value = false
            assertHeadingFits(R.string.title_edit_template, R.string.action_save)
        }
    }

    @Test
    fun doubleTextSize_keepsTheLibraryTitleOnOneLineBesideAdd() {
        showAtDoubleSize {
            TemplateListScreen(
                uiState = TemplateListUiState(isLoading = false),
                snackbarHostState = remember { SnackbarHostState() },
                onBack = {},
                onOpenEditor = {},
                onAddTemplates = {},
                onDeleteTemplate = {},
                onDismissDeleteConfirmation = {},
                onUpdateSearchQuery = {},
                onSetActiveTemplate = {},
                onDuplicateTemplate = {},
                onShareAsText = {},
                onShareAsFile = {},
                onShowDeleteConfirmation = {},
            )
        }
        for (look in typefaces) {
            theme.value = look
            assertHeadingFits(R.string.title_templates, R.string.content_desc_add_template, maxLines = 1)
        }
        ui.onNodeWithContentDescription(context.getString(R.string.content_desc_add_template)).performClick()
        ui.onNodeWithText(context.getString(R.string.action_write_template)).assertIsDisplayed()
    }

    private fun assertHeadingFits(
        title: Int,
        action: Int,
        maxLines: Int = 2,
    ) {
        val heading = ui.onNodeWithText(context.getString(title)).assertIsDisplayed()
        val button = ui.onNodeWithContentDescription(context.getString(action)).assertIsDisplayed()
        button.assertHeightIsAtLeast(48.dp)
        val layouts = mutableListOf<TextLayoutResult>()
        heading.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val text = layouts.single()
        assertTrue(text.lineCount <= maxLines && !text.hasVisualOverflow && !text.isLineEllipsized(text.lineCount - 1))
        assertTrue(heading.getUnclippedBoundsInRoot().right <= button.getUnclippedBoundsInRoot().left)
    }

    @Test
    fun bothErrorsStayReachable_andALongProblemLeavesRoomToEdit() {
        val content = "Hi {{ custmer }}, visit https://example.invalid/{{ password }} or {{ adress }}."
        val problem = TemplateProblems.of(content).describe(AndroidResourceProvider(context))
        showPreview(content, nameError = R.string.error_name_required, contentError = problem)

        ui.onNodeWithContentDescription(context.getString(R.string.action_save)).assertIsNotEnabled()
        ui.onNodeWithText(context.getString(R.string.error_name_required)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(problem, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_edit_message)).performScrollTo().performClick()
        val field = ui.onNodeWithTag(TEMPLATE_CONTENT_FIELD_TEST_TAG)
        field.assertIsDisplayed().assertHeightIsAtLeast(96.dp).assertTextContains(content)
        field.assertContentDescriptionEquals(context.getString(R.string.label_message))
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, problem))
        field.performClick().performTextInput("!")
        field.assertIsFocused().assertTextContains("!", substring = true).assertHeightIsAtLeast(96.dp)
        val details = ui.onNode(hasText(problem) and hasAnyAncestor(isDialog()), useUnmergedTree = true)
        details.performScrollTo().assertIsDisplayed()
        assertTrue(details.getBoundsInRoot().bottom <= field.getBoundsInRoot().top)
        ui.onNodeWithText(context.getString(R.string.action_done)).performClick()
        // The name may be off screen and absent from the lazy list until we scroll back to it.
        val nameRequired = context.getString(R.string.error_name_required)
        ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performScrollToNode(hasText(nameRequired))
        ui.onNodeWithText(nameRequired).assertIsDisplayed()
        ui.onNodeWithText(problem, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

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
        val preview = scrollToEnd()
        val before = preview.getUnclippedBoundsInRoot().bottom
        preview.performTouchInput { click() }
        ui.onNodeWithTag(TEMPLATE_CONTENT_FIELD_TEST_TAG).assertIsDisplayed().assertTextContains(message)
        ui.onNodeWithText(context.getString(R.string.action_done)).performClick()
        preview.assertIsDisplayed()
        assertTrue(kotlin.math.abs((before - preview.getUnclippedBoundsInRoot().bottom).value) <= 1f)
    }

    private fun scrollToEnd(): SemanticsNodeInteraction {
        val preview = ui.onNodeWithText("Network: Network name", substring = true, useUnmergedTree = true)
        val page = ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
        page.performSemanticsAction(SemanticsActions.ScrollBy) { assertTrue(it(0f, 4_000_000f)) }

        preview.assertIsDisplayed()
        assertTrue(preview.getUnclippedBoundsInRoot().bottom <= preview.getBoundsInRoot().bottom + 1.dp)
        return preview
    }

    private fun showPreview(
        message: String,
        nameError: Int? = null,
        contentError: String? = null,
    ) {
        val template = Template(name = "Welcome visit", content = message)
        showAtDoubleSize {
            TemplateEditorScreen(
                editorUiState =
                    TemplateEditorUiState(
                        template = template,
                        isLoading = false,
                        name = if (nameError == null) template.name else "",
                        contentText = template.content,
                        nameError = nameError,
                        contentError = contentError,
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

    private fun showAtDoubleSize(content: @Composable () -> Unit) {
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CyberpunkTheme(theme = theme.value, darkTheme = true) {
                    Box(Modifier.requiredSize(320.dp, 560.dp)) { content() }
                }
            }
        }
    }
}
