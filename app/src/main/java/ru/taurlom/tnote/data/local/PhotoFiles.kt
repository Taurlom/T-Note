package ru.taurlom.tnote.data.local

import android.content.Context
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.domain.repository.PhotoCopyException
import java.io.File
import java.io.IOException
import java.util.UUID

internal suspend fun Context.copyPhotos(uris: List<String>, directory: String, prefix: String): List<String> {
    if (uris.isEmpty()) return emptyList()
    val copied = mutableListOf<File>()
    try {
        return withContext(Dispatchers.IO) {
            val dir = File(filesDir, directory).apply { mkdirs() }
            uris.map { uri ->
                ensureActive()
                val file = File(dir, "${prefix}_${UUID.randomUUID()}.jpg")
                copied += file
                try {
                    val input = contentResolver.openInputStream(uri.toUri()) ?: throw PhotoCopyException()
                    val bytes = input.use { src -> file.outputStream().use { dst -> src.copyTo(dst) } }
                    if (bytes == 0L) throw PhotoCopyException()
                } catch (e: IOException) {
                    throw PhotoCopyException(e)
                } catch (e: SecurityException) {
                    throw PhotoCopyException(e)
                }
                "$directory/${file.name}"
            }
        }
    } catch (e: Exception) {
        // В том числе при отмене во время возврата с Dispatchers.IO.
        withContext(Dispatchers.IO + NonCancellable) {
            copied.forEach { it.delete() }
        }
        throw e
    }
}
