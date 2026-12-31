@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.HelloButton
import com.kingpaging.qwelcome.ui.components.HelloButtonStyle
import com.kingpaging.qwelcome.ui.theme.HelloAppTheme
import com.kingpaging.qwelcome.util.PhoneUtils
import kotlin.math.roundToInt

private const val NUMBER_PATTERN = "(000) 000-0000"

/**
 * The screen moves this whole bar above the keyboard. Only the available width and the
 * typeface determine how the actions fit, so opening the keyboard never removes a command.
 */
@Composable
internal fun CustomerIntakeActionBar(
    customerPhone: String,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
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
                    onSmsClick,
                    onShowQrClick,
                    onShareClick,
                    Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Actions(
    customerPhone: String,
    onSmsClick: () -> Unit,
    onShowQrClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val layout = rowLayout(constraints.maxWidth)
        if (layout.stacked) {
            Column(
                modifier = Modifier.padding(horizontal = StackedMargin, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(ButtonGap),
            ) {
                TextAction(customerPhone, layout, onSmsClick, Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGap),
                ) {
                    QrAction(showIcon = true, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
                    ShareAction(onShareClick, Modifier.fillMaxHeight())
                }
            }
        } else {
            Row(
                // All as tall as the tallest one.
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RowMargin, vertical = 8.dp)
                        .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(ButtonGap),
            ) {
                TextAction(customerPhone, layout, onSmsClick, Modifier.weight(TEXT_WEIGHT).fillMaxHeight())
                QrAction(layout == RowLayout.WITH_ICONS, onShowQrClick, Modifier.weight(1f).fillMaxHeight())
                ShareAction(onShareClick, Modifier.fillMaxHeight())
            }
        }
    }
}

private enum class RowLayout(
    val stacked: Boolean = false,
    val twoLines: Boolean = false,
) {
    WITH_ICONS,
    ONE_LINE,
    TWO_LINES(twoLines = true),
    STACKED(stacked = true),
    STACKED_TWO_LINES(stacked = true, twoLines = true),
}

/** Measured, because every theme has its own font: the number must never be cut off. */
@Composable
private fun rowLayout(rowWidthPx: Int): RowLayout {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val text = stringResource(R.string.action_sms)
    val qr = stringResource(R.string.action_show_qr)
    return remember(rowWidthPx, density, measurer, style, text, qr) {
        with(density) {
            fun widthOf(label: String) = measurer.measure(label, style, softWrap = false).size.width

            // Match Compose's separate rounding of each side, gap and icon before adding them.
            val compact = CompactSides.roundToPx() * 2
            val tight = TightSides.roundToPx() * 2
            val icon = IconSize.roundToPx() + IconGap.roundToPx()
            val shared = rowWidthPx - RowMargin.roundToPx() * 2 - ShareWidth.roundToPx() - ButtonGap.roundToPx() * 2
            // Row gives any rounding remainder to the first weighted child (Text).
            val forQr = (shared / (TEXT_WEIGHT + 1)).roundToInt()
            val forText = shared - forQr

            // Some fonts have wider fours than zeros. Reserve the number before the first digit is typed.
            val number = ('0'..'9').maxOf { widthOf(NUMBER_PATTERN.replace('0', it)) }
            val labelAndNumber = widthOf(text) + WordGap.roundToPx() + number
            val oneLine = labelAndNumber + compact
            val qrLabel = widthOf(qr) + compact
            when {
                oneLine + icon <= forText && qrLabel + icon <= forQr -> RowLayout.WITH_ICONS
                oneLine <= forText && qrLabel <= forQr -> RowLayout.ONE_LINE
                number + tight <= forText -> RowLayout.TWO_LINES
                labelAndNumber + tight <= rowWidthPx - StackedMargin.roundToPx() * 2 -> RowLayout.STACKED
                else -> RowLayout.STACKED_TWO_LINES
            }
        }
    }
}

private const val TEXT_WEIGHT = 1.75f
private val RowMargin = 16.dp
private val StackedMargin = 8.dp
private val ButtonGap = 8.dp
private val WordGap = 4.dp
private val ShareWidth = 48.dp
private val IconSize = 18.dp
private val IconGap = 8.dp
private val CompactSides = 10.dp
private val TightSides = 4.dp
private val CompactPadding = PaddingValues(horizontal = CompactSides, vertical = 4.dp)
private val TightPadding = PaddingValues(horizontal = TightSides, vertical = 4.dp)

/** Names the number, so that a wrong one is noticed before Messages opens. */
@Composable
private fun TextAction(
    customerPhone: String,
    layout: RowLayout,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    HelloButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = if (layout.stacked || layout.twoLines) TightPadding else CompactPadding,
    ) {
        if (layout == RowLayout.WITH_ICONS) ActionIcon(Icons.AutoMirrored.Filled.Send)
        val number = customerPhone.takeIf(PhoneUtils::isValid)?.let(PhoneUtils::format)
        if (!layout.twoLines) {
            Text(stringResource(R.string.action_sms))
            if (number != null) {
                Spacer(Modifier.width(WordGap))
                Text(number, softWrap = false)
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
    HelloButton(
        onClick = onClick,
        modifier = modifier,
        style = HelloButtonStyle.SECONDARY,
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
    HelloButton(
        onClick = onClick,
        modifier = modifier.width(ShareWidth),
        style = HelloButtonStyle.SECONDARY,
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
    HelloAppTheme(darkTheme = true) {
        CustomerIntakeActionBar(
            customerPhone = "(502) 555-0123",
            onSmsClick = {},
            onShowQrClick = {},
            onShareClick = {},
        )
    }
}
