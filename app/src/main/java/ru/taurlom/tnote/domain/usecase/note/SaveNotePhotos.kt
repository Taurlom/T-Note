package ru.taurlom.tnote.domain.usecase.note

import ru.taurlom.tnote.domain.repository.PhotoCopyException
import ru.taurlom.tnote.domain.repository.PhotoStorage
import ru.taurlom.tnote.domain.repository.withSavedPhotos
import ru.taurlom.tnote.domain.util.NoteImageRefs

internal suspend fun <T> PhotoStorage.withNotePhotos(
    markdown: String,
    newUris: List<String>,
    write: suspend (content: String, paths: List<String>) -> T,
): T {
    val references = NoteImageRefs.extractAll(markdown)
    val pending = newUris.toSet()
    if (references.any { isTemporaryPhoto(it) && it !in pending }) throw PhotoCopyException()
    val sources = references.filter { it in pending }.distinct()
    return withSavedPhotos(sources) { saved ->
        val content = NoteImageRefs.replace(markdown, sources.zip(saved).toMap())
        val paths = NoteImageRefs.extractAll(content).filter { it.startsWith("note_photos/") }
        write(content, paths.distinct())
    }
}

private fun isTemporaryPhoto(ref: String): Boolean =
    ref.startsWith("content:", ignoreCase = true) || ref.startsWith("file:", ignoreCase = true)
