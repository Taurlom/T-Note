package ru.taurlom.tnote.presentation.components

import ru.taurlom.tnote.domain.model.DocumentAttachment
import java.util.Locale

internal enum class DocumentFileKind { PDF, EXCEL, WORD, OTHER }

internal data class DocumentFileType(val extension: String, val kind: DocumentFileKind)

internal fun DocumentAttachment.fileType(): DocumentFileType {
    val extension = displayName.substringAfterLast('.', "").trim().uppercase(Locale.ROOT)
    val mime = mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
    val kind = when {
        extension == "PDF" || mime == "application/pdf" -> DocumentFileKind.PDF

        extension in setOf("XLS", "XLSX", "XLSM", "XLSB", "XLTX", "XLTM", "ODS", "CSV") ||
            mime == "application/vnd.ms-excel" || mime.contains("spreadsheetml") ||
            mime.startsWith("application/vnd.ms-excel.") -> DocumentFileKind.EXCEL

        extension in setOf("DOC", "DOCX", "DOCM", "DOT", "DOTX", "DOTM", "ODT", "RTF") ||
            mime == "application/msword" || mime.contains("wordprocessingml") ||
            mime.startsWith("application/vnd.ms-word.") -> DocumentFileKind.WORD

        else -> DocumentFileKind.OTHER
    }
    val label = extension.ifBlank {
        when (kind) {
            DocumentFileKind.PDF -> "PDF"
            DocumentFileKind.EXCEL -> "XLS"
            DocumentFileKind.WORD -> "DOC"
            DocumentFileKind.OTHER -> "FILE"
        }
    }
    return DocumentFileType(label, kind)
}
