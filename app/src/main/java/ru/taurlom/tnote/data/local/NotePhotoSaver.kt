package ru.taurlom.tnote.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.domain.repository.PhotoStorage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Копирование выбранных фото заметки в filesDir/note_photos.
 *
 * Отдельно от [DocumentPhotoSaver]: разные каталоги означают разную семантику
 * вложений (у документа фото — главное, у заметки — приложение), и удаление
 * раздела не должно задевать чужие файлы. Публичные методы — suspend на
 * [Dispatchers.IO] (см. комментарий в [DocumentPhotoSaver]).
 */
@Singleton
class NotePhotoSaver @Inject constructor(@ApplicationContext private val context: Context) : PhotoStorage {

    override suspend fun savePhotos(contentUris: List<String>): List<String> = context.copyPhotos(contentUris, PHOTOS_DIR, "note")

    override suspend fun deletePhotos(relativePaths: List<String>) = withContext(Dispatchers.IO) {
        // Пути — из БД, а она может прийти из чужого бэкапа: удаляем
        // только внутри filesDir (см. FilesDirGuard).
        relativePaths.forEach { context.deleteFileInsideFilesDir(it) }
    }

    companion object {
        const val PHOTOS_DIR = "note_photos"
    }
}
