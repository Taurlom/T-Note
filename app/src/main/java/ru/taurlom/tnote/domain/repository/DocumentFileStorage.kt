package ru.taurlom.tnote.domain.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.domain.model.DocumentAttachment

interface DocumentFileStorage {
    suspend fun save(sources: List<String>): List<DocumentAttachment>
    suspend fun delete(paths: List<String>)
}

sealed class DocumentFileException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    data object TooLarge : DocumentFileException("Attachment exceeds 50 MiB")
    data object TooMany : DocumentFileException("Document exceeds 20 files")
    class CopyFailed(cause: Throwable) : DocumentFileException("Cannot copy attachment", cause)
}

internal suspend fun <T> DocumentFileStorage.withSavedFiles(sources: List<String>, write: suspend (List<DocumentAttachment>) -> T): T {
    val files = save(sources)
    return try {
        write(files)
    } catch (e: CancellationException) {
        // A cancelled Room transaction may already have committed. Keep referenced files intact.
        throw e
    } catch (e: Exception) {
        withContext(NonCancellable) {
            runCatching { delete(files.map { it.relativePath }) }.exceptionOrNull()?.let(e::addSuppressed)
        }
        throw e
    }
}
