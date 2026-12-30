package com.kingpaging.qwelcome.ui.templates

import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShareTemplatesSheetTest {
    @get:Rule
    val ui = createComposeRule()

    private val first = Template(id = "visit", name = "Visit", content = "Hi {{ customer_name }}, use {{ ssid }}.")
    private val guest = first.copy(id = "guest", name = "Guest network", content = first.content + " {{ password }}")
    private val broken = first.copy(id = "broken", name = "Repair", content = "Hello {{ customer_name }}")
    private val library = listOf(first, guest, broken) + (4..12).map { first.copy(id = "t$it", name = "Visit $it") }
    private var templates by mutableStateOf(library)
    private val files = mutableListOf<List<String>>()
    private val texts = mutableListOf<String>()
    private var dismissed = false

    @Test
    fun smallLibraryOpensReadyToShareOneAndExplainsDisabledChoices() {
        templates = library.take(5)
        show()
        ui.onNodeWithText("Everything you typed into a template goes with it.").assertIsDisplayed()
        search().assertDoesNotExist()
        row(first).assertIsOn()
        row(broken).assertIsOff().assertIsNotEnabled()
        ui.onNodeWithText("Needs fixing before you can share it").assertExists()
        ui.onNodeWithText("1 selected").assertIsDisplayed()
        ui.onNodeWithText("Share as text").assertIsEnabled().performClick()
        assertEquals(listOf(first.id), texts)
        row(first).performClick()
        ui.onNodeWithText("0 selected").assertIsDisplayed()
        ui.onNodeWithText("Share as a file").assertIsNotEnabled()
        ui.onNodeWithText("Share as text").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Close").performClick()
        assertTrue(dismissed)
        assertTrue(files.isEmpty())
    }

    @Test
    fun filteredSelectionSurvivesRecreationAndSharesAllChecksInLibraryOrder() {
        val restoration = show(openedFor = guest)
        row(first).performClick()
        search().performTextReplacement("guest")
        row(first).assertDoesNotExist()
        row(guest).assertIsOn()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        row(first).assertDoesNotExist()
        row(guest).assertIsOn()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.onNodeWithText("1 hidden by search").assertIsDisplayed()
        ui.onNodeWithText("Share as text").assertIsNotEnabled()
        ui.onNodeWithText("Share 2 as a file").assertIsEnabled().performClick()
        assertEquals(listOf(listOf(first.id, guest.id)), files)
        assertTrue(texts.isEmpty())
    }

    @Test
    fun sharingUsesTheLibraryMatcherAndClearingAnEmptySearchKeepsAllChecks() {
        templates = library.take(6)
        show()
        for (query in listOf("Password", "{{pass", "{{password}}")) {
            search().performTextReplacement(query)
            row(guest).assertIsOff()
            row(first).assertDoesNotExist()
        }
        row(guest).performClick()
        search().performTextReplacement("no such template")
        ui.onNodeWithText("No matches. Clear search to see all templates.").assertIsDisplayed()
        ui.onNodeWithText("2 hidden by search").assertIsDisplayed()
        ui.onNodeWithContentDescription("Clear search").performClick()
        ui.onNodeWithText("hidden by search", substring = true).assertDoesNotExist()
        row(guest).assertIsOn()
        row(first).assertIsOn()
    }

    @Test
    fun theRealKeyboardLeavesTheFilteredChoiceInReach() {
        onlyOnAPhone("The keyboard changes the size of the modal window.")
        show()
        val field = search()
        val window = (field.fetchSemanticsNode().root as ViewRootForTest).view

        field.performClick()
        ui.waitUntil(5_000) { keyboardVisible(window) }
        field.assertIsFocused().performTextInput("gue")
        field.assertIsFocused().performTextInput("st")
        row(guest).assertIsDisplayed().performClick()
        field.performImeAction()
        ui.waitUntil(5_000) { !keyboardVisible(window) }
        row(guest).assertIsOn()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.onNodeWithText("1 hidden by search").assertIsDisplayed()
        ui.onNodeWithText("Share 2 as a file").assertIsDisplayed()
    }

    @Test
    fun hidingTheKeyboardWithBackKeepsTheWholeSheetInReach() {
        onlyOnAPhone("This exercises Back while the on-screen keyboard owns the window.")
        show()
        val field = search()
        val window = (field.fetchSemanticsNode().root as ViewRootForTest).view
        val searchTop = field.fetchSemanticsNode().boundsInWindow.top
        val shareTop = ui.onNodeWithText("Share as a file").fetchSemanticsNode().boundsInWindow.top
        field.performClick()
        ui.waitUntil(5_000) { keyboardVisible(window) }
        "guest".forEach { letter -> field.assertIsFocused().performTextInput(letter.toString()) }
        row(guest).assertIsDisplayed().performClick()
        assertTrue(keyboardVisible(window))
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        ui.waitUntil(5_000) { !keyboardVisible(window) }

        row(guest).assertIsOn()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.onNodeWithText("1 hidden by search").assertIsDisplayed()
        val action = ui.onNodeWithText("Share 2 as a file").assertIsDisplayed().assertIsEnabled()
        assertEquals(searchTop, field.fetchSemanticsNode().boundsInWindow.top, 1f)
        assertEquals(shareTop, action.fetchSemanticsNode().boundsInWindow.top, 1f)
        action.performClick()
        assertEquals(listOf(listOf(first.id, guest.id)), files)
    }

    private fun keyboardVisible(window: View) =
        ui.runOnUiThread {
            ViewCompat.getRootWindowInsets(window)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }

    @Test
    fun previewAndRecreationKeepTheLastRowAndItsSelectionInPlace() {
        val restoration = show()
        val last = library.last()
        ui.onNodeWithTag(SHARE_LIST_TAG).performScrollToNode(hasText(last.name))
        row(last).assertIsDisplayed().performClick()
        val before = row(last).fetchSemanticsNode().boundsInRoot
        ui.onNodeWithContentDescription("Preview ${last.name}").performClick()
        ui.onNodeWithText("Hi Customer name, use Network name.").assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()
        row(last).assertIsOn()
        assertEquals(before, row(last).fetchSemanticsNode().boundsInRoot)
        restoration.emulateSavedInstanceStateRestore()
        row(last).assertIsDisplayed().assertIsOn()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        assertTrue(texts.isEmpty() && files.isEmpty() && !dismissed)
    }

    @Test
    fun aDeletedOrBrokenSelectionCannotLeaveWithTheNextShare() {
        show()
        row(guest).performClick()
        ui.runOnIdle { templates = listOf(guest, broken) }
        ui.onNodeWithText("1 selected").assertIsDisplayed()
        ui.onNodeWithText("Share as text").performClick()
        assertEquals(listOf(guest.id), texts)
        ui.runOnIdle { templates = listOf(guest.copy(content = broken.content), broken) }
        row(guest).assertIsOff().assertIsNotEnabled()
        ui.onNodeWithText("0 selected").assertIsDisplayed()
        ui.onNodeWithText("Share as a file").assertIsNotEnabled()
        ui.onNodeWithText("Share as text").assertIsNotEnabled()
    }

    private fun row(template: Template) = ui.onNode(hasText(template.name) and isToggleable())

    private fun search() = ui.onNodeWithContentDescription("Search templates", useUnmergedTree = true)

    private fun show(openedFor: Template = first): StateRestorationTester {
        val restoration = StateRestorationTester(ui)
        restoration.setContent {
            CyberpunkTheme {
                ShareTemplatesSheet(
                    templates = templates,
                    openedForId = openedFor.id,
                    onShareAsFile = { files += it },
                    onShareAsText = { texts += it },
                    onDismiss = { dismissed = true },
                )
            }
        }
        return restoration
    }
}
