@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.util.WifiQrGenerator

private const val LARGE_FONT_SCALE = 1.3f

internal data class QrCodeNetworkDetails(
    val ssid: String,
    val isOpenNetwork: Boolean,
    val securityType: WifiQrGenerator.SecurityType,
    val password: String = "",
    val isHiddenNetwork: Boolean = false,
) {
    override fun toString(): String = "QrCodeNetworkDetails(<redacted>)"

    val effectiveSecurityType: WifiQrGenerator.SecurityType
        get() = if (isOpenNetwork) WifiQrGenerator.SecurityType.OPEN else securityType
}

internal data class QrCodeSheetActions(
    val onSave: () -> Unit,
    val onShare: () -> Unit,
    val onPrint: () -> Unit = {},
    val onSavePdf: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

@Composable
internal fun QrCodeScrollableContent(
    qrPainter: Painter?,
    network: QrCodeNetworkDetails,
    isSaving: Boolean,
    isSharing: Boolean,
    actions: QrCodeSheetActions,
    modifier: Modifier = Modifier,
    previewFailed: Boolean = false,
    isPrinting: Boolean = false,
    isSavingPdf: Boolean = false,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = maxWidth / LocalDensity.current.fontScale < 280.dp
        val gap = if (maxHeight < 600.dp) 8.dp else 12.dp
        val available = constraints.maxHeight
        Layout(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            content = {
                QrCodeSheetHeader(network.isHiddenNetwork, previewFailed, actions.onDismiss)
                WifiQrPhonePreview(qrPainter, previewFailed)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    WifiQrPhoneDetails(network, compact, gap)
                    Spacer(Modifier.height(gap))
                    if (network.effectiveSecurityType != WifiQrGenerator.SecurityType.OPEN) {
                        QrCodePasswordNote()
                        Spacer(Modifier.height(8.dp))
                    }
                    QrOutputActions(isSaving, isSharing, isPrinting, isSavingPdf, actions)
                }
            },
        ) { (title, code, details), bounds ->
            // Measure the actual line breaks first. Below a useful scanning size, let the sheet scroll.
            val head = title.measure(bounds)
            val footer = details.measure(bounds)
            val space = gap.roundToPx()
            val room = available - head.height - footer.height - 2 * space
            val side = minOf(room.coerceIn(216.dp.roundToPx(), 288.dp.roundToPx()), bounds.maxWidth)
            // An error needs the full text width and can take as many lines as necessary.
            val image = code.measure(if (previewFailed) bounds else Constraints.fixed(side, side))
            val top = head.height + space
            val bottom = top + image.height + space
            layout(bounds.maxWidth, bottom + footer.height) {
                head.placeRelative(0, 0)
                image.placeRelative((bounds.maxWidth - image.width) / 2, top)
                footer.placeRelative(0, bottom)
            }
        }
    }
}

@Composable
private fun QrCodeSheetHeader(
    hidden: Boolean,
    failed: Boolean,
    onDismiss: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.strings_qr_artwork_title),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
            }
        }
        if (hidden || !failed) {
            Text(
                stringResource(if (hidden) R.string.qr_phone_hidden else R.string.qr_phone_scan),
                modifier = Modifier.padding(end = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Always there instead of a question at every save, which would soon be tapped away unread. */
@Composable
private fun QrCodePasswordNote() {
    Text(
        text = stringResource(R.string.strings_qr_artwork_password_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun QrOutputActions(
    isSaving: Boolean,
    isSharing: Boolean,
    isPrinting: Boolean,
    isSavingPdf: Boolean,
    actions: QrCodeSheetActions,
) {
    val enabled = !isSaving && !isSharing && !isPrinting && !isSavingPdf
    QrActionPair(
        first = {
            QrOutputButton(
                it,
                R.string.qr_save_image,
                Icons.Default.Download,
                enabled,
                isSaving,
                actions.onSave,
                HelloButtonStyle.PRIMARY,
            )
        },
        second = {
            QrOutputButton(
                it,
                R.string.action_share,
                Icons.Default.Share,
                enabled,
                isSharing,
                actions.onShare,
                HelloButtonStyle.SECONDARY,
            )
        },
    )
    Spacer(Modifier.height(8.dp))
    QrActionPair(
        first = {
            QrOutputButton(
                it,
                R.string.qr_save_pdf,
                Icons.Default.PictureAsPdf,
                enabled,
                isSavingPdf,
                actions.onSavePdf,
            )
        },
        second = {
            QrOutputButton(it, R.string.qr_print_action, Icons.Default.Print, enabled, isPrinting, actions.onPrint)
        },
    )
}

@Composable
private fun QrActionPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

@Composable
private fun QrOutputButton(
    modifier: Modifier,
    @StringRes label: Int,
    icon: ImageVector,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    style: HelloButtonStyle = HelloButtonStyle.TERTIARY,
) {
    HelloButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = style,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}
