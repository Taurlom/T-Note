package ru.taurlom.tnote.data.local

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.taurlom.tnote.data.repository.DocumentRepositoryImpl
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.model.DocumentAttachment
import ru.taurlom.tnote.domain.repository.DocumentFileException
import ru.taurlom.tnote.domain.repository.withSavedFiles
import ru.taurlom.tnote.domain.usecase.document.AddDocumentUseCase
import ru.taurlom.tnote.domain.usecase.document.DeleteDocumentUseCase
import ru.taurlom.tnote.domain.usecase.document.UpdateDocumentUseCase
import java.io.File
import java.io.RandomAccessFile
import java.time.Clock

@RunWith(RobolectricTestRunner::class)
class DocumentFilePersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val repository = DocumentRepositoryImpl(database.documentDao())
    private val storage = DocumentFileSaver(context)
    private val photos = DocumentPhotoSaver(context)
    private val add = AddDocumentUseCase(repository, photos, Clock.systemUTC(), storage)
    private val update = UpdateDocumentUseCase(repository, photos, storage)

    @After
    fun close() {
        database.close()
        File(context.filesDir, DocumentFileSaver.FILES_DIR).deleteRecursively()
    }

    @Test
    fun `copies survive deletion of original and photo updates preserve attachments`() = runBlocking {
        val source = source("contract.pdf", "%PDF-1.4 test")
        val id = add(Document(title = "Policy", createdAt = 0), fileUris = listOf(Uri.fromFile(source).toString()))
        val saved = repository.getById(id).first()!!
        val file = saved.attachments.single()
        source.delete()
        assertEquals("%PDF-1.4 test", File(context.filesDir, file.relativePath).readText())
        assertEquals(13L, file.sizeBytes)
        update(saved.copy(title = "Updated"))
        assertEquals(file, repository.getById(id).first()!!.attachments.single())
        DeleteDocumentUseCase(repository, photos, storage)(saved)
        assertNull(repository.getById(id).first())
        assertFalse(File(context.filesDir, file.relativePath).exists())
    }

    @Test
    fun `second unavailable source rolls back all copies and leaves database unchanged`() = runBlocking {
        val source = source("contract.txt", "contract")
        val failure = runCatching {
            add(
                Document(title = "Draft", createdAt = 0),
                fileUris = listOf(Uri.fromFile(source).toString(), Uri.fromFile(File(context.cacheDir, "absent.txt")).toString()),
            )
        }.exceptionOrNull()
        assertTrue(failure is DocumentFileException.CopyFailed)
        assertTrue(repository.getAll().first().isEmpty())
        assertTrue(File(context.filesDir, DocumentFileSaver.FILES_DIR).listFiles().isNullOrEmpty())
    }

    @Test
    fun `unknown size is enforced during streaming and partial file is removed`() = runBlocking {
        val source = source("large.bin", "")
        RandomAccessFile(source, "rw").use { it.setLength(DocumentAttachment.MAX_BYTES + 1) }
        val failure = runCatching { storage.save(listOf(Uri.fromFile(source).toString())) }.exceptionOrNull()
        assertTrue(failure is DocumentFileException.TooLarge)
        assertTrue(File(context.filesDir, DocumentFileSaver.FILES_DIR).listFiles().isNullOrEmpty())
    }

    @Test
    fun `duplicate names have separate files and removing one preserves the other`() = runBlocking {
        val uri = Uri.fromFile(source("same.txt", "bytes")).toString()
        val id = add(Document(title = "Files", createdAt = 0), fileUris = listOf(uri, uri))
        val files = repository.getById(id).first()!!.attachments
        assertEquals(2, files.map { it.relativePath }.toSet().size)
        update.removeAttachment(id, files.first().id)
        assertEquals(listOf(files.last()), repository.getById(id).first()!!.attachments)
        assertFalse(File(context.filesDir, files.first().relativePath).exists())
        assertTrue(File(context.filesDir, files.last().relativePath).exists())
    }

    @Test
    fun `database failure cleans copies and count limit rejects excess files`() = runBlocking {
        val uri = Uri.fromFile(source("test.txt", "bytes")).toString()
        runCatching { storage.withSavedFiles(listOf(uri)) { error("database unavailable") } }
        assertTrue(File(context.filesDir, DocumentFileSaver.FILES_DIR).listFiles().isNullOrEmpty())
        assertTrue(runCatching { storage.save(List(21) { uri }) }.exceptionOrNull() is DocumentFileException.TooMany)
        assertNull(DocumentFileSaver.resolve(context, "document_files/../datastore/settings"))
    }

    private fun source(name: String, text: String): File = File(context.cacheDir, name).apply { writeText(text) }
}
