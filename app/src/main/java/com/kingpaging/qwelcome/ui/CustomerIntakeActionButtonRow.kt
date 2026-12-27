@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.util.PhoneUtils

private const val LARGE_FONT_SCALE = 1.3f

/** As wide as any number gets. The row is laid out for it, so nothing moves when the number is complete. */
private const val WIDEST_NUMBER = "(000) 000-0000"

/**
 * Persistent actions; validation and external handoff remain owned by the route. All in one row that
 * stays as it is when the keyboard opens or closes, so nothing jumps.
 */
@Composable
internal fun CustomerIntakeActionBar(
    customerPhone: String,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
    keyboardOpen: Boolean = isKeyboardOpen(),
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Actions(
                    customerPhone,
                    keyboardOpen,
                    onSmsClick,
                    onShowQrClick,
                    onShareClick,
                    Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Not the height itself, which changes with every frame while the keyboard slides in. */
@Composable
private fun isKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime
    return remember(density, keyboard) { derivedStateOf { keyboard.getBottom(density) > 0 } }.value
}

@Composable
private fun Actions(
    customerPhone: String,
    keyboardOpen: Boolean,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val layout = rowLayout(maxWidth)
        if (layout == RowLayout.STACKED) {
            Column(verticalArrangement = Arrangement.spacedBy(ButtonGap)) {
                TextAction(customerPhone, showIcon = false, onSmsClick, Modifier.fillMaxWidth(), oneLine = true)
                // Two tall buttons and the keyboard would leave no room for the field that is typed in.
                if (!keyboardOpen) {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGap),
                    ) {
                        QrAction(showIcon = true, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
                        ShareAction(onShareClick, Modifier.fillMaxHeight())
                    }
                }
            }
        } else {
            val showIcons = layout == RowLayout.WITH_ICONS
            Row(
                // All as tall as the tallest one.
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(ButtonGap),
            ) {
                TextAction(
                    customerPhone,
                    showIcons,
                    onSmsClick,
                    oneLine = layout != RowLayout.TWO_LINES,
                    modifier = Modifier.weight(TEXT_WEIGHT).fillMaxHeight(),
                )
                QrAction(showIcons, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
                ShareAction(onShareClick, Modifier.fillMaxHeight())
            }
        }
    }
}

private enum class RowLayout { WITH_ICONS, ONE_LINE, TWO_LINES, STACKED }

/** Measured, because every theme has its own font: the number must never be cut off. */
@Composable
private fun rowLayout(rowWidth: Dp): RowLayout {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val text = stringResource(R.string.action_sms)
    val qr = stringResource(R.string.action_show_qr)
    return remember(rowWidth, density, measurer, style, text, qr) {
        fun widthOf(label: String) =
            with(density) {
                measurer
                    .measure(label, style, softWrap = false)
                    .size.width
                    .toDp()
            }
        val number = widthOf(WIDEST_NUMBER)
        val oneLine = widthOf(text) + WordGap + number + CompactSides * 2
        val shared = rowWidth - ShareWidth - ButtonGap * 2
        val forText = shared * (TEXT_WEIGHT / (TEXT_WEIGHT + 1))
        val iconsFit = oneLine + IconRoom <= forText && widthOf(qr) + CompactSides * 2 + IconRoom <= shared - forText
        when {
            density.fontScale > LARGE_FONT_SCALE || number + TightSides * 2 > forText -> RowLayout.STACKED
            iconsFit -> RowLayout.WITH_ICONS
            oneLine <= forText -> RowLayout.ONE_LINE
            else -> RowLayout.TWO_LINES
        }
    }
}

private const val TEXT_WEIGHT = 1.75f
private val ButtonGap = 8.dp
private val WordGap = 4.dp
private val ShareWidth = 48.dp
private val IconSize = 18.dp
private val IconGap = 8.dp
private val IconRoom = IconSize + IconGap
private val CompactSides = 10.dp
private val TightSides = 4.dp
private val CompactPadding = PaddingValues(horizontal = CompactSides, vertical = 8.dp)
private val TightPadding = PaddingValues(horizontal = TightSides, vertical = 8.dp)

/** Names the number, so that a wrong one is noticed before Messages opens. */
@Composable
private fun TextAction(
    customerPhone: String,
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    oneLine: Boolean,
) {
    NeonButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = if (oneLine) CompactPadding else TightPadding,
    ) {
        if (showIcon) ActionIcon(Icons.AutoMirrored.Filled.Send)
        val number = customerPhone.takeIf(PhoneUtils::isValid)?.let(PhoneUtils::format)
        if (oneLine) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(WordGap, Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.action_sms))
                if (number != null) Text(number, softWrap = false)
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                // Two empty lines, so that the buttons do not grow when the number is complete.
                Column {
                    Text("")
                    Text("")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.action_sms))
                    if (number != null) Text(number, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun QrAction(
    showIcon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    NeonButton(
        onClick = onClick,
        modifier = modifier,
        style = NeonButtonStyle.SECONDARY,
        contentPadding = CompactPadding,
    ) {
        if (showIcon) ActionIcon(Icons.Filled.QrCode2)
        Text(stringResource(R.string.action_show_qr))
    }
}

@Composable
private fun ActionIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize))
    Spacer(Modifier.width(IconGap))
}

/** Rarely used, so it is the smallest. Android's own window behind it can copy the message as well. */
@Composable
private fun ShareAction(
    onClick: () -> Unit,
    modifier: Modifier,
) {
    NeonButton(
        onClick = onClick,
        modifier = modifier.width(ShareWidth),
        style = NeonButtonStyle.SECONDARY,
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            Icons.Filled.Share,
            contentDescription = stringResource(R.string.action_share),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Preview(name = "Phone", widthDp = 411)
@Preview(name = "Narrow", widthDp = 320, fontScale = 1.3f)
@Preview(name = "Narrow, large text", widthDp = 320, fontScale = 2f)
@Composable
private fun CustomerIntakeActionBarPreview() {
    CyberpunkTheme(darkTheme = true) {
        CustomerIntakeActionBar(
            customerPhone = "(502) 555-0123",
            onSmsClick = {},
            onShowQrClick = {},
            onShareClick = {},
        )
    }
}
