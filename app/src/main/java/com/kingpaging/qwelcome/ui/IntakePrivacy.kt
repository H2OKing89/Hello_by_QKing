package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.HelloBackdrop

internal val LocalScreenCaptureProtection = staticCompositionLocalOf { true }

private val LocalIntakeWindows = staticCompositionLocalOf<SnapshotStateList<WindowInfo>?> { null }

/** A live Recents card can keep the activity resumed. A menu or the QR sheet also takes window
 * focus, but it belongs to this form. Count only the windows currently attached to this intake. */
@Composable
internal fun IntakeBackdrop(
    hasDetails: Boolean,
    showingQr: Boolean,
    content: @Composable () -> Unit,
) {
    val windows = remember { mutableStateListOf<WindowInfo>() }
    val focused = LocalWindowInfo.current.isWindowFocused || windows.any { it.isWindowFocused }
    CompositionLocalProvider(LocalIntakeWindows provides windows) {
        HelloBackdrop(screenTitle = stringResource(R.string.app_name)) {
            PrivateVisitContent(
                hidden = (hasDetails || windows.isNotEmpty()) && !focused,
                showNotice = !showingQr && windows.isEmpty(),
            ) { content() }
        }
    }
}

/** A popup draws in a separate window above the form's cover. Depending on the input method,
 * either the anchor or the menu can own focus while the user chooses an item. */
@Composable
internal fun IntakeMenuWindow(
    host: WindowInfo,
    content: @Composable ColumnScope.() -> Unit,
) {
    ObserveIntakeWindow()
    val focused = LocalWindowInfo.current.isWindowFocused || host.isWindowFocused
    PrivateVisitContent(hidden = !focused) { Column(content = content) }
}

@Composable
internal fun ObserveIntakeWindow() {
    val windows = LocalIntakeWindows.current ?: return
    val window = LocalWindowInfo.current
    DisposableEffect(windows, window) {
        windows.add(window)
        onDispose { windows.remove(window) }
    }
}

/** Keep the original composition, scroll and input state. Hide both drawing and accessibility
 * content, and keep a tap returning to the pane from activating a button beneath the cover. */
@Composable
internal fun PrivateVisitContent(
    hidden: Boolean,
    showNotice: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val covered = hidden && LocalScreenCaptureProtection.current
    Box {
        val privacy = if (covered) Modifier.clearAndSetSemantics { } else Modifier
        Box(privacy.drawWithContent { if (!covered) drawContent() }, content = content)
        if (covered) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }.padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (showNotice) {
                    Text(
                        text = stringResource(R.string.intake_details_hidden),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
