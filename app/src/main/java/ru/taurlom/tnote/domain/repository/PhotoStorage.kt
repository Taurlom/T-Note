package ru.taurlom.tnote.domain.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Хранилище фотографий вложений (документов, заметок) во внутренней памяти.
 *
 * Живёт на границе domain: use-case'ы работают с ним, не зная о data-слое;
 * реализации — в data ([...data.local.DocumentPhotoSaver] /
 * [...data.local.NotePhotoSaver]), привязка через Hilt-квалификаторы
 * (директории у документов и заметок разные).
 *
 * Content-URI передаются строками, чтобы domain не зависел от android.net.Uri
 * и оставался тестируемым на JVM.
 */
interface PhotoStorage {

    /**
     * Копирует фото по content-URI во внутреннее хранилище; возвращает
     * по одному пути на URI, в том же порядке. При сбое убирает уже
     * скопированные файлы и бросает [PhotoCopyException].
     */
    suspend fun savePhotos(contentUris: List<String>): List<String>

    /** Удаляет файлы по относительным путям; отсутствующие игнорируются. */
    suspend fun deletePhotos(relativePaths: List<String>)
}

class PhotoCopyException(cause: Throwable? = null) : Exception("Unable to copy a photo attachment", cause)

/** На отказ записи в базу новые файлы тоже не оставляем на диске. */
internal suspend fun <T> PhotoStorage.withSavedPhotos(uris: List<String>, write: suspend (List<String>) -> T): T {
    val paths = savePhotos(uris)
    return try {
        write(paths)
    } catch (e: CancellationException) {
        // Room мог уже зафиксировать запись. Не удаляем потенциально нужные файлы.
        throw e
    } catch (e: Exception) {
        withContext(NonCancellable) {
            runCatching { deletePhotos(paths) }.exceptionOrNull()?.let(e::addSuppressed)
        }
        throw e
    }
}
