package ru.taurlom.tnote.domain.usecase.document

import kotlinx.coroutines.flow.first
import ru.taurlom.tnote.di.DocumentPhotos
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.repository.DocumentFileStorage
import ru.taurlom.tnote.domain.repository.DocumentRepository
import ru.taurlom.tnote.domain.repository.PhotoStorage
import javax.inject.Inject

class DeleteDocumentUseCase @Inject constructor(
    private val repository: DocumentRepository,
    @DocumentPhotos private val photoStorage: PhotoStorage,
    private val fileStorage: DocumentFileStorage,
) {
    suspend operator fun invoke(document: Document) {
        val fresh = repository.getById(document.id).first() ?: return
        repository.delete(fresh)
        photoStorage.deletePhotos(fresh.photoPaths)
        fileStorage.delete(fresh.attachments.map { it.relativePath })
    }
}
