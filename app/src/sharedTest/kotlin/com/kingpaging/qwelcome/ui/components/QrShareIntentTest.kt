package com.kingpaging.qwelcome.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class QrShareIntentTest {
    @Test
    fun losingTheVisitBeforeHandoffLeavesNoPreparedImage() {
        val opened = mutableListOf<Intent>()
        val context =
            object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
                override fun startActivity(intent: Intent) {
                    opened += intent
                }
            }
        val cache = File(context.cacheDir, "qr_codes")
        val before = cache.listFiles().orEmpty().toSet()
        val request = WifiQrImageRequest("Example-Home-5G", "fiber-demo-2026")
        val service = QrCodeImageService(context) { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }

        runBlocking {
            QrCodeActionController(context, service, this, FakeHapticFeedback()).share(request) { false }
        }

        assertTrue(opened.isEmpty())
        assertEquals(0, (cache.listFiles().orEmpty().toSet() - before).size)
    }

    @Test
    fun separatePreviewKeepsTheImageAndTextWithReadAccessOnly() {
        val opened = mutableListOf<Intent>()
        val context =
            object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
                override fun startActivity(intent: Intent) {
                    opened += intent
                }
            }
        val request = WifiQrImageRequest("Example-Home-5G", "fiber-demo-2026")
        val service = QrCodeImageService(context) { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }
        runBlocking { QrCodeActionController(context, service, this, FakeHapticFeedback()).share(request) }

        val chooser = opened.single()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = checkNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        val uri = checkNotNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals("content", uri.scheme)
        assertEquals("${context.packageName}.provider", uri.authority)
        assertEquals(request.shareText { id, args -> context.getString(id, *args) }, send.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, send.flags)

        // The preview contains both credentials. Only the chooser should be in a separate task.
        assertTrue(chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(chooser.flags and Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS != 0)
    }
}
