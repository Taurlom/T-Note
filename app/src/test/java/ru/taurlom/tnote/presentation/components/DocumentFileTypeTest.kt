package ru.taurlom.tnote.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.taurlom.tnote.domain.model.DocumentAttachment

class DocumentFileTypeTest {
    private fun type(name: String, mime: String = "application/octet-stream") =
        DocumentAttachment("a", "document_files/a", name, mime, 1).fileType()

    @Test
    fun `PDF detection accepts mixed case names and MIME without an extension`() {
        assertEquals(DocumentFileKind.PDF, type("Report.PdF").kind)
        assertEquals(DocumentFileType("PDF", DocumentFileKind.PDF), type("Report", "application/pdf"))
        assertEquals(DocumentFileKind.OTHER, type("Report.pdf.zip").kind)
    }

    @Test
    fun `office formats use their family color and retain exact extension`() {
        for (extension in listOf("xls", "xlsx", "xlsm", "xlsb", "csv", "ods")) {
            assertEquals(DocumentFileKind.EXCEL, type("Sheet.$extension").kind)
            assertEquals(extension.uppercase(), type("Sheet.$extension").extension)
        }
        for (extension in listOf("doc", "docx", "docm", "dotx", "odt", "rtf")) {
            assertEquals(DocumentFileKind.WORD, type("Letter.$extension").kind)
        }
        assertEquals("FILE", type("No extension").extension)
        assertEquals("ZIP", type("Archive.zip").extension)
    }

    @Test
    fun `PDF rendering size bounds memory for extreme aspect ratios`() {
        for ((width, height) in listOf(595 to 842, 842 to 595, 1 to 100000, 100000 to 1, 200000 to 200000)) {
            val (bitmapWidth, bitmapHeight) = pdfBitmapSize(width, height, 8000)
            assertTrue(bitmapWidth in 1..4096)
            assertTrue(bitmapHeight in 1..4096)
            assertTrue(bitmapWidth.toLong() * bitmapHeight <= 4_005_000)
        }
        assertEquals(1000 to 2000, pdfBitmapSize(500, 1000, 1000))
    }
}
