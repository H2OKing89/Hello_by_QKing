package com.kingpaging.qwelcome.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.kingpaging.qwelcome.util.sanitizeFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream

private const val PNG_QUALITY = 100
private const val GALLERY_FOLDER = "Hello by QKing"

/** Owns image resources and storage; the UI receives only a shareable URI. */
class QrCodeImageService(
    context: Context,
    private val renderBitmap: ((WifiQrImageRequest) -> Bitmap)? = null,
) {
    private val appContext = context.applicationContext
    private val shareCache = QrCodeShareCache(File(appContext.cacheDir, "qr_codes"))

    suspend fun pruneExpiredShares() = withContext(Dispatchers.IO) { shareCache.pruneExpired() }

    /** Only the document the technician chose. No temporary copy or persistent URI grant. */
    suspend fun savePdf(
        request: WifiQrImageRequest,
        destination: Uri,
    ) {
        require(destination.scheme == ContentResolver.SCHEME_CONTENT)
        withContext(Dispatchers.IO) {
            val stream =
                appContext.contentResolver.openOutputStream(destination, "wt")
                    ?: throw IOException("Could not open the PDF destination")
            stream.use { writeWifiQrPdf(appContext, wifiQrPrintAttributes(appContext), it, request) }
        }
    }

    /** Keep the image only after the caller accepts the URI on its original dispatcher. */
    suspend fun prepareShare(
        request: WifiQrImageRequest,
        handOff: (Uri) -> Boolean,
    ) {
        var pending: File? = null
        try {
            val uri =
                withContext(Dispatchers.IO) {
                    val file =
                        withBitmap(request) { bitmap ->
                            ensureActive()
                            shareCache.write(request.ssid) { output -> writePng(bitmap, output) }
                        }
                    // Cancellation can discard the result on the way back to the UI.
                    pending = file
                    FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", file)
                }
            currentCoroutineContext().ensureActive()
            if (handOff(uri)) pending = null
        } finally {
            pending?.let { file -> withContext(NonCancellable + Dispatchers.IO) { file.delete() } }
        }
    }

    suspend fun saveToGallery(request: WifiQrImageRequest) {
        withContext(Dispatchers.IO) {
            val networkName = sanitizeFileName(request.ssid)
            val filename = "Wi-Fi_QR_${networkName}_${System.currentTimeMillis()}.png"
            withBitmap(request) { bitmap -> saveToMediaStore(bitmap, filename) }
        }
    }

    private inline fun <T> withBitmap(
        request: WifiQrImageRequest,
        action: (Bitmap) -> T,
    ): T {
        val bitmap =
            try {
                renderBitmap?.invoke(request)
                    ?: renderWifiQrBitmap(request, labels = wifiQrArtworkLabels(appContext.resources))
            } catch (error: OutOfMemoryError) {
                throw IOException("Not enough memory to create Wi-Fi artwork", error)
            }
        return try {
            action(bitmap)
        } finally {
            // Cleanup stays on the producing dispatcher, even if the caller is canceled.
            bitmap.recycle()
        }
    }

    private fun saveToMediaStore(
        bitmap: Bitmap,
        filename: String,
    ) {
        val resolver = appContext.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/$GALLERY_FOLDER")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val uri =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Failed to create media entry")
        var completed = false
        try {
            writeMediaBitmap(resolver, uri, bitmap)
            val published = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            if (resolver.update(uri, published, null, null) == 0) {
                throw IOException("Failed to publish media entry")
            }
            completed = true
        } finally {
            if (!completed) resolver.delete(uri, null, null)
        }
    }
}

private fun writeMediaBitmap(
    resolver: ContentResolver,
    uri: Uri,
    bitmap: Bitmap,
) {
    val output = resolver.openOutputStream(uri) ?: throw IOException("Failed to open output stream")
    output.use { writePng(bitmap, it) }
}

private fun writePng(
    bitmap: Bitmap,
    output: OutputStream,
) {
    if (!bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output)) throw IOException("Failed to encode QR PNG")
}
