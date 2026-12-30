package com.kingpaging.qwelcome.data

import android.content.Context
import android.print.PrintAttributes
import android.print.pdf.PrintedPdfDocument
import com.kingpaging.qwelcome.R
import java.io.OutputStream

private const val PRINT_RESOLUTION_DPI = 300

internal fun wifiQrPrintAttributes(context: Context): PrintAttributes =
    PrintAttributes
        .Builder()
        .setMediaSize(PrintAttributes.MediaSize.NA_LETTER.asPortrait())
        .setResolution(
            PrintAttributes.Resolution(
                "qwelcome_wifi",
                context.getString(R.string.qr_print_document_title),
                PRINT_RESOLUTION_DPI,
                PRINT_RESOLUTION_DPI,
            ),
        ).setMinMargins(PrintAttributes.Margins.NO_MARGINS)
        .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
        .build()

/** The print service and the file picker must produce the same one-page sign. */
internal fun writeWifiQrPdf(
    context: Context,
    paper: PrintAttributes,
    output: OutputStream,
    sign: WifiQrImageRequest?,
    labels: WifiQrArtworkLabels = wifiQrArtworkLabels(context.resources),
    checkCancellation: () -> Unit = {},
) {
    val document = PrintedPdfDocument(context, paper)
    try {
        val page = document.startPage(0)
        try {
            checkCancellation()
            // PrintedPdfDocument already starts at the content area's origin.
            val area = page.info.contentRect
            if (sign == null) {
                drawWifiQrPrintPreview(
                    page.canvas,
                    area.width(),
                    area.height(),
                    context.getString(R.string.qr_print_preview_title),
                    context.getString(R.string.qr_print_preview_detail),
                )
            } else {
                drawWifiQrArtwork(page.canvas, sign, area.width(), area.height(), labels)
            }
            checkCancellation()
        } finally {
            document.finishPage(page)
        }
        document.writeTo(output)
        checkCancellation()
    } finally {
        document.close()
    }
}
