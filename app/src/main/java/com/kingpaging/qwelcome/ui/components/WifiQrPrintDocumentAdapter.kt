package com.kingpaging.qwelcome.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Log
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.WifiQrArtworkLabels
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.data.wifiQrArtworkLabels
import com.kingpaging.qwelcome.data.wifiQrPrintAttributes
import com.kingpaging.qwelcome.data.writeWifiQrPdf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream

private const val FIRST_PAGE = 0
private const val PAGE_COUNT = 1

internal fun printWifiQrArtwork(
    context: Context,
    currentSign: () -> WifiQrImageRequest?,
    onFinished: () -> Unit,
) {
    val activity = context.printActivity() ?: error("Printing requires an Activity")
    val manager = activity.getSystemService(PrintManager::class.java) ?: error("Printing is unavailable")
    val adapter = WifiQrPrintDocumentAdapter(activity, currentSign, onFinished = onFinished)
    var submitted = false
    try {
        checkNotNull(
            manager.print(
                // Print queues show this name, so the network is not in it.
                activity.getString(R.string.qr_print_document_title),
                adapter,
                wifiQrPrintAttributes(activity),
            ),
        ) { "The print dialog could not be opened" }
        submitted = true
    } finally {
        if (!submitted) adapter.onFinish()
    }
}

private tailrec fun Context.printActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> if (baseContext === this) null else baseContext.printActivity()
        else -> null
    }

internal data class WifiQrPrintLayout(
    val attributes: PrintAttributes,
    val preview: Boolean,
)

/** Android owns the preview window. Only an explicitly requested final document gets a real sign. */
internal class WifiQrPrintDocumentAdapter(
    context: Context,
    private val currentSign: () -> WifiQrImageRequest?,
    private val labels: WifiQrArtworkLabels = wifiQrArtworkLabels(context.resources),
    private val onFinished: () -> Unit = {},
) : PrintDocumentAdapter() {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val errorMessage = context.getString(R.string.qr_print_failed)
    private val documentName = context.getString(R.string.qr_print_document_title) + ".pdf"
    private var layout: WifiQrPrintLayout? = null
    private var finished = false

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        val previous = layout
        layout = null
        if (cancellationSignal.isCanceled) {
            callback.onLayoutCancelled()
        } else if (newAttributes.mediaSize == null || extras?.containsKey(EXTRA_PRINT_PREVIEW) != true) {
            // Without Android's preview flag we cannot safely choose what to write.
            callback.onLayoutFailed(errorMessage)
        } else {
            val next = WifiQrPrintLayout(newAttributes, extras.getBoolean(EXTRA_PRINT_PREVIEW, true))
            layout = next
            val info =
                PrintDocumentInfo
                    .Builder(documentName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PAGE_COUNT)
                    .build()
            // Save as PDF can reuse the same paper. Never reuse a preview for print or vice versa.
            callback.onLayoutFinished(info, previous != next || oldAttributes != newAttributes)
        }
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        val selectedLayout = layout
        val writeJob =
            scope.launch {
                try {
                    val writtenPages =
                        writeAndCloseDocument(selectedLayout, pages, destination, cancellationSignal)
                    cancellationSignal.throwIfCanceled()
                    callback.onWriteFinished(writtenPages)
                } catch (_: CancellationException) {
                    withContext(NonCancellable) { callback.onWriteCancelled() }
                } catch (_: OperationCanceledException) {
                    callback.onWriteCancelled()
                } catch (exception: IOException) {
                    reportWriteFailure(callback, exception)
                } catch (exception: IllegalArgumentException) {
                    reportWriteFailure(callback, exception)
                } catch (exception: IllegalStateException) {
                    reportWriteFailure(callback, exception)
                } catch (exception: SecurityException) {
                    reportWriteFailure(callback, exception)
                } finally {
                    cancellationSignal.setOnCancelListener(null)
                }
            }
        cancellationSignal.setOnCancelListener { writeJob.cancel() }
    }

    override fun onFinish() {
        if (finished) return
        finished = true
        scope.cancel()
        onFinished()
    }

    internal suspend fun writeAndCloseDocument(
        selectedLayout: WifiQrPrintLayout?,
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
    ): Array<PageRange> =
        try {
            withContext(Dispatchers.IO) {
                writeDocument(selectedLayout, pages, destination, cancellationSignal)
            }
        } finally {
            // Also close when cancellation prevents the IO block from starting.
            withContext(NonCancellable + Dispatchers.IO) { destination.close() }
        }

    private suspend fun writeDocument(
        selectedLayout: WifiQrPrintLayout?,
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
    ): Array<PageRange> {
        val coroutineContext = currentCoroutineContext()
        val checkCancellation = {
            coroutineContext.ensureActive()
            cancellationSignal.throwIfCanceled()
        }
        return ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
            checkCancellation()
            requireNotNull(selectedLayout) { "Print layout is not ready" }
            if (pages.none { FIRST_PAGE in it.start..it.end }) return@use emptyArray()
            val sign =
                if (selectedLayout.preview) {
                    null
                } else {
                    // A print window may outlive the visit. Check the form's deadline on the UI thread.
                    withContext(Dispatchers.Main.immediate) { checkNotNull(currentSign()) }
                }
            writeWifiQrPdf(
                appContext,
                selectedLayout.attributes,
                CancellationCheckingOutputStream(output, checkCancellation),
                sign,
                labels,
                checkCancellation,
            )
            arrayOf(PageRange(FIRST_PAGE, FIRST_PAGE))
        }
    }

    private fun reportWriteFailure(
        callback: WriteResultCallback,
        exception: Exception,
    ) {
        Log.e("WifiQrPrint", "Could not write Wi-Fi sign PDF: ${exception.javaClass.simpleName}")
        callback.onWriteFailed(errorMessage)
    }
}

private class CancellationCheckingOutputStream(
    private val output: OutputStream,
    private val checkCancellation: () -> Unit,
) : OutputStream() {
    override fun write(value: Int) {
        checkCancellation()
        output.write(value)
    }

    override fun write(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ) {
        checkCancellation()
        output.write(buffer, offset, length)
    }
}
