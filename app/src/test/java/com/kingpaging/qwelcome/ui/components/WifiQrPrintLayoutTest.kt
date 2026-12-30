package com.kingpaging.qwelcome.ui.components

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.wifiQrPrintAttributes
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WifiQrPrintLayoutTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val paper = wifiQrPrintAttributes(context)
    private val adapter = WifiQrPrintDocumentAdapter(context, { error("Layout must never read credentials") })

    @After
    fun finish() = adapter.onFinish()

    @Test
    fun switchingBetweenPreviewAndFinalAlwaysRequestsFreshOutputEvenOnTheSamePaper() {
        for ((preview, changed) in listOf(true to true, true to false, false to true, true to true)) {
            val extras = Bundle().apply { putBoolean(PrintDocumentAdapter.EXTRA_PRINT_PREVIEW, preview) }
            val result = layout(extras)
            val genericName = context.getString(R.string.qr_print_document_title) + ".pdf"
            verify(exactly = 1) {
                result.onLayoutFinished(
                    match<PrintDocumentInfo> { it.name == genericName && it.pageCount == 1 },
                    changed,
                )
            }
        }
    }

    @Test
    fun aMissingPreviewFlagCannotAuthorizeWritingCredentials() {
        for (extras in listOf(null, Bundle())) {
            val result = layout(extras)
            verify(exactly = 1) { result.onLayoutFailed(context.getString(R.string.qr_print_failed)) }
            verify(exactly = 0) { result.onLayoutFinished(any(), any()) }
        }
    }

    @Test
    fun cancellingLayoutInvalidatesThePreviousPage() {
        val final = Bundle().apply { putBoolean(PrintDocumentAdapter.EXTRA_PRINT_PREVIEW, false) }
        layout(final)
        val result = layout(final, CancellationSignal().apply { cancel() })
        verify(exactly = 1) { result.onLayoutCancelled() }
        val retry = layout(final)
        verify(exactly = 1) { retry.onLayoutFinished(any(), true) }
    }

    private fun layout(
        extras: Bundle?,
        signal: CancellationSignal = CancellationSignal(),
    ): PrintDocumentAdapter.LayoutResultCallback {
        val result = mockk<PrintDocumentAdapter.LayoutResultCallback>(relaxed = true)
        adapter.onLayout(paper, paper, signal, result, extras)
        return result
    }
}
