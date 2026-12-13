package ru.taurlom.tnote.domain.model

data class DocumentAttachment(
    val id: String,
    val relativePath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
) {
    companion object {
        const val MAX_FILES = 20
        const val MAX_BYTES = 50L * 1024 * 1024
    }
}
