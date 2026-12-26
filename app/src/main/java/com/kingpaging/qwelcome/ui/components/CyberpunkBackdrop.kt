package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics

/** False while a screen is only seen behind or in front of the current one, during Back or a change of screens. */
val LocalIsCurrentScreen = compositionLocalOf { true }

/**
 * A quiet, opaque background that keeps attention on the current task.
 *
 * @param screenTitle What TalkBack says when this screen opens. A leaving screen has none, or it would be read again.
 */
@Composable
fun CyberpunkBackdrop(
    modifier: Modifier = Modifier,
    screenTitle: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val announcedTitle = screenTitle.takeIf { LocalIsCurrentScreen.current }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .semantics { announcedTitle?.let { paneTitle = it } },
            content = content,
        )
    }
}
