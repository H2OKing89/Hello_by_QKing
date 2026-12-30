package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesUiState
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRecoveryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<String>()

    @Test
    fun openedFromFiles_showsTheSettingsPathAndOnlyOffersClose() {
        show(onRetry = null)

        composeRule.onNodeWithText("This backup has no custom templates").assertExists()
        composeRule
            .onNodeWithText("open Settings in Hello. Tap Backup & restore, then Import a file", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Nothing was changed.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Choose another file").assertDoesNotExist()
        composeRule.onNodeWithText("Add template").assertDoesNotExist()
        composeRule.onNodeWithText("Confirm").assertDoesNotExist()
        composeRule
            .onNodeWithText("Close")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(listOf("close"), actions)
    }

    @Test
    fun openedFromTemplates_canStillChooseAnotherFile() {
        show(onRetry = { actions += "retry" })

        composeRule
            .onNodeWithText("Choose another file")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(listOf("retry"), actions)
    }

    private fun show(onRetry: (() -> Unit)?) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CyberpunkTheme {
                    Box(Modifier.width(320.dp).height(420.dp)) {
                        AddTemplatesScreen(
                            uiState = AddTemplatesUiState.BackupWithoutTemplates,
                            isFile = true,
                            onRetry = onRetry,
                            onChooseReplace = { _, _ -> actions += "replace" },
                            onConfirm = { actions += "confirm" },
                            onClose = { actions += "close" },
                            results = emptyFlow(),
                        )
                    }
                }
            }
        }
    }
}
