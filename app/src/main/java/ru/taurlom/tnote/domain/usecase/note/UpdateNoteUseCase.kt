package ru.taurlom.tnote.domain.usecase.note

import ru.taurlom.tnote.di.NotePhotos
import ru.taurlom.tnote.domain.model.Note
import ru.taurlom.tnote.domain.repository.NoteRepository
import ru.taurlom.tnote.domain.repository.PhotoStorage
import javax.inject.Inject

class UpdateNoteUseCase @Inject constructor(private val repository: NoteRepository, @NotePhotos private val photoStorage: PhotoStorage) {
    /**
     * Тот же безопасный порядок, что у документов после фикса гонок:
     * новые файлы — до записи, удаление старых — только после коммита базы.
     *
     * Позиции фото — из ссылок в тексте: ссылки на content:// переписываются
     * на сохранённые пути, фото, исчезнувшее из текста, считается удалённым
     * и снимается с диска после коммита.
     *
     * Поля заголовка/текста/тегов берёт редактор, остальное (position,
     * createdAt) — свежий снапшот базы.
     */
    suspend operator fun invoke(note: Note, newPhotoUris: List<String> = emptyList()) {
        val removedPaths = photoStorage.withNotePhotos(note.content, newPhotoUris) { content, referenced ->
            val fresh = repository.getByIdOnce(note.id) ?: error("Note no longer exists")
            repository.update(fresh.copy(title = note.title, content = content, photoPaths = referenced, tags = note.tags))
            fresh.photoPaths - referenced.toSet()
        }
        photoStorage.deletePhotos(removedPaths)
    }
}
