@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.WifiQrPatternSize
import com.kingpaging.qwelcome.data.wifiQrOptions
import com.kingpaging.qwelcome.ui.theme.LocalCyberColors
import com.kingpaging.qwelcome.ui.theme.cardShadow
import com.kingpaging.qwelcome.util.WifiQrGenerator
import io.github.alexzhirkevich.qrose.QrCodePainter

private val FrameBorder = 1.dp

/** Draw the pattern directly at screen resolution, keeping each module on whole pixels. */
internal class WifiQrPhonePainter(
    payload: String,
) : Painter() {
    private val code = QrCodePainter(payload, wifiQrOptions())
    override val intrinsicSize = Size.Unspecified

    override fun DrawScope.onDraw() {
        val inside = size.minDimension - 2 * FrameBorder.roundToPx()
        val side = WifiQrPatternSize(code, inside).side.toFloat()
        val offset = ((size.minDimension - side) / 2).toInt().toFloat()
        translate(offset, offset) {
            with(code) { draw(Size(side, side)) }
        }
    }
}

@Composable
internal fun WifiQrPhonePreview(
    painter: Painter?,
    failed: Boolean,
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    if (failed) {
        Text(
            stringResource(R.string.qr_phone_failed),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
        )
        return
    }
    Box(
        modifier =
            Modifier
                .greetSign(isReady = painter != null, shape = shape)
                .clip(shape)
                .background(if (painter == null) colors.surfaceContainer else Color.White)
                .border(FrameBorder, colors.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            // The image has no spoken credentials. Each value is read once in the details below.
            Image(
                painter = painter,
                contentDescription = stringResource(R.string.title_wifi_qr_code),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator()
                Text(
                    stringResource(R.string.qr_phone_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun WifiQrPhoneDetails(
    network: QrCodeNetworkDetails,
    compact: Boolean,
    gap: Dp,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val security = network.effectiveSecurityType
    val open = security == WifiQrGenerator.SecurityType.OPEN
    val password = if (open) stringResource(R.string.strings_qr_artwork_open_password) else network.password
    val label = stringResource(if (open) R.string.qr_phone_open else security.displayLabelResource())
    // Balance long lines without ever inserting a hyphen into a credential.
    val valueStyle = LocalCyberColors.current.wifiDetail.copy(lineBreak = LineBreak.Heading, hyphens = Hyphens.None)
    Surface(
        modifier = Modifier.fillMaxWidth().cardShadow(shape),
        shape = shape,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 16.dp, vertical = gap),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (compact) {
                FlowRow(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailLabel(stringResource(R.string.label_security))
                    DetailLabel(label)
                }
            }
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DetailLabel(stringResource(R.string.strings_qr_artwork_network_label))
                    if (!compact) DetailLabel(label, Modifier.semantics(mergeDescendants = true) {})
                }
                Text(network.ssid, style = valueStyle)
            }
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                DetailLabel(stringResource(R.string.strings_qr_artwork_password_label))
                Text(password, style = valueStyle)
            }
        }
    }
}

@Composable
private fun DetailLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
