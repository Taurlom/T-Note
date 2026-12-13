package ru.taurlom.tnote.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.taurlom.tnote.data.local.AppDatabase
import ru.taurlom.tnote.data.local.AppDatabaseMigration
import ru.taurlom.tnote.data.local.DocumentFileSaver
import ru.taurlom.tnote.data.local.DocumentPhotoSaver
import ru.taurlom.tnote.data.local.NotePhotoSaver
import ru.taurlom.tnote.data.local.useDatabase
import ru.taurlom.tnote.domain.repository.BackupDescription
import ru.taurlom.tnote.domain.repository.BackupImportException
import ru.taurlom.tnote.domain.repository.BackupRepository
import ru.taurlom.tnote.domain.repository.BackupSummary
import ru.taurlom.tnote.domain.repository.DocumentRepository
import ru.taurlom.tnote.domain.repository.NoteRepository
import ru.taurlom.tnote.domain.repository.SettingsRepository
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Резервная копия всего пользовательского одним zip-архивом:
 *
 * ```
 * manifest.json              — формат, версия приложения, тема, шрифт,
 *                              разделы нижней панели, счётчик фото
 *                              и список отсутствовавших файлов
 * database/time_manager.db   — файл Room (WAL предварительно сливается в него)
 * document_photos/…          — фотографии документов (filesDir/document_photos)
 * note_photos/…              — фотографии заметок (filesDir/note_photos)
 * ```
 *
 * Надёжность — пять правил:
 * 1. Распаковка только в cacheDir и с потолками на объём и число
 *    записей: zip-бомба не может занять диск гигабайтами.
 * 2. Копия проверяется целиком ДО касания живых данных: формат,
 *    SQLite-заголовок, версия схемы и целостность страниц
 *    (PRAGMA integrity_check): валидные первые 100 байт ещё не
 *    означают читаемость остального файла. Копия от более новой
 *    версии приложения отклоняется здесь, а не роняет Room при
 *    первом же открытии — когда старые данные уже потеряны.
 * 3. Room проверяет и мигрирует временную базу. Журнальная подмена
 *    происходит на следующем запуске до открытия живой базы.
 * 4. Неудавшийся экспорт удаляет недописанный файл: обрезок архива
 *    не должен выглядеть со стороны годной копией.
 * 5. Экспорт копирует файл базы под «замком писателя» (BEGIN
 *    IMMEDIATE): ни DAO-запись, ни авто-checkpoint SQLite не может
 *    переписать файл на середине стрима — копия не бывает «рваной».
 *
 * Подписки отвязываются в копии до установки. Пароли из AndroidKeyStore
 * не входят в архив, а рабочие подписки не затрагиваются при отказе.
 */
@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val settingsRepository: SettingsRepository,
    private val documentRepository: DocumentRepository,
    private val noteRepository: NoteRepository,
) : BackupRepository {

    /**
     * Экспорт и импорт не должны идти параллельно: оба работают с одними
     * и теми же файлами (база, каталоги фото, tempDir). UI уже страхует
     * флагом isBusy, но повторный вызов возможен и помимо UI — data-слой
     * обязан держать взаимное исключение сам.
     */
    private val ioMutex = Mutex()

    override suspend fun exportBackup(target: Uri): BackupSummary = ioMutex.withLock {
        exportBackupInternal(target)
    }

    private suspend fun exportBackupInternal(target: Uri): BackupSummary = withContext(Dispatchers.IO) {
        checkpointWal()

        // Самопроверка: каждый путь фото (документов и заметок) из базы
        // должен существовать на диске. Несуществующие в копию не попадут —
        // пользователь узнает об этом сразу (тост), а не после восстановления.
        val referenced = documentRepository.getAll().first().flatMap { it.photoPaths + it.attachments.map { file -> file.relativePath } } +
            noteRepository.getAll().first().flatMap { it.photoPaths }
        val missing = referenced.filterNot { File(context.filesDir, it).exists() }
        val photoFiles = photosDir().walkTopDown().filter { it.isFile }.toList()
        val notePhotoFiles = notePhotosDir().walkTopDown().filter { it.isFile }.toList()
        val documentFiles = File(context.filesDir, FILES_DIR).walkTopDown().filter { it.isFile }.toList()
        // Сироты: файлы есть, ссылок нет — наследие старых гонок записи.
        val orphans =
            countOrphans(photoFiles, photosDir(), PHOTOS_DIR, referenced) +
                countOrphans(notePhotoFiles, notePhotosDir(), NOTE_PHOTOS_DIR, referenced) +
                countOrphans(documentFiles, File(context.filesDir, FILES_DIR), FILES_DIR, referenced)

        val stream = context.contentResolver.openOutputStream(target, "wt")
            ?: throw IllegalStateException("Не удалось открыть файл для записи")
        try {
            stream.use { output ->
                ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                    zip.writeJson(
                        MANIFEST_ENTRY,
                        manifestJson(photoFiles.size, notePhotoFiles.size, missing, orphans).put("files", documentFiles.size),
                    )

                    val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
                    if (dbFile.exists()) {
                        // Файл базы стримится под «замком писателя»:
                        // иначе авто-checkpoint SQLite мог бы переписать
                        // его посреди копирования — копия получилась бы
                        // «рваной», хотя заголовок остался бы валидным.
                        withWriterLock {
                            zip.writeFile("$DATABASE_DIR/${dbFile.name}", dbFile)
                        }
                    }

                    photoFiles.forEach { file ->
                        val relative = file.relativeTo(photosDir()).path
                        zip.writeFile("$PHOTOS_DIR/$relative", file)
                    }
                    notePhotoFiles.forEach { file ->
                        val relative = file.relativeTo(notePhotosDir()).path
                        zip.writeFile("$NOTE_PHOTOS_DIR/$relative", file)
                    }
                    documentFiles.forEach { file -> zip.writeFile("$FILES_DIR/${file.name}", file) }
                }
            }
        } catch (t: Throwable) {
            // Обрезанный на середине архив остаётся в файловой системе
            // (файл выбран через «Сохранить как…») и со стороны выглядит
            // годной копией. Убираем недописанное, ошибку пробрасываем;
            // удаление — лучшее усилие: если SAF откажет, файл останется,
            // но о себе он уже не скажет ничего.
            // Классическая перегрузка с тремя аргументами: доступна
            // с API 1. Двухаргументная delete(Uri, Bundle) существует
            // только с API 30 — на Android 10 и ниже вызов падал
            // NoSuchMethodError (глотался runCatching), и обрезок
            // архива оставался на диске, выглядя годной копией.
            runCatching { context.contentResolver.delete(target, null, null) }
            throw t
        }
        BackupSummary(
            photos = photoFiles.size + notePhotoFiles.size,
            missingPhotos = missing,
            files = documentFiles.size,
        )
    }

    override suspend fun describeBackup(source: Uri): BackupDescription? = withContext(Dispatchers.IO) {
        // null («не копия») — только когда манифеста нет или он не
        // разбирается. Отказ чтения — честная ошибка: сказать «не копия»
        // про недоступный файл значило бы ввести пользователя в
        // заблуждение.
        val manifest = try {
            readManifest(source)
        } catch (e: JSONException) {
            null
        }
        manifest?.let { meta ->
            BackupDescription(
                createdAt = meta.optLong("createdAt"),
                appVersion = meta.optString("appVersionName"),
                photos = meta.optInt("photos"),
                missingPhotos = meta.optJSONArray("missingPhotos")?.length() ?: 0,
                files = meta.optInt("files"),
            )
        }
    }

    override suspend fun importBackup(source: Uri): BackupSummary = ioMutex.withLock {
        importBackupInternal(source)
    }

    override suspend fun cancelPendingRestore() = ioMutex.withLock {
        withContext(Dispatchers.IO) { BackupRestoreJournal(context).cancelPending() }
    }

    private suspend fun importBackupInternal(source: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val restore = BackupRestoreJournal(context)
        restore.prepare()
        val tempDir = restore.staged
        val photosOut = File(tempDir, PHOTOS_DIR)
        val notePhotosOut = File(tempDir, NOTE_PHOTOS_DIR)
        val filesOut = File(tempDir, FILES_DIR)
        val dbOut = File(tempDir, AppDatabase.DB_NAME)
        var manifest: JSONObject? = null
        var restoredPhotos = 0
        var restoredFiles = 0

        try {
            check(photosOut.mkdirs() && notePhotosOut.mkdirs() && filesOut.mkdirs()) { "Cannot stage backup attachments" }
            val input = context.contentResolver.openInputStream(source)
                ?: throw IllegalStateException("Не удалось открыть файл копии")
            input.use { stream ->
                ZipInputStream(BufferedInputStream(stream)).use { zip ->
                    var unpackedBytes = 0L
                    var entries = 0

                    /**
                     * Копия текущей entry в [out] с предохранителями:
                     * потолок [limit] на запись (база и фото не бывают
                     * настолько большими) и на архив целиком. Размеры в
                     * ZIP-заголовках необязательны и лгут — счёт ведётся
                     * по факту распаковки, отказ сразу, не распаковывая
                     * остальное.
                     */
                    fun copyEntry(out: OutputStream, limit: Long = MAX_ENTRY_BYTES) {
                        val buffer = ByteArray(IO_BUFFER_BYTES)
                        var entryBytes = 0L
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            entryBytes += read
                            unpackedBytes += read
                            if (entryBytes > limit ||
                                unpackedBytes > MAX_TOTAL_BYTES
                            ) {
                                throw BackupImportException.TooLarge
                            }
                            out.write(buffer, 0, read)
                        }
                    }

                    while (true) {
                        val entry = zip.nextEntry ?: break
                        // Миллион пустых файлов — тоже бомба.
                        if (++entries > MAX_ENTRIES) {
                            throw BackupImportException.TooLarge
                        }
                        // Имена берём из недоверенного архива — не даём выйти
                        // за пределы временного каталога (zip slip).
                        val name = entry.name.trimStart('/')
                        when {
                            entry.isDirectory -> Unit

                            name == MANIFEST_ENTRY -> {
                                // Манифест мал, но и его читаем с потолком:
                                // архив не доверяем, а readBytes() позволил
                                // бы распаковать гигабайт «в память».
                                val bytes = ByteArrayOutputStream()
                                copyEntry(bytes, MAX_MANIFEST_BYTES)
                                manifest = runCatching {
                                    JSONObject(bytes.toByteArray().decodeToString())
                                }.getOrNull()
                            }

                            name.startsWith("$DATABASE_DIR/") &&
                                File(name).name == AppDatabase.DB_NAME ->
                                // Стриминг на диск, без readBytes(): база
                                // не обязана влезать в память процесса.
                                dbOut.outputStream().buffered().use { copyEntry(it) }

                            name.startsWith("$FILES_DIR/") -> {
                                val filename = name.removePrefix("$FILES_DIR/")
                                if (filename.isBlank() || filename == "." || filename == ".." || '/' in filename || '\\' in filename) {
                                    throw BackupImportException.NotABackup
                                }
                                File(filesOut, filename).outputStream().buffered().use { copyEntry(it) }
                                restoredFiles++
                            }

                            name.startsWith("$PHOTOS_DIR/") &&
                                File(name).name.isNotEmpty() -> {
                                // Фото хранятся плоско; вложенность на всякий
                                // случай схлопываем в имя файла.
                                val file = File(
                                    photosOut,
                                    name.substringAfter("$PHOTOS_DIR/").replace('/', '_'),
                                )
                                file.outputStream().buffered().use { copyEntry(it) }
                                restoredPhotos++
                            }

                            name.startsWith("$NOTE_PHOTOS_DIR/") &&
                                File(name).name.isNotEmpty() -> {
                                val file = File(
                                    notePhotosOut,
                                    name.substringAfter("$NOTE_PHOTOS_DIR/").replace('/', '_'),
                                )
                                file.outputStream().buffered().use { copyEntry(it) }
                                restoredPhotos++
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }

            // ---- Проверки ДО подмены: отказывать, пока живые данные целы.
            val meta = manifest ?: throw BackupImportException.NotABackup
            if (meta.optInt("formatVersion") != BACKUP_FORMAT_VERSION) {
                throw BackupImportException.UnsupportedFormat(meta.optInt("formatVersion"))
            }
            if (!dbOut.exists() || dbOut.length() == 0L) {
                throw BackupImportException.NoDatabase
            }
            val currentSchema = AppDatabase.SCHEMA_VERSION
            val backupSchema = SQLiteHeader.fileVersion(dbOut)
            when {
                backupSchema == null || backupSchema == 0 ->
                    // Room никогда не пишет user_version = 0: файл битый
                    // или базой T-Note не является.
                    throw BackupImportException.InvalidDatabase()

                backupSchema > currentSchema ->
                    throw BackupImportException.NewerSchema(backupSchema, currentSchema)

                backupSchema < AppDatabaseMigration.MIN_SUPPORTED_VERSION ->
                    // Цепочка миграций начинается с этой версии: более
                    // старую базу поднять нечем (destructive fallback
                    // отсутствует намеренно).
                    throw BackupImportException.UnsupportedSchema(
                        backupSchema,
                        AppDatabaseMigration.MIN_SUPPORTED_VERSION,
                    )
            }

            // Целостность копии: валидный заголовок — это лишь первые
            // 100 байт; глубже файл может быть обрезан или испорчен.
            // Прогоняем штатную проверку самого SQLite по КОПИИ, пока
            // живые данные нетронуты.
            if (!isIntactDatabase(dbOut)) {
                throw BackupImportException.InvalidDatabase()
            }

            val missing = validateRoomBackup(dbOut, tempDir)
            ensureActive()
            restore.ready(meta)
            BackupSummary(photos = restoredPhotos, missingPhotos = missing, files = restoredFiles)
        } finally {
            restore.discardPreparation()
        }
    }

    private suspend fun validateRoomBackup(file: File, attachments: File): List<String> {
        // Room на текущей версии может проверить только identity hash. Без служебной
        // таблицы он сверяет реальную схему; после миграции сверка и так обязательна.
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
                it.execSQL("DROP TABLE IF EXISTS room_master_table")
            }
            return AppDatabase.builder(context, file.absolutePath)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build().useDatabase { staged ->
                    val sql = staged.openHelper.writableDatabase
                    val missing = linkedSetOf<String>()
                    listOf(PHOTOS_DIR, NOTE_PHOTOS_DIR).forEach { directory ->
                        sql.query("SELECT DISTINCT photoPath FROM $directory").use { rows ->
                            while (rows.moveToNext()) {
                                val path = rows.getString(0)
                                val name = path.removePrefix("$directory/")
                                val plainName = name.isNotBlank() && name != "." && name != ".." && '/' !in name && '\\' !in name
                                val local = name != path && plainName
                                if (!local || !File(File(attachments, directory), name).isFile) missing += path
                            }
                        }
                    }
                    sql.query("SELECT relativePath FROM document_attachments").use { rows ->
                        while (rows.moveToNext()) {
                            val path = rows.getString(0)
                            val filename = path.removePrefix("$FILES_DIR/")
                            if (filename == path || filename.isBlank() || filename == "." || filename == ".." ||
                                '/' in filename || '\\' in filename || !File(filesOutDirectory(attachments), filename).isFile
                            ) {
                                missing += path
                            }
                        }
                    }
                    staged.withTransaction {
                        staged.caldavDao().getAll().forEach { account ->
                            staged.scheduledEventDao().detachFromAccount(account.id)
                            staged.calendarNoteDao().detachFromAccount(account.id)
                            staged.caldavTombstoneDao().deleteAllFor(account.id)
                            staged.caldavDao().deleteById(account.id)
                        }
                    }
                    missing.toList()
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupImportException.InvalidDatabase) {
            throw e
        } catch (e: SQLiteException) {
            throw BackupImportException.InvalidDatabase(e)
        } catch (e: IllegalStateException) {
            throw BackupImportException.InvalidDatabase(e)
        }
    }

    /** Читает только manifest.json, не распаковывая остальное. */
    private fun readManifest(source: Uri): JSONObject? {
        val input = context.contentResolver.openInputStream(source)
            ?: throw IllegalStateException("Не удалось открыть файл копии")
        input.use { stream ->
            ZipInputStream(BufferedInputStream(stream)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: return null
                    if (entry.name.trimStart('/') == MANIFEST_ENTRY) {
                        val bytes = zip.readEntryLimited(MAX_MANIFEST_BYTES)
                        // Битый JSON — «не копия», а не ошибка чтения.
                        return runCatching { JSONObject(bytes.decodeToString()) }.getOrNull()
                    }
                    zip.closeEntry()
                }
            }
        }
    }

    /**
     * Читает текущую entry целиком с потолком [limit]: манифест мал,
     * но архив не доверяем — читаем не всё, что он предлагает.
     */
    private fun ZipInputStream.readEntryLimited(limit: Long): ByteArray {
        val out = ByteArrayOutputStream(8 * 1024)
        val buffer = ByteArray(IO_BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw BackupImportException.TooLarge
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun photosDir(): File = File(context.filesDir, PHOTOS_DIR)

    private fun filesOutDirectory(root: File): File = File(root, FILES_DIR)

    private fun notePhotosDir(): File = File(context.filesDir, NOTE_PHOTOS_DIR)

    /** Файлы каталога, на которые нет ссылок в [referenced]. */
    private fun countOrphans(files: List<File>, dir: File, prefix: String, referenced: List<String>): Int = files.count { file ->
        "$prefix/${file.relativeTo(dir).path}" !in referenced
    }

    /**
     * Выполняет [block], удерживая «замок писателя» базы: BEGIN
     * IMMEDIATE берёт reserved-блокировку, и чужие транзакции записи
     * ждут её снятия (читатели в WAL-режиме не блокируются). Это
     * гарантирует, что файл базы не изменится, пока его читают
     * побайтово (экспорт). Изменений внутри транзакции нет — откат
     * при выходе безвреден и просто освобождает замок.
     */
    private fun <T> withWriterLock(block: () -> T): T {
        val db = database.openHelper.writableDatabase
        db.beginTransactionNonExclusive()
        return try {
            block()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * PRAGMA integrity_check по файлу копии: «ok» — единственный
     * приемлемый ответ; битая или обрезанная страница даёт строки
     * с описанием повреждений. Файл открывается в режиме записи
     * (это наш tempDir, мы им владеем): read-only открытие WAL-базы
     * без -shm на старых версиях SQLite (Android < 9) могло бы не
     * сработать. Живой базы проверка не касается.
     */
    private fun isIntactDatabase(file: File): Boolean {
        val sqlite = try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        } catch (e: SQLiteException) {
            return false
        }
        return try {
            sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
            }
        } catch (e: SQLiteException) {
            false
        } finally {
            sqlite.close()
        }
    }

    /**
     * Сливает WAL-журнал в основной файл базы, чтобы копия была полной.
     * Первая колонка результата — busy: журнал не удалось слить целиком
     * (параллельное чтение/запись). Без проверки копия уехала бы без свежих
     * страниц, поэтому после нескольких попыток честно падаем: неполная
     * копия хуже отказа.
     */
    private fun checkpointWal() {
        repeat(MAX_WAL_CHECKPOINT_ATTEMPTS) {
            val busy = database.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(TRUNCATE)")
                .use { cursor -> cursor.moveToFirst() && cursor.getInt(0) != 0 }
            if (!busy) return
        }
        error("WAL-checkpoint не завершился: журнал занят другим соединением")
    }

    private suspend fun manifestJson(photoCount: Int, notePhotoCount: Int, missing: List<String>, orphans: Int): JSONObject {
        val appVersion = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
        return JSONObject()
            .put("formatVersion", BACKUP_FORMAT_VERSION)
            .put("appVersionName", appVersion)
            .put("createdAt", System.currentTimeMillis())
            .put("photos", photoCount + notePhotoCount)
            .put("notePhotos", notePhotoCount)
            .put("missingPhotos", JSONArray(missing))
            .put("orphanPhotos", orphans)
            .put("theme", settingsRepository.selectedTheme.first().name)
            .put("font", settingsRepository.selectedFont.first().name)
            // Разделы нижней панели. Пустой список — легальное «значение
            // не задано» (см. SettingsRepository): восстанавливается как
            // есть и означает дефолтный порядок. Поле добавлено после
            // 1.15.0: старые приложения его игнорируют, старые копии —
            // поле без записи, при импорте не трогаем (см. importBackup).
            .put("visibleSections", JSONArray(settingsRepository.visibleSections.first()))
    }

    private fun ZipOutputStream.writeJson(name: String, json: JSONObject) {
        putNextEntry(ZipEntry(name))
        write(json.toString(2).toByteArray())
        closeEntry()
    }

    /** Время записи = время файла на устройстве: история для разборов потерь. */
    private fun ZipOutputStream.writeFile(name: String, file: File) {
        putNextEntry(
            ZipEntry(name).apply { time = file.lastModified() },
        )
        file.inputStream().buffered().use { it.copyTo(this) }
        closeEntry()
    }

    private companion object {
        const val BACKUP_FORMAT_VERSION = 1
        const val MANIFEST_ENTRY = "manifest.json"
        const val DATABASE_DIR = "database"
        const val PHOTOS_DIR = DocumentPhotoSaver.PHOTOS_DIR
        const val NOTE_PHOTOS_DIR = NotePhotoSaver.PHOTOS_DIR
        const val FILES_DIR = DocumentFileSaver.FILES_DIR

        // Потолки распаковки недоверенного архива (zip-бомба: сжатые до
        // килобайтов данные распаковываются в гигабайты). Числа щедрые —
        // под тяжёлого пользователя с сотнями фото по несколько мегабайт —
        // но конечные: бомба обязана упереться в отказ, а не в диск.
        const val MAX_MANIFEST_BYTES = 1L shl 20 // 1 МБ
        const val MAX_ENTRY_BYTES = 256L shl 20 // 256 МБ на запись
        const val MAX_TOTAL_BYTES = 2048L shl 20 // 2 ГБ на архив
        const val MAX_ENTRIES = 100_000
        const val MAX_WAL_CHECKPOINT_ATTEMPTS = 3 // попыток слить WAL, прежде чем признать журнал занятым
        const val IO_BUFFER_BYTES = 64 * 1024
    }
}
