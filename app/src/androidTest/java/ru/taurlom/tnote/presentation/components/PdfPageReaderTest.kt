package ru.taurlom.tnote.presentation.components

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfPageReaderTest {
    @Test
    fun rendersSelectedPagesAndReopensAfterClosingHandles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "reader-test.pdf")
        try {
            val document = PdfDocument()
            try {
                for (index in 0..1) {
                    val page = document.startPage(PdfDocument.PageInfo.Builder(200, 300, index + 1).create())
                    page.canvas.drawColor(if (index == 0) Color.RED else Color.BLUE)
                    document.finishPage(page)
                }
                file.outputStream().use { document.writeTo(it) }
            } finally {
                document.close()
            }
            val first = readPdfPage(file, 0, 400)
            assertEquals(2, first.pageCount)
            assertEquals(0, first.pageIndex)
            assertEquals(Color.RED, first.bitmap.getPixel(100, 100))
            first.bitmap.recycle()
            val last = readPdfPage(file, 99, 400)
            assertEquals(1, last.pageIndex)
            assertEquals(Color.BLUE, last.bitmap.getPixel(100, 100))
            last.bitmap.recycle()
        } finally {
            file.delete()
        }
    }

    @Test
    fun invalidPdfFailsInsteadOfReturningEmptyPage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "invalid.pdf").apply { writeText("not a PDF") }
        try {
            assertTrue(runCatching { readPdfPage(file, 0, 400) }.isFailure)
        } finally {
            file.delete()
        }
    }
}
