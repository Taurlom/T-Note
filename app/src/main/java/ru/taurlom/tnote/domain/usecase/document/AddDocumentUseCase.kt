package ru.taurlom.tnote.domain.usecase.document

import ru.taurlom.tnote.di.DocumentPhotos
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.model.DocumentAttachment
import ru.taurlom.tnote.domain.repository.DocumentFileException
import ru.taurlom.tnote.domain.repository.DocumentFileStorage
import ru.taurlom.tnote.domain.repository.DocumentRepository
import ru.taurlom.tnote.domain.repository.PhotoStorage
import ru.taurlom.tnote.domain.repository.withSavedFiles
import ru.taurlom.tnote.domain.repository.withSavedPhotos
import java.time.Clock
import javax.inject.Inject

class AddDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
    @DocumentPhotos private val photoStorage: PhotoStorage,
    private val clock: Clock,
    private val fileStorage: DocumentFileStorage,
) {
    /**
     * Позиция — из базы (max + 1), а не из снапшота UI; файлы фото ложатся
     * до записи: база ссылается только на существующее.
     */
    suspend operator fun invoke(document: Document, photoUris: List<String> = emptyList(), fileUris: List<String> = emptyList()): Long {
        if (document.attachments.size + fileUris.size > DocumentAttachment.MAX_FILES) throw DocumentFileException.TooMany
        return fileStorage.withSavedFiles(fileUris) { files ->
            photoStorage.withSavedPhotos(photoUris) { savedPaths ->
                repository.insert(
                    document.copy(
                        createdAt = clock.millis(),
                        position = repository.getMaxPosition() + 1,
                        photoPaths = document.photoPaths + savedPaths,
                        attachments = document.attachments + files,
                    ),
                )
            }
        }
    }
}
