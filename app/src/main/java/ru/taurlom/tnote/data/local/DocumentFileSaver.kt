package ru.taurlom.tnote.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.domain.model.DocumentAttachment
import ru.taurlom.tnote.domain.repository.DocumentFileException
import ru.taurlom.tnote.domain.repository.DocumentFileStorage
import java.io.File
import java.util.UUID
import javax.inject.Inject

class DocumentFileSaver @Inject constructor(@ApplicationContext private val context: Context) : DocumentFileStorage {
    override suspend fun save(sources: List<String>): List<DocumentAttachment> = withContext(Dispatchers.IO) {
        if (sources.size > DocumentAttachment.MAX_FILES) throw DocumentFileException.TooMany
        val created = mutableListOf<File>()
        try {
            val directory = File(context.filesDir, FILES_DIR)
            check(directory.isDirectory || directory.mkdirs())
            sources.map { source ->
                ensureActive()
                val uri = Uri.parse(source)
                val resolver = context.contentResolver
                var name = uri.lastPathSegment ?: "attachment"
                var declaredSize: Long? = null
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
                    }
                }
                name = name.replace(Regex("[\\p{Cntrl}/\\\\]"), "_").take(240).ifBlank { "attachment" }
                if ((declaredSize ?: 0L) > DocumentAttachment.MAX_BYTES) throw DocumentFileException.TooLarge
                val extension = name.substringAfterLast('.', "").lowercase().takeIf { it.matches(Regex("[a-z0-9]{1,12}")) }
                val mime = resolver.getType(uri)?.takeIf { it != "application/octet-stream" }
                    ?: extension?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                    ?: "application/octet-stream"
                val id = UUID.randomUUID().toString()
                val target = File(directory, id + (extension?.let { ".$it" } ?: ""))
                created += target
                var bytes = 0L
                checkNotNull(resolver.openInputStream(uri)).use { input ->
                    target.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            bytes += read
                            if (bytes > DocumentAttachment.MAX_BYTES) throw DocumentFileException.TooLarge
                            output.write(buffer, 0, read)
                        }
                    }
                }
                DocumentAttachment(id, "$FILES_DIR/${target.name}", name, mime, bytes)
            }
        } catch (e: Exception) {
            created.forEach { it.delete() }
            when (e) {
                is CancellationException -> throw e
                is DocumentFileException -> throw e
                else -> throw DocumentFileException.CopyFailed(e)
            }
        }
    }

    override suspend fun delete(paths: List<String>) = withContext(Dispatchers.IO) {
        paths.forEach { path -> resolve(context, path)?.let { file -> check(!file.exists() || file.delete()) } }
    }

    companion object {
        const val FILES_DIR = "document_files"

        fun resolve(context: Context, path: String): File? {
            val root = File(context.filesDir, FILES_DIR).canonicalFile
            val file = File(context.filesDir, path).canonicalFile
            return file.takeIf { it.parentFile == root }
        }
    }
}
