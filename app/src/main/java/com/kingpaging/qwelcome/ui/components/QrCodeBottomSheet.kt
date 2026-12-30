@file:OptIn(ExperimentalMaterial3Api::class)

package com.kingpaging.qwelcome.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.*
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.ui.ObserveIntakeWindow
import com.kingpaging.qwelcome.ui.PrivateVisitContent
import com.kingpaging.qwelcome.util.WifiQrGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    isVisitActive: () -> Boolean = { true },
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
    // Discard the old pattern synchronously, even before the next producer starts.
    val preview = key(wifiString) { rememberQrPreview(wifiString) }
    // Keep the one outstanding choice across rotation, never in Android's saved state.
    val pdf = retain { PendingWifiQrPdf() }
    val actionController =
        remember(context, imageService, scope, haptic, pdf) {
            QrCodeActionController(context, imageService, scope, haptic, pdf)
        }
    val chooseFile =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
            actionController.onPdfDestination(uri, request, isVisitActive)
        }
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val keepScreenOn = keepScreenOnWhileScanning()
    val hostWindow = LocalWindowInfo.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        ObserveIntakeWindow()
        val window = LocalWindowInfo.current
        // A sheet can have its own focus or share the host's during the handoff.
        val hasFocus = { window.isWindowFocused || hostWindow.isWindowFocused }
        val focused = hasFocus()
        LaunchedEffect(focused) {
            if (!focused) actionController.cancelPendingShare()
        }
        PrivateVisitContent(hidden = !focused) {
            QrCodeScrollableContent(
                qrPainter = preview.painter,
                previewFailed = preview.failed,
                network =
                    QrCodeNetworkDetails(
                        ssid = request.ssid,
                        isOpenNetwork = request.isOpen,
                        securityType = request.effectiveSecurityType,
                        password = if (request.isOpen) "" else request.password,
                        isHiddenNetwork = request.isHiddenNetwork,
                    ),
                isSaving = actionController.isSaving,
                isSharing = actionController.isSharing,
                isPrinting = actionController.isPrinting,
                isSavingPdf = actionController.isSavingPdf,
                actions =
                    QrCodeSheetActions(
                        onSave = { actionController.save(request) },
                        onSavePdf = {
                            if (hasFocus() && isVisitActive()) {
                                actionController.choosePdf(request) { chooseFile.launch(it) }
                            }
                        },
                        onPrint = { actionController.print(request, isVisitActive) },
                        onShare = { actionController.share(request) { hasFocus() && isVisitActive() } },
                        onDismiss = onDismiss,
                    ),
                modifier = if (keepScreenOn && focused) Modifier.keepScreenOn() else Modifier,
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

internal class PendingWifiQrPdf {
    private var request by mutableStateOf<WifiQrImageRequest?>(null)
    val waiting: Boolean get() = request != null

    fun choose(
        sign: WifiQrImageRequest,
        launchPicker: () -> Unit,
    ) {
        request = sign
        var launched = false
        try {
            launchPicker()
            launched = true
        } finally {
            if (!launched) request = null
        }
    }

    fun takeFor(current: WifiQrImageRequest): WifiQrImageRequest? {
        val original = request
        request = null
        return original?.takeIf { it == current }
    }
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
    private val pdf: PendingWifiQrPdf = PendingWifiQrPdf(),
) {
    val messages = SnackbarHostState()
    var isSaving by mutableStateOf(false)
        private set
    var isSharing by mutableStateOf(false)
        private set
    private var pendingShare: Job? = null
    var isPrinting by mutableStateOf(false)
        private set
    private var writingPdf by mutableStateOf(false)
    val isSavingPdf: Boolean
        get() = writingPdf || pdf.waiting
    val isBusy: Boolean
        get() = isSaving || isSharing || isPrinting || isSavingPdf

    fun choosePdf(
        request: WifiQrImageRequest,
        launchPicker: (String) -> Unit,
    ) {
        if (isBusy || !scope.isActive) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            runQrAction(context, haptic, R.string.qr_pdf_failed) {
                pdf.choose(request) { launchPicker(context.getString(R.string.qr_print_document_title) + ".pdf") }
            }
        }
    }

    fun onPdfDestination(
        uri: Uri?,
        current: WifiQrImageRequest,
        isVisitActive: () -> Boolean,
    ) {
        val original = pdf.takeFor(current) ?: return
        if (uri == null || !scope.isActive || !isVisitActive()) return
        saveSign(R.string.qr_pdf_failed, R.string.qr_pdf_saved, toPdf = true) {
            imageService.savePdf(original, uri)
        }
    }

    fun save(request: WifiQrImageRequest) {
        saveSign(R.string.toast_qr_save_failed, R.string.toast_qr_saved, toPdf = false) {
            imageService.saveToGallery(request)
        }
    }

    private fun saveSign(
        @StringRes failed: Int,
        @StringRes saved: Int,
        toPdf: Boolean,
        write: suspend () -> Unit,
    ) {
        if (isBusy) return
        if (toPdf) writingPdf = true else isSaving = true
        // Undispatched, so that closing the sheet in the same moment cannot stop the save from starting.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(NonCancellable) {
                    runQrAction(context, haptic, failed) {
                        write()
                        haptic.worked()
                        reportSaved(saved)
                    }
                }
            } finally {
                if (toPdf) writingPdf = false else isSaving = false
            }
        }
    }

    private fun reportSaved(
        @StringRes saved: Int,
    ) {
        if (!scope.isActive) return showMessage(context, saved)
        val message = IconMessage(context.getString(saved), LineIcon.CHECK)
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
                if (!isRead) showMessage(context, saved)
                throw exception
            }
        }
    }

    fun cancelPendingShare() {
        pendingShare?.cancel()
    }

    fun share(
        request: WifiQrImageRequest,
        canOpenChooser: () -> Boolean = { true },
    ) {
        if (isBusy || !scope.isActive) return
        isSharing = true
        pendingShare =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    runQrAction(context, haptic, R.string.toast_qr_share_failed) {
                        imageService.prepareShare(request) { uri ->
                            if (!canOpenChooser()) return@prepareShare false
                            context.startActivity(shareChooser(request, uri))
                            true
                        }
                    }
                } finally {
                    isSharing = false
                }
            }
    }

    private fun shareChooser(
        request: WifiQrImageRequest,
        uri: Uri,
    ): Intent {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, request.shareText { id, details -> context.getString(id, *details) })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        // Only the system preview belongs in a separate task excluded from Recents.
        return Intent
            .createChooser(send, context.getString(R.string.chooser_share_wifi_qr))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
    }

    fun print(
        request: WifiQrImageRequest,
        isVisitActive: () -> Boolean,
    ) {
        if (isBusy) return
        isPrinting = true
        scope.launch {
            var submitted = false
            try {
                runQrAction(context, haptic, R.string.qr_print_failed) {
                    printWifiQrArtwork(
                        context,
                        currentSign = { request.takeIf { scope.isActive && isVisitActive() } },
                        onFinished = { isPrinting = false },
                    )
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
private fun rememberQrPreview(payload: String): QrArtworkPreview {
    val preview by produceState(QrArtworkPreview()) {
        try {
            value = withContext(Dispatchers.Default) { QrArtworkPreview(WifiQrPhonePainter(payload)) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IllegalArgumentException) {
            value = failedPreview(exception)
        } catch (exception: IllegalStateException) {
            value = failedPreview(exception)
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
