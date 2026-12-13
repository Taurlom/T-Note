package ru.taurlom.tnote.data.mapper

import ru.taurlom.tnote.data.local.entity.DocumentAttachmentEntity
import ru.taurlom.tnote.data.local.entity.DocumentEntity
import ru.taurlom.tnote.data.local.entity.DocumentPhotoEntity
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.model.DocumentAttachment

fun DocumentEntity.toDomain(photos: List<DocumentPhotoEntity>, attachments: List<DocumentAttachmentEntity> = emptyList()): Document =
    Document(
        id = id,
        title = title,
        description = description,
        photoPaths = photos.sortedBy { it.orderIndex }.map { it.photoPath },
        createdAt = createdAt,
        position = position,
        attachments = attachments.sortedBy { it.orderIndex }.map {
            DocumentAttachment(it.id, it.relativePath, it.displayName, it.mimeType, it.sizeBytes)
        },
    )

fun Document.toEntity(): DocumentEntity = DocumentEntity(
    id = id,
    title = title,
    description = description,
    createdAt = createdAt,
    position = position,
)

fun Document.toAttachmentEntities(): List<DocumentAttachmentEntity> = attachments.mapIndexed { index, file ->
    DocumentAttachmentEntity(file.id, id, file.relativePath, file.displayName, file.mimeType, file.sizeBytes, index)
}

fun Document.toPhotoEntities(startOrderIndex: Int = 0): List<DocumentPhotoEntity> = photoPaths.mapIndexed { index, path ->
    DocumentPhotoEntity(
        documentId = id,
        photoPath = path,
        orderIndex = startOrderIndex + index,
    )
}
