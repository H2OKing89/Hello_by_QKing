package com.kingpaging.qwelcome.ui.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun everyTheme_canBeReachedWithLargeText() {
        setContent(fontScale = 2f)

        HelloTheme.entries.forEach {
            text(it.nameResource).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
    }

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
