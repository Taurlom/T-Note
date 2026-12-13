package ru.taurlom.tnote.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.domain.repository.PhotoStorage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Копирование выбранных фото документов в filesDir/document_photos.
 *
 * Публичные методы — suspend и на [Dispatchers.IO]: копирование нескольких
 * тяжёлых JPEG блокировало главный поток (подтормаживания и ANR при
 * сохранении документа с фото).
 *
 * Content-URI принимаются строками: domain-слой (интерфейс [PhotoStorage])
 * не зависит от android.net.Uri.
 */
@Singleton
class DocumentPhotoSaver @Inject constructor(@ApplicationContext private val context: Context) : PhotoStorage {

    override suspend fun savePhotos(contentUris: List<String>): List<String> = context.copyPhotos(contentUris, PHOTOS_DIR, "document")

    override suspend fun deletePhotos(relativePaths: List<String>) = withContext(Dispatchers.IO) {
        // Пути — из БД, а она может прийти из чужого бэкапа: удаляем
        // только внутри filesDir (см. FilesDirGuard).
        relativePaths.forEach { context.deleteFileInsideFilesDir(it) }
    }

    companion object {
        const val PHOTOS_DIR = "document_photos"
    }
}
