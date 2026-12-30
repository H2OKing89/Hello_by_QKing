package com.kingpaging.qwelcome.ui.export

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.export.ExportUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExportScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val state = mutableStateOf(ExportUiState.IDLE)
    private val tapped = mutableListOf<String>()
    private val actions =
        ExportActions(
            onBack = { tapped += "back" },
            onSaveToFileRequested = { tapped += "save" },
            onShareRequested = { tapped += "share" },
        )

    @Test
    fun describesTheBackupAndHowToShareTemplatesWithoutAProfile() {
        composeRule.setContent { CyberpunkTheme { ExportScreen(state.value, actions) } }

        composeRule.onNodeWithText("Export backup").assertIsDisplayed()
        listOf(
            "In this backup",
            "Your custom templates, your saved profile and which template is in use.",
            "Stays on this phone",
            "Your privacy and appearance settings.",
            "To share templates without your profile",
        ).forEach { composeRule.onNodeWithText(it, substring = true).performScrollTo().assertIsDisplayed() }
        assertEquals(emptyList<String>(), tapped)
    }

    @Test
    fun saveAndShareAreAvailableImmediatelyWithoutATypePicker() {
        composeRule.setContent { CyberpunkTheme { ExportScreen(state.value, actions) } }

        composeRule.onNodeWithText("Full backup").assertDoesNotExist()
        composeRule.onNodeWithText("Backup saved to file").assertDoesNotExist()
        composeRule.onNodeWithText("Save backup to file").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Share backup").assertIsEnabled().performClick()
        assertEquals(listOf("save", "share"), tapped)
    }

    @Test
    fun eitherOperationDisablesBothActionsUntilItFinishes() {
        composeRule.setContent { CyberpunkTheme { ExportScreen(state.value, actions) } }

        for (busy in listOf(ExportUiState.SAVING, ExportUiState.SHARING)) {
            composeRule.runOnIdle { state.value = busy }
            composeRule.onNodeWithText("Save backup to file").assertIsNotEnabled()
            composeRule.onNodeWithText("Share backup").assertIsNotEnabled()
        }
        composeRule.runOnIdle { state.value = ExportUiState.IDLE }
        composeRule.onNodeWithText("Save backup to file").assertIsEnabled()
        composeRule.onNodeWithText("Share backup").assertIsEnabled()
    }

    @Test
    fun bothActionsRemainReachableAtDoubleTextSizeInAShortWindow() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CyberpunkTheme {
                    Box(Modifier.width(320.dp).height(360.dp)) {
                        ExportScreen(state.value, actions)
                    }
                }
            }
        }

        listOf("Save backup to file", "Share backup").forEach {
            composeRule
                .onNodeWithText(it)
                .performScrollTo()
                .assertIsDisplayed()
                .assertHasClickAction()
                .assertHeightIsAtLeast(48.dp)
                .performClick()
        }
        assertEquals(listOf("save", "share"), tapped)
    }
}
