package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val LONGEST_LABEL = "Network name (SSID) *"

@RunWith(AndroidJUnit4::class)
class NeonFieldLabelTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun longLabel_staysOnOneLineInEveryTheme() {
        onlyOnAPhone("measures text")
        val theme = mutableStateOf(HelloTheme.LAVENDER)
        val label = mutableStateOf("")
        val value = mutableStateOf("")
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CyberpunkTheme(theme = theme.value) {
                    Box(Modifier.requiredWidth(264.dp)) {
                        NeonOutlinedField(
                            value = value.value,
                            onValueChange = {},
                            label = { Text(label.value) },
                            modifier = Modifier.testTag("field"),
                        )
                    }
                }
            }
        }

        HelloTheme.entries.forEach {
            theme.value = it
            listOf("", "Example-Home-5G").forEach { text ->
                value.value = text
                val heights =
                    listOf("Name", LONGEST_LABEL).map { words ->
                        label.value = words
                        composeRule.waitForIdle()
                        composeRule.onNodeWithTag("field").getUnclippedBoundsInRoot().height.value
                    }
                assertEquals("$it with \"$text\"", heights[0], heights[1], 0.5f)
            }
        }
    }
}
