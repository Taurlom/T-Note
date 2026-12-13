package ru.taurlom.tnote.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import ru.taurlom.tnote.data.local.entity.CaldavAccountEntity
import ru.taurlom.tnote.data.local.entity.CaldavTombstoneEntity
import ru.taurlom.tnote.data.local.entity.CalendarNoteEntity
import ru.taurlom.tnote.data.local.entity.CategoryEntity
import ru.taurlom.tnote.data.local.entity.DocumentAttachmentEntity
import ru.taurlom.tnote.data.local.entity.DocumentEntity
import ru.taurlom.tnote.data.local.entity.DocumentPhotoEntity
import ru.taurlom.tnote.data.local.entity.NoteEntity
import ru.taurlom.tnote.data.local.entity.NotePhotoEntity
import ru.taurlom.tnote.data.local.entity.ScheduledEventEntity
import ru.taurlom.tnote.data.local.entity.TaskEntity

@Database(
    entities = [
        CategoryEntity::class,
        TaskEntity::class,
        CalendarNoteEntity::class,
        ScheduledEventEntity::class,
        CaldavAccountEntity::class,
        CaldavTombstoneEntity::class,
        DocumentEntity::class,
        DocumentPhotoEntity::class,
        DocumentAttachmentEntity::class,
        NoteEntity::class,
        NotePhotoEntity::class,
    ],
    version = AppDatabase.SCHEMA_VERSION,
    // Схемы экспортируются в app/schemas (см. ksp-аргумент в build.gradle.kts).
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    companion object {
        /**
         * Имя файла базы — единственный источник истины. Его открывает
         * Room (DatabaseModule) и подменяет резервная копия
         * (BackupRepositoryImpl); раньше литерал жил в двух местах, и
         * рассинхрон сломал бы бэкап молча: экспорт упаковал бы чужой
         * файл, а интеграционные тесты копии закрепляют имя как формат
         * архива и разницы не увидели бы.
         */
        const val DB_NAME = "time_manager.db"
        internal const val SCHEMA_VERSION = 31

        internal fun builder(context: Context, name: String = DB_NAME): Builder<AppDatabase> = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            name,
        ).addMigrations(
            AppDatabaseMigration.MIGRATION_5_6,
            AppDatabaseMigration.MIGRATION_6_7,
            AppDatabaseMigration.MIGRATION_7_8,
            AppDatabaseMigration.MIGRATION_8_9,
            AppDatabaseMigration.MIGRATION_9_10,
            AppDatabaseMigration.MIGRATION_10_11,
            AppDatabaseMigration.MIGRATION_11_12,
            AppDatabaseMigration.MIGRATION_12_13,
            AppDatabaseMigration.MIGRATION_13_14,
            AppDatabaseMigration.MIGRATION_14_15,
            AppDatabaseMigration.MIGRATION_15_16,
            AppDatabaseMigration.MIGRATION_16_17,
            AppDatabaseMigration.MIGRATION_17_18,
            AppDatabaseMigration.MIGRATION_18_19,
            AppDatabaseMigration.MIGRATION_19_20,
            AppDatabaseMigration.MIGRATION_20_21,
            AppDatabaseMigration.MIGRATION_21_22,
            AppDatabaseMigration.MIGRATION_22_23,
            AppDatabaseMigration.MIGRATION_23_24,
            AppDatabaseMigration.MIGRATION_24_25,
            AppDatabaseMigration.MIGRATION_25_26,
            AppDatabaseMigration.MIGRATION_26_27,
            AppDatabaseMigration.MIGRATION_27_28,
            AppDatabaseMigration.MIGRATION_28_29,
            AppDatabaseMigration.MIGRATION_29_30,
            AppDatabaseMigration.MIGRATION_30_31,
        )
    }

    abstract fun categoryDao(): CategoryDao
    abstract fun taskDao(): TaskDao
    abstract fun calendarNoteDao(): CalendarNoteDao
    abstract fun scheduledEventDao(): ScheduledEventDao

    abstract fun caldavDao(): CaldavDao
    abstract fun caldavTombstoneDao(): CaldavTombstoneDao
    abstract fun documentDao(): DocumentDao
    abstract fun noteDao(): NoteDao
}

internal inline fun <T> AppDatabase.useDatabase(block: (AppDatabase) -> T): T = try {
    block(this)
} finally {
    close()
}
