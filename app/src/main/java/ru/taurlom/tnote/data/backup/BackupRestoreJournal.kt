package ru.taurlom.tnote.data.backup

import android.content.Context
import android.util.Log
import org.json.JSONObject
import ru.taurlom.tnote.data.local.AppDatabase
import ru.taurlom.tnote.data.local.DocumentFileSaver
import ru.taurlom.tnote.data.local.DocumentPhotoSaver
import ru.taurlom.tnote.data.local.NotePhotoSaver
import ru.taurlom.tnote.data.local.useDatabase
import ru.taurlom.tnote.domain.model.AppFont
import ru.taurlom.tnote.domain.model.ThemeKind
import ru.taurlom.tnote.domain.repository.SettingsRepository
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Все переименования выполняются до открытия Room. Журнал остаётся после гибели процесса. */
internal class BackupRestoreJournal(private val context: Context) {
    enum class Result { NONE, INSTALLED, ROLLED_BACK }

    private val root = File(context.filesDir, "backup_restore")
    private val discardedPrefix = "backup_restore_discarded-"
    private val ready = File(root, "ready.json")
    private val installing = File(root, "installing.json")
    private val committed = File(root, "committed")
    internal val staged = File(root, "new")
    private val originals = File(root, "old")
    private val database = context.getDatabasePath(AppDatabase.DB_NAME)
    private val targets = listOf(
        database,
        File(context.filesDir, DocumentPhotoSaver.PHOTOS_DIR),
        File(context.filesDir, NotePhotoSaver.PHOTOS_DIR),
        // Живой WAL относится к старой базе и тоже должен участвовать в откате.
        File(database.path + "-wal"),
        File(database.path + "-shm"),
        File(database.path + "-journal"),
        // Append only: existing journals encode the previous target indices as a bit mask.
        File(context.filesDir, DocumentFileSaver.FILES_DIR),
    )

    /** Подготовка не затрагивает живые файлы, даже если процесс остановится. */
    fun prepare() {
        check(!ready.exists()) { "A backup restore is already pending" }
        check(root.deleteRecursively() && staged.mkdirs()) { "Cannot stage the backup" }
    }

    fun ready(manifest: JSONObject) {
        manifest.put("restoreId", UUID.randomUUID().toString())
        write(ready, manifest.toString())
    }

    fun discardPreparation() {
        if (!ready.exists()) root.deleteRecursively()
    }

    fun cleanDiscarded() {
        context.cacheDir.listFiles()?.filter { it.name.startsWith(discardedPrefix) }?.forEach { it.deleteRecursively() }
    }

    fun cancelPending() {
        if (!ready.isFile || installing.isFile) return
        retireJournal()
        cleanDiscarded()
    }

    fun applyOnStartup(): Result {
        if (!ready.isFile) return Result.NONE
        if (committed.isFile) return Result.INSTALLED
        if (installing.isFile) {
            // Процесс завершился между переименованиями. Откат можно повторять.
            rollback(JSONObject(installing.readText()).getInt("present"))
            return Result.ROLLED_BACK
        }

        val dbDir = checkNotNull(database.parentFile)
        var present = 0
        targets.forEachIndexed { index, target ->
            if (target.exists()) present = present or (1 shl index)
        }
        try {
            check(dbDir.isDirectory || dbDir.mkdirs())
            check(originals.isDirectory || originals.mkdirs())
            write(installing, JSONObject().put("present", present).toString())
            targets.forEach { target ->
                if (target.exists()) rename(target, File(originals, target.name))
            }
            targets.take(3).forEach { target -> rename(File(staged, target.name), target) }
            val filesTarget = targets.last()
            val stagedFiles = File(staged, filesTarget.name)
            if (!stagedFiles.exists()) check(stagedFiles.mkdirs())
            rename(stagedFiles, filesTarget)
            // В том числе если с подготовки копии приложение успело обновиться.
            AppDatabase.builder(context).build().useDatabase { it.openHelper.readableDatabase }
            write(committed, "")
        } catch (e: Exception) {
            if (installing.isFile) rollback(present) else retireJournal()
            Log.e(TAG, "Backup installation failed; previous files restored", e)
            return Result.ROLLED_BACK
        }
        return Result.INSTALLED
    }

    suspend fun finishCommitted(settings: SettingsRepository) {
        if (!committed.isFile) return
        val meta = JSONObject(ready.readText())
        settings.applyBackupAppearance(
            restoreId = meta.getString("restoreId"),
            theme = ThemeKind.fromName(meta.optString("theme")),
            font = AppFont.fromName(meta.optString("font")),
            sections = meta.optJSONArray("visibleSections")?.let { array ->
                List(array.length()) { array.optString(it) }.distinct()
            },
        )
        retireJournal()
        cleanDiscarded()
    }

    private fun rollback(present: Int) {
        targets.forEachIndexed { index, target ->
            val old = File(originals, target.name)
            if (old.exists()) {
                // Новые каталоги могут быть большими: уносим их переименованием,
                // не удаляем тысячи файлов на главном потоке при запуске.
                val discarded = File(root, "discarded-$index")
                if (target.exists()) rename(target, discarded)
                rename(old, target)
            } else if (present and (1 shl index) == 0 && target.exists()) {
                rename(target, File(root, "discarded-$index"))
            }
        }
        retireJournal()
    }

    private fun retireJournal() {
        // Убираем весь журнал атомарно; содержимое можно удалить в фоне.
        rename(root, File(context.cacheDir, "$discardedPrefix${UUID.randomUUID()}"))
    }

    private fun write(marker: File, value: String) {
        val temp = File(root, "${marker.name}.tmp")
        FileOutputStream(temp).use { out ->
            out.write(value.toByteArray())
            out.fd.sync()
        }
        rename(temp, marker)
    }

    private fun rename(source: File, destination: File) {
        check(!destination.exists() && source.renameTo(destination)) { "Cannot move ${source.name} to ${destination.name}" }
    }

    private companion object {
        const val TAG = "BackupRestore"
    }
}
