@file:OptIn(ExperimentalMaterial3Api::class)

package com.kingpaging.qwelcome.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.data.renderWifiQrBitmap
import com.kingpaging.qwelcome.data.wifiQrArtworkLabels
import com.kingpaging.qwelcome.util.WifiQrGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ARTWORK_PREVIEW_WIDTH = 1280

// Time enough to aim a camera. After that, a phone left on a table must be able to lock itself.
private const val SCREEN_ON_MILLIS = 5 * 60 * 1000L

// Closing the sheet sooner takes the message away before anyone can have read it.
private const val TIME_TO_READ_MILLIS = 1_000L

@Composable
fun QrCodeBottomSheet(
    ssid: String,
    password: String,
    isOpenNetwork: Boolean = false,
    securityType: WifiQrGenerator.SecurityType = WifiQrGenerator.DEFAULT_SECURITY_TYPE,
    isHiddenNetwork: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val imageService = remember(context) { QrCodeImageService(context) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val request =
        remember(ssid, password, isOpenNetwork, securityType, isHiddenNetwork) {
            WifiQrImageRequest(ssid, password, isOpenNetwork, securityType, isHiddenNetwork)
        }
    val wifiString =
        remember(request) {
            try {
                request.payload()
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    if (wifiString == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.title_wifi_qr_code)) },
            text = { Text(stringResource(R.string.error_qr_invalid_credentials)) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        )
        return
    }
    val preview = rememberQrArtworkPreview(request)
    val actionController =
        remember(context, imageService, scope, haptic) {
            QrCodeActionController(context, imageService, scope, haptic)
        }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val keepScreenOn = keepScreenOnWhileScanning()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box {
            QrCodeScrollableContent(
                qrPainter = preview.painter,
                previewFailed = preview.failed,
                network =
                    QrCodeNetworkDetails(
                        ssid = request.ssid,
                        isOpenNetwork = request.isOpen,
                        securityType = request.effectiveSecurityType,
                        password = request.password,
                        isHiddenNetwork = request.isHiddenNetwork,
                    ),
                isSaving = actionController.isSaving,
                isSharing = actionController.isSharing,
                isPrinting = actionController.isPrinting,
                actions =
                    QrCodeSheetActions(
                        onSave = { actionController.save(request) },
                        onPrint = { actionController.print(request) },
                        onShare = { actionController.share(request) },
                    ),
                modifier = if (keepScreenOn) Modifier.keepScreenOn() else Modifier,
            )
            MessageHost(actionController.messages, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/**
 * True for [SCREEN_ON_MILLIS] after the code was opened. Turning the phone does not start the time again.
 * The end is retained, not saved: if Android closed the app meanwhile, the next sheet would still get
 * the old end.
 */
@Composable
private fun keepScreenOnWhileScanning(): Boolean {
    val endsAt = retain { SystemClock.elapsedRealtime() + SCREEN_ON_MILLIS }
    val keepScreenOn by produceState(initialValue = SystemClock.elapsedRealtime() < endsAt) {
        delay(endsAt - SystemClock.elapsedRealtime())
        value = false
    }
    return keepScreenOn
}

/**
 * Does one thing at a time with the sign. A save outlives the sheet: once started it is finished and
 * reported, even when the sheet was closed or the phone was turned meanwhile. A message of Android itself
 * reaches the technician then. In an open sheet it would cover the buttons.
 */
internal class QrCodeActionController(
    private val context: Context,
    private val imageService: QrCodeImageService,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
) {
    val messages = SnackbarHostState()
    var isSaving by mutableStateOf(false)
        private set
    var isSharing by mutableStateOf(false)
        private set
    var isPrinting by mutableStateOf(false)
        private set
    val isBusy: Boolean
        get() = isSaving || isSharing || isPrinting

    fun save(request: WifiQrImageRequest) {
        if (isBusy) return
        isSaving = true
        // Undispatched, so that closing the sheet in the same moment cannot stop the save from starting.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(NonCancellable) {
                    runQrAction(context, haptic, R.string.toast_qr_save_failed) {
                        imageService.saveToGallery(request)
                        haptic.worked()
                        reportSaved()
                    }
                }
            } finally {
                isSaving = false
            }
        }
    }

    private fun reportSaved() {
        if (!scope.isActive) return showMessage(context, R.string.toast_qr_saved)
        val message = IconMessage(context.getString(R.string.toast_qr_saved), LineIcon.CHECK)
        // On its own, because the next action must not wait for the message to leave.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var isRead = false
            launch {
                delay(TIME_TO_READ_MILLIS)
                isRead = true
            }
            try {
                messages.currentSnackbarData?.dismiss()
                messages.showSnackbar(message)
            } catch (exception: CancellationException) {
                if (!isRead) showMessage(context, R.string.toast_qr_saved)
                throw exception
            }
        }
    }

    fun share(request: WifiQrImageRequest) {
        if (isBusy) return
        isSharing = true
        scope.launch {
            try {
                runQrAction(context, haptic, R.string.toast_qr_share_failed) {
                    val resources = context.resources
                    val uri = imageService.prepareShare(request)
                    val intent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_TEXT,
                                request.shareText { id, details -> resources.getString(id, *details) },
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    context.startActivity(
                        Intent.createChooser(intent, resources.getString(R.string.chooser_share_wifi_qr)),
                    )
                }
            } finally {
                isSharing = false
            }
        }
    }

    fun print(request: WifiQrImageRequest) {
        if (isBusy) return
        isPrinting = true
        scope.launch {
            var submitted = false
            try {
                runQrAction(context, haptic, R.string.qr_print_failed) {
                    printWifiQrArtwork(context, request) { isPrinting = false }
                    submitted = true
                }
            } finally {
                if (!submitted) isPrinting = false
            }
        }
    }
}

private data class QrArtworkPreview(
    val painter: Painter? = null,
    val failed: Boolean = false,
)

private fun failedPreview(exception: Exception): QrArtworkPreview {
    Log.e("QrCodeBottomSheet", "QR artwork preview failed: ${exception.javaClass.simpleName}")
    return QrArtworkPreview(failed = true)
}

@Composable
private fun rememberQrArtworkPreview(request: WifiQrImageRequest): QrArtworkPreview {
    val labels = wifiQrArtworkLabels(androidx.compose.ui.platform.LocalResources.current)
    val preview by produceState(QrArtworkPreview(), request, labels) {
        value = QrArtworkPreview()
        var pendingBitmap: Bitmap? = null
        try {
            val bitmap =
                withContext(Dispatchers.Default) {
                    renderWifiQrBitmap(request, ARTWORK_PREVIEW_WIDTH, labels).also { pendingBitmap = it }
                }
            value = QrArtworkPreview(BitmapPainter(bitmap.asImageBitmap()))
            // A displayed bitmap follows painter/GC ownership so a pending display list stays valid.
            pendingBitmap = null
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: java.io.IOException) {
            value = failedPreview(exception)
        } catch (exception: IllegalArgumentException) {
            value = failedPreview(exception)
        } catch (exception: IllegalStateException) {
            value = failedPreview(exception)
        } finally {
            // Also covers cancellation while the result is dispatched back to Main.
            pendingBitmap?.recycle()
        }
    }
    return preview
}

// The gallery, the print service and other apps can pass on any error. None of them may close the app.
@Suppress("TooGenericExceptionCaught")
private suspend fun runQrAction(
    context: Context,
    haptic: HapticFeedback,
    messageRes: Int,
    action: suspend () -> Unit,
) {
    try {
        action()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        // An external app's error may quote the credentials in the sign.
        Log.e("QrCodeBottomSheet", "QR image action failed: ${exception.javaClass.simpleName}")
        haptic.failed()
        showMessage(context, if (exception is SecurityException) R.string.toast_permission_denied else messageRes)
    }
}

/** Uses the app itself, because the screen may be gone by now. */
private fun showMessage(
    context: Context,
    messageRes: Int,
) = Toast.makeText(context.applicationContext, messageRes, Toast.LENGTH_SHORT).show()
