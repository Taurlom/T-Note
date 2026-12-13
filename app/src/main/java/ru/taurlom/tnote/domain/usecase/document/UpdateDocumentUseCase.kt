package ru.taurlom.tnote.domain.usecase.document

import kotlinx.coroutines.flow.first
import ru.taurlom.tnote.di.DocumentPhotos
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.model.DocumentAttachment
import ru.taurlom.tnote.domain.repository.DocumentFileException
import ru.taurlom.tnote.domain.repository.DocumentFileStorage
import ru.taurlom.tnote.domain.repository.DocumentRepository
import ru.taurlom.tnote.domain.repository.PhotoStorage
import ru.taurlom.tnote.domain.repository.withSavedFiles
import ru.taurlom.tnote.domain.repository.withSavedPhotos
import javax.inject.Inject

class UpdateDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
    @DocumentPhotos private val photoStorage: PhotoStorage,
    private val fileStorage: DocumentFileStorage,
) {
    suspend operator fun invoke(
        document: Document,
        newPhotoUris: List<String> = emptyList(),
        removedPhotoPaths: List<String> = emptyList(),
        newFileUris: List<String> = emptyList(),
        removedFileIds: List<String> = emptyList(),
    ) {
        // Файл ложится на диск до записи в базу: теперь это обязательный
        // порядок — база может сослаться только на существующий файл.
        val removedFiles = mutableListOf<String>()
        val updatedPaths = fileStorage.withSavedFiles(newFileUris) { newFiles ->
            photoStorage.withSavedPhotos(newPhotoUris) { newPaths ->
                val fresh = repository.getById(document.id).first() ?: error("Document no longer exists")
                val paths = fresh.photoPaths.filterNot { it in removedPhotoPaths } + newPaths
                val files = fresh.attachments.filterNot { it.id in removedFileIds } + newFiles
                if (files.size > DocumentAttachment.MAX_FILES) throw DocumentFileException.TooMany
                removedFiles += fresh.attachments.filter { it.id in removedFileIds }.map { it.relativePath }
                repository.update(
                    fresh.copy(title = document.title, description = document.description, photoPaths = paths, attachments = files),
                )
                paths
            }
        }

        // Удаляем файлы только после коммита базы и только те, на которые
        // не осталось ссылок (вдруг их параллельно вернул другой редактор).
        photoStorage.deletePhotos(removedPhotoPaths.filterNot { it in updatedPaths })
        fileStorage.delete(removedFiles)
    }

    suspend fun removeAttachment(documentId: Long, attachmentId: String) {
        val fresh = repository.getById(documentId).first() ?: return
        val attachment = fresh.attachments.find { it.id == attachmentId } ?: return
        repository.update(fresh.copy(attachments = fresh.attachments.filterNot { it.id == attachmentId }))
        fileStorage.delete(listOf(attachment.relativePath))
    }

    /**
     * Точечная замена пути фото (кроп). Читает документ свежим из базы, а не
     * из снапшота UI: запись по устаревшему снапшоту перетирала соседние
     * правки и роняла ссылки на фото (файлы оставались сиротами).
     */
    suspend fun renamePhotoPath(documentId: Long, oldPath: String, newPath: String) {
        val fresh = repository.getById(documentId).first() ?: return
        val updated = fresh.copy(
            photoPaths = fresh.photoPaths.map { if (it == oldPath) newPath else it },
        )
        repository.update(updated)
        photoStorage.deletePhotos(listOf(oldPath))
    }
}
