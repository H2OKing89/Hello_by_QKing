package com.kingpaging.qwelcome.ui.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.ui.components.CenteredFormColumn
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsAppearanceSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var saved = Appearance()
    private var pageColor = Color.Unspecified

    @Test
    fun aTap_changesThemeAndMode_atOnce() {
        setContent()
        text(R.string.theme_lavender).assertIsSelected()
        text(R.string.appearance_system).assertIsSelected()

        text(R.string.appearance_dark).performClick()
        text(R.string.theme_tokyo_night).performScrollTo().performClick()

        text(R.string.theme_tokyo_night).assertIsSelected()
        text(R.string.theme_lavender).assertIsNotSelected()
        composeRule.runOnIdle {
            assertEquals(Appearance(HelloTheme.TOKYO_NIGHT.id, AppearanceMode.DARK), saved)
            assertEquals(HelloTheme.TOKYO_NIGHT.look.dark.scheme.background, pageColor)
        }
    }

    @Test
    fun aThemeOfANewerVersion_countsAsTheFirstOne() {
        saved = Appearance(themeId = "from-the-future")
        setContent()

        text(R.string.theme_lavender).assertIsSelected()
    }

    @Test
    fun extraThemes_stayOffTheGrid_untilOneIsChosen_andKeepTheMode() {
        saved = Appearance(mode = AppearanceMode.DARK)
        setContent()
        HelloTheme.featured.forEach { text(it.nameResource).assertExists() }
        HelloTheme.more.forEach { text(it.nameResource).assertDoesNotExist() }
        text(R.string.appearance_more_themes).performScrollTo().assertIsNotSelected().performClick()
        composeRule.onNodeWithText("45 themes").assertIsDisplayed()
        composeRule.onAllNodes(hasAnyAncestor(isPopup()) and hasClickAction()).assertCountEquals(HelloTheme.more.size)
        option(HelloTheme.WHITE).performScrollTo().performClick()

        composeRule.onAllNodes(isPopup()).assertCountEquals(0)
        text(R.string.appearance_more_themes).assertIsSelected()
        text(R.string.theme_white).assertIsDisplayed()
        text(R.string.theme_lavender).assertIsNotSelected()
        text(R.string.theme_indigo).assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(Appearance(HelloTheme.WHITE.id, AppearanceMode.DARK), saved)
            assertEquals(HelloTheme.WHITE.look.dark.scheme.background, pageColor)
        }
    }

    @Test
    fun savedExtraTheme_showsOnTheTileAndInTheMenu_untilAFeaturedThemeIsPicked() {
        saved = Appearance(themeId = HelloTheme.SPREADSHEET_CLASSIC.id)
        setContent(fontScale = 2f)
        text(R.string.theme_spreadsheet_classic).performScrollTo().assertIsSelected().performClick()
        option(HelloTheme.SPREADSHEET_CLASSIC).assertIsDisplayed().assertIsSelected()
        option(HelloTheme.INDIGO).performScrollTo().assertIsNotSelected().performClick()
        text(R.string.theme_indigo).assertIsSelected()
        text(R.string.theme_tokyo_night).performScrollTo().performClick()
        text(R.string.theme_tokyo_night).assertIsSelected()
        text(R.string.appearance_more_themes).assertIsNotSelected()
        text(R.string.theme_indigo).assertDoesNotExist()
    }

    @Test
    fun choosingALongName_keepsTheLastTileFullyVisible() {
        setContent()
        text(R.string.appearance_more_themes).performScrollTo().performClick()
        option(HelloTheme.SPREADSHEET_CLASSIC).performScrollTo().performClick()
        val tile = text(R.string.theme_spreadsheet_classic).assertIsSelected()
        assertTrue(tile.getUnclippedBoundsInRoot().bottom <= tile.getBoundsInRoot().bottom + 1.dp)
    }

    @Test
    fun everyTheme_canBeReachedWithLargeText() {
        setContent(fontScale = 2f)

        HelloTheme.featured.forEach {
            text(it.nameResource).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        text(R.string.appearance_more_themes).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        val labels = mutableListOf<TextLayoutResult>()
        composeRule
            .onNodeWithText(context.getString(R.string.theme_autobrr), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(labels)) }
        assertEquals(2f, labels.single().layoutInput.density.fontScale)
        HelloTheme.more.forEach {
            option(it).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

    private fun option(theme: HelloTheme) =
        composeRule.onNode(hasText(context.getString(theme.nameResource)) and hasAnyAncestor(isPopup()))

    private fun text(
        @StringRes id: Int,
    ) = composeRule.onNodeWithText(context.getString(id))

    private fun setContent(fontScale: Float = 1f) {
        composeRule.setContent {
            var appearance by remember { mutableStateOf(saved) }
            saved = appearance
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                CyberpunkTheme(
                    theme = HelloTheme.byId(appearance.themeId),
                    darkTheme = appearance.mode == AppearanceMode.DARK,
                ) {
                    pageColor = MaterialTheme.colorScheme.background
                    Box(Modifier.size(320.dp, 560.dp)) {
                        CenteredFormColumn(padding = PaddingValues()) {
                            SettingsAppearanceSection(
                                appearance = appearance,
                                onSetMode = { appearance = appearance.copy(mode = it) },
                                onSetTheme = { appearance = appearance.copy(themeId = it.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
