package ru.taurlom.tnote.presentation.components

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class PdfPageImage(val bitmap: Bitmap, val pageCount: Int, val pageIndex: Int)

/** One page at a time; no document handles or native pages survive a render request. Call on IO. */
internal fun readPdfPage(file: File, requestedPage: Int, targetWidth: Int): PdfPageImage =
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            check(renderer.pageCount > 0) { "PDF contains no pages" }
            val index = requestedPage.coerceIn(0, renderer.pageCount - 1)
            renderer.openPage(index).use { page ->
                val (width, height) = pdfBitmapSize(page.width, page.height, targetWidth)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PdfPageImage(bitmap, renderer.pageCount, index)
                } catch (e: Exception) {
                    bitmap.recycle()
                    throw e
                }
            }
        }
    }

/** Bound both dimensions and total pixels, including unusually tall or wide PDF pages. */
internal fun pdfBitmapSize(pageWidth: Int, pageHeight: Int, targetWidth: Int): Pair<Int, Int> {
    require(pageWidth > 0 && pageHeight > 0)
    val scale = minOf(
        targetWidth.coerceIn(1, 2400).toDouble() / pageWidth,
        4096.0 / maxOf(pageWidth, pageHeight),
        sqrt(4_000_000.0 / (pageWidth.toDouble() * pageHeight)),
    )
    return (pageWidth * scale).roundToInt().coerceAtLeast(1) to (pageHeight * scale).roundToInt().coerceAtLeast(1)
}
