package ru.taurlom.tnote.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.taurlom.tnote.data.local.entity.DocumentAttachmentEntity
import ru.taurlom.tnote.data.local.entity.DocumentEntity
import ru.taurlom.tnote.data.local.entity.DocumentPhotoEntity
import ru.taurlom.tnote.data.local.entity.DocumentWithPhotos

@Dao
interface DocumentDao {

    @Transaction
    @Query("SELECT * FROM documents ORDER BY position ASC, createdAt DESC")
    fun getAll(): Flow<List<DocumentWithPhotos>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM documents")
    suspend fun getMaxPosition(): Int

    @Transaction
    suspend fun updatePositions(documents: List<DocumentEntity>) {
        documents.forEach { updatePosition(it.id, it.position) }
    }

    @Query("UPDATE documents SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: Long, position: Int)

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :id")
    fun getById(id: Long): Flow<DocumentWithPhotos?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: DocumentEntity): Long

    @Update
    suspend fun update(document: DocumentEntity)

    @Delete
    suspend fun delete(document: DocumentEntity)

    @Query("DELETE FROM documents")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhotos(photos: List<DocumentPhotoEntity>)

    @Query("DELETE FROM document_photos WHERE documentId = :documentId")
    suspend fun deletePhotosByDocumentId(documentId: Long)

    @Query("DELETE FROM document_photos WHERE photoPath = :path")
    suspend fun deletePhotoByPath(path: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachments(files: List<DocumentAttachmentEntity>)

    @Query("DELETE FROM document_attachments WHERE documentId = :documentId")
    suspend fun deleteAttachmentsByDocumentId(documentId: Long)

    @Transaction
    suspend fun insertDocumentWithPhotos(
        document: DocumentEntity,
        photos: List<DocumentPhotoEntity>,
        attachments: List<DocumentAttachmentEntity> = emptyList(),
    ): Long {
        val documentId = insert(document)
        insertPhotos(
            photos.mapIndexed { index, photo ->
                photo.copy(documentId = documentId, orderIndex = index)
            },
        )
        insertAttachments(attachments.mapIndexed { index, file -> file.copy(documentId = documentId, orderIndex = index) })
        return documentId
    }

    @Transaction
    suspend fun updateDocumentWithPhotos(
        document: DocumentEntity,
        photos: List<DocumentPhotoEntity>,
        attachments: List<DocumentAttachmentEntity> = emptyList(),
    ) {
        update(document)
        deletePhotosByDocumentId(document.id)
        deleteAttachmentsByDocumentId(document.id)
        insertAttachments(attachments.mapIndexed { index, file -> file.copy(documentId = document.id, orderIndex = index) })
        insertPhotos(
            photos.mapIndexed { index, photo ->
                photo.copy(documentId = document.id, orderIndex = index)
            },
        )
    }
}
