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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.taurlom.tnote.data.repository.DocumentRepositoryImpl
import ru.taurlom.tnote.data.repository.NoteRepositoryImpl
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.model.Note
import ru.taurlom.tnote.domain.repository.PhotoCopyException
import ru.taurlom.tnote.domain.usecase.document.AddDocumentUseCase
import ru.taurlom.tnote.domain.usecase.note.AddNoteUseCase
import java.io.File
import java.time.Clock

@RunWith(RobolectricTestRunner::class)
class AttachmentPersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val notes = NoteRepositoryImpl(database.noteDao())
    private val documents = DocumentRepositoryImpl(database.documentDao())

    @After
    fun close() = database.close()

    @Test
    fun `unavailable second attachment keeps note unsaved and removes first file`() = runBlocking {
        val ok = readableUri()
        val missing = missingUri()
        val save = AddNoteUseCase(notes, NotePhotoSaver(context), Clock.systemUTC())
        val draft = Note(title = "Draft", content = "![]($ok)\n![]($missing)", createdAt = 0)

        val failure = runCatching { save(draft, listOf(ok, missing)) }.exceptionOrNull()
        assertTrue(failure is PhotoCopyException)
        assertTrue(notes.getAll().first().isEmpty())
        assertTrue(File(context.filesDir, NotePhotoSaver.PHOTOS_DIR).listFiles().isNullOrEmpty())

        save(draft.copy(content = "![]($ok)"), listOf(ok))
        val saved = notes.getAll().first().single()
        val path = saved.photoPaths.single()
        assertEquals("![]($path)", saved.content)
        assertTrue(File(context.filesDir, path).isFile)
    }

    @Test
    fun `unavailable attachment does not create a partially saved document`() = runBlocking {
        val save = AddDocumentUseCase(documents, DocumentPhotoSaver(context), Clock.systemUTC(), DocumentFileSaver(context))
        val draft = Document(title = "Draft", createdAt = 0)
        val failure = runCatching { save(draft, listOf(readableUri(), missingUri())) }.exceptionOrNull()
        assertTrue(failure is PhotoCopyException)
        assertTrue(documents.getAll().first().isEmpty())
        assertTrue(File(context.filesDir, DocumentPhotoSaver.PHOTOS_DIR).listFiles().isNullOrEmpty())
    }

    @Test
    fun `reordering stale items preserves fresh titles and content`() = runBlocking {
        val note = Note(id = notes.insert(Note(title = "Before", createdAt = 1)), title = "Before", createdAt = 1)
        val document = Document(id = documents.insert(Document(title = "Before", createdAt = 1)), title = "Before", createdAt = 1)
        notes.update(note.copy(title = "After", content = "Fresh note"))
        documents.update(document.copy(title = "After", description = "Fresh description"))

        notes.updatePositions(listOf(note.copy(position = 3)))
        documents.updatePositions(listOf(document.copy(position = 4)))

        val freshNote = notes.getByIdOnce(note.id)!!
        val freshDocument = documents.getById(document.id).first()!!
        assertEquals(note.copy(title = "After", content = "Fresh note", position = 3), freshNote)
        assertEquals(document.copy(title = "After", description = "Fresh description", position = 4), freshDocument)
    }

    private fun readableUri(): String {
        val photo = File.createTempFile("photo", ".jpg", context.cacheDir).apply { writeText("image bytes") }
        return Uri.fromFile(photo).toString()
    }

    private fun missingUri(): String {
        val file = File(context.cacheDir, "nonexistent.jpg")
        assertFalse(file.exists())
        return Uri.fromFile(file).toString()
    }
}
