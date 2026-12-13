package ru.taurlom.tnote.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.migration.AutoMigrationSpec
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Тесты миграций Room на JVM (Robolectric). Старые схемы читаются из
 * app/schemas — поэтому протестировать можно только переходы с версий,
 * для которых схема экспортирована (экспорт включён начиная с 16).
 *
 * Шаблон для будущей миграции 18 -> 19:
 * ```
 * helper.createDatabase(18).apply { /* наполнить старыми данными */ close() }
 * helper.runMigrationsAndValidate(19, listOf(AppDatabaseMigration.MIGRATION_18_19))
 * ```
 */
@RunWith(RobolectricTestRunner::class)
class AppDatabaseMigrationTest {

    private val dbFile = File(
        ApplicationProvider.getApplicationContext<Context>().cacheDir,
        "migration-test.db",
    )

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = InstrumentationRegistry.getInstrumentation(),
        file = dbFile,
        // Driver-API вместо legacy SupportSQLiteOpenHelper: SupportSQLiteDriver
        // при проверке имени файла режет путь по '/', что ломается на
        // Windows-путях с '\'. AndroidSQLiteDriver открывает файл напрямую.
        driver = AndroidSQLiteDriver(),
        databaseClass = AppDatabase::class,
        autoMigrationSpecs = emptyList<AutoMigrationSpec>(),
    )

    /**
     * Базовая проверка: база текущей версии, созданная по экспортированной
     * схеме (app/schemas/.../18.json), проходит валидацию схемой приложения
     * без миграций — то есть схема в git не расходится с тем, что генерирует
     * Room по entities (иначе — рассинхрон identity hash / структуры таблиц).
     */
    @Test
    fun `database current version built from exported schema validates cleanly`() {
        helper.createDatabase(18).close()
        helper.runMigrationsAndValidate(18, emptyList())
    }

    /**
     * 16 → 17: архив категорий. Колонка archived добавляется со значением 0 —
     * существующие списки остаются активными, данные не теряются.
     */
    @Test
    fun `migrate 16 to 17 adds archived column defaulting to zero`() {
        helper.createDatabase(16).use { db ->
            db.prepare(
                "INSERT INTO categories (id, name, color, position) VALUES (1, 'Продукты', -65536, 0)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            17,
            listOf(AppDatabaseMigration.MIGRATION_16_17),
        )
        db.prepare("SELECT name, archived FROM categories WHERE id = 1").use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Продукты", stmt.getText(0))
            assertEquals(0L, stmt.getLong(1))
        }
        db.close()
    }

    /**
     * 17 → 18: теги заметок. Колонка tags добавляется пустой — существующие
     * заметки не теряют ни байта данных, их теги вводит пользователь позже.
     */
    @Test
    fun `migrate 17 to 18 adds tags column defaulting to empty`() {
        helper.createDatabase(17).use { db ->
            db.prepare(
                "INSERT INTO notes (id, title, content, createdAt, position) " +
                    "VALUES (1, 'Борщ', '## рецепт', 1000, 0)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            18,
            listOf(AppDatabaseMigration.MIGRATION_17_18),
        )
        db.prepare("SELECT title, content, tags FROM notes WHERE id = 1").use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Борщ", stmt.getText(0))
            assertEquals("## рецепт", stmt.getText(1))
            assertEquals("", stmt.getText(2))
        }
        db.close()
    }

    /**
     * 18 → 19: CalDAV-uid событий. Каждой строке выдаётся свой UID; двух
     * одинаковых быть не может — они нужны дальше как ключ сопоставления
     * «наше событие ↔ серверный объект» при синхронизации.
     */
    @Test
    fun `migrate 18 to 19 assigns a distinct uid to every event`() {
        val db18 = helper.createDatabase(18)
        db18.use { db ->
            db.prepare(
                "INSERT INTO scheduled_events (id, eventDate, title, type, " +
                    "icon, colorArgb, repeatIntervalDays, repeatDays, hidePast, position) " +
                    "VALUES (1, '2026-02-17', 'Ремонт', 'REGULAR', 'NOTE', 0, NULL, 0, 0, 0)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO scheduled_events (id, eventDate, title, type, " +
                    "icon, colorArgb, repeatIntervalDays, repeatDays, hidePast, position) " +
                    "VALUES (2, '1988-08-09', 'ДР Маши', 'BIRTHDAY', 'NOTE', -65536, NULL, 0, 0, 1)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO calendar_notes (eventDate, text) VALUES ('2026-02-17', 'старт')",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            19,
            listOf(AppDatabaseMigration.MIGRATION_18_19),
        )
        db.prepare(
            "SELECT title, uid FROM scheduled_events ORDER BY id",
        ).use { stmt ->
            val rows = buildList {
                while (stmt.step()) add(stmt.getText(0) to stmt.getText(1))
            }
            // Данные не тронуты, а каждому событию выдан свой UID — ключ
            // синхронизации готов ещё до первого PUT.
            assertEquals(listOf("Ремонт", "ДР Маши"), rows.map { it.first })
            val uids = rows.map { it.second }
            assertEquals(uids.toSet().size, uids.size)
            uids.forEach { uid ->
                assertTrue(uid.length == 32 && uid.all { c -> c in '0'..'9' || c in 'a'..'f' })
            }
        }
        db.prepare("SELECT text FROM calendar_notes WHERE eventDate = '2026-02-17'").use { stmt ->
            assertTrue(stmt.step())
            assertEquals("старт", stmt.getText(0))
        }
        db.close()
    }

    /**
     * 19 → 20: CalDAV-подписка. Новая таблица аккаунтов + колонка-источник
     * scheduled_events.caldavAccountId: существующие строки остаются
     * локальными (NULL) — до подключения подписки ничего не меняется.
     */
    @Test
    fun `migrate 19 to 20 adds caldav accounts and origin column`() {
        helper.createDatabase(19).use { db ->
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatIntervalDays, repeatDays, hidePast, position) " +
                    "VALUES (1, 'uid-1', '2026-02-17', 'Ремонт', 'REGULAR', 'NOTE', 0, NULL, 0, 0, 0)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            20,
            listOf(AppDatabaseMigration.MIGRATION_19_20),
        )
        // Событие пережило миграцию и осталось локальным (NULL-источник).
        db.prepare("SELECT title FROM scheduled_events WHERE caldavAccountId IS NULL").use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Ремонт", stmt.getText(0))
        }
        // Новая таблица принимает строку аккаунта.
        db.prepare(
            "INSERT INTO caldav_accounts (id, serverUrl, username, collectionUrl, " +
                "collectionName, lastSyncAt) VALUES (1, 'https://caldav.yandex.ru', " +
                "'taur-lom@yandex.ru', '/calendars/taur-lom%40yandex.ru/events-1/', 'T-Note', 0)",
        ).use { it.step() }
        db.prepare("SELECT collectionName FROM caldav_accounts WHERE id = 1").use { stmt ->
            assertTrue(stmt.step())
            assertEquals("T-Note", stmt.getText(0))
        }
        db.close()
    }

    /**
     * 20 → 21: повторения как в RRULE. Старые поля переводятся в новые:
     * интервал «раз в N дней» → частота DAYS с тем же интервалом, окно
     * «повторять дней» → дата-ограничитель repeatUntil (якорь + окно − 1).
     * Событие без повторения получает repeatInterval = 1 и пустые правила.
     */
    @Test
    fun `migrate 20 to 21 converts legacy repeat fields`() {
        helper.createDatabase(20).use { db ->
            // Повторяющееся: раз в 3 дня, окно 10 дней (до 2026-01-10).
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatIntervalDays, repeatDays, hidePast, position) " +
                    "VALUES (1, 'uid-1', '2026-01-01', 'Зарядка', 'REPEATING', 'NOTE', 0, 3, 10, 0, 0)",
            ).use { it.step() }
            // Обычное событие: правила нет вовсе (NULL-интервал).
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatIntervalDays, repeatDays, hidePast, position) " +
                    "VALUES (2, 'uid-2', '2026-02-17', 'Ремонт', 'REGULAR', 'NOTE', 0, NULL, 0, 0, 1)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            21,
            listOf(AppDatabaseMigration.MIGRATION_20_21),
        )
        db.prepare(
            "SELECT title, repeatUnit, repeatInterval, repeatWeekdays, repeatUntil " +
                "FROM scheduled_events ORDER BY id",
        ).use { stmt ->
            // Повторяющееся: частота DAYS, интервал сохранён, окно стало датой.
            assertTrue(stmt.step())
            assertEquals("Зарядка", stmt.getText(0))
            assertEquals("DAYS", stmt.getText(1))
            assertEquals(3L, stmt.getLong(2))
            assertTrue(stmt.isNull(3))
            assertEquals("2026-01-10", stmt.getText(4))
            // Обычное: без частоты, интервал по умолчанию.
            assertTrue(stmt.step())
            assertEquals("Ремонт", stmt.getText(0))
            assertTrue(stmt.isNull(1))
            assertEquals(1L, stmt.getLong(2))
            assertTrue(stmt.isNull(4))
        }
        db.close()
    }

    /**
     * 21 → 22: отменённые вхождения (EXDATE) и метки времени. Колонки
     * добавляются пустыми: отмены копятся с сервера, моменты времени —
     * с момента первой правки в новой версии.
     */
    @Test
    fun `migrate 21 to 22 adds exdates and timestamps`() {
        helper.createDatabase(21).use { db ->
            // Повтор по понедельникам без отмен и меток.
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, hidePast, position) " +
                    "VALUES (1, 'uid-1', '2026-11-16', 'Полив', 'REPEATING', 'NOTE', 0, " +
                    "'WEEKS', 1, 'MO', NULL, 0, 0)",
            ).use { it.step() }
            // Заметка дня без меток времени.
            db.prepare(
                "INSERT INTO calendar_notes (eventDate, text) VALUES ('2026-11-16', 'Первая заметка')",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            22,
            listOf(AppDatabaseMigration.MIGRATION_21_22),
        )
        db.prepare("SELECT exdates, createdAt, modifiedAt FROM scheduled_events WHERE id = 1").use { stmt ->
            assertTrue(stmt.step())
            assertTrue(stmt.isNull(0))
            assertTrue(stmt.isNull(1))
            assertTrue(stmt.isNull(2))
        }
        db.prepare("SELECT createdAt, modifiedAt FROM calendar_notes WHERE eventDate = '2026-11-16'").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(0L, stmt.getLong(0))
            assertEquals(0L, stmt.getLong(1))
        }
        db.close()
    }

    /**
     * 22 → 23: очередь двустороннего обмена. Существующие события получают
     * dirty = 0 и пустые etag/serverHref — до первой правки отправлять нечего;
     * таблица caldav_tombstones принимает строку отложенного удаления.
     */
    @Test
    fun `migrate 22 to 23 adds push queue fields and tombstones`() {
        helper.createDatabase(22).use { db ->
            // Событие позднего этапа 1: с exdates и меткой правки.
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position) " +
                    "VALUES (1, 'uid-1', '2026-11-16', 'Полив', 'REPEATING', 'NOTE', 0, " +
                    "'WEEKS', 1, 'MO', NULL, NULL, 0, 0)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            23,
            listOf(AppDatabaseMigration.MIGRATION_22_23),
        )
        // Событие пережило миграцию: очередь пуста, ETag/href неизвестны.
        db.prepare("SELECT dirty, etag, serverHref FROM scheduled_events WHERE id = 1").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(0L, stmt.getLong(0))
            assertTrue(stmt.isNull(1))
            assertTrue(stmt.isNull(2))
        }
        // Таблица tombstones принимает строку отложенного удаления.
        db.prepare(
            "INSERT INTO caldav_tombstones (uid, accountId, href, etag, deletedAt) " +
                "VALUES ('uid-2', 1, '/calendars/x/uid-2.ics', '\"e2\"', 42)",
        ).use { it.step() }
        db.prepare("SELECT accountId, href FROM caldav_tombstones WHERE uid = 'uid-2'").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(1L, stmt.getLong(0))
            assertEquals("/calendars/x/uid-2.ics", stmt.getText(1))
        }
        db.close()
    }

    /**
     * 23 → 24: флаг происхождения. Все предшествующие строки получают
     * remoteImported = 0: история «кто из кого импортирован» на момент
     * миграции не восстановима — бейдж источника гаснет у старых событий,
     * дальше движок ставит флаг живой вычиткой.
     */
    @Test
    fun `migrate 23 to 24 starts every event unflagged as remote`() {
        helper.createDatabase(23).use { db ->
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                    "dirty, etag, serverHref) " +
                    "VALUES (1, 'uid-1', '2026-11-16', 'Полив', 'REPEATING', 'NOTE', 0, " +
                    "'WEEKS', 1, 'MO', NULL, NULL, 0, 0, 1, 1, '\"e1\"', '/calendars/x/uid-1.ics')",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            24,
            listOf(AppDatabaseMigration.MIGRATION_23_24),
        )
        // Событие этапа 23 (приписка и очередь) пережило миграцию с нулевым флагом.
        db.prepare("SELECT remoteImported FROM scheduled_events WHERE id = 1").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(0L, stmt.getLong(0))
        }
        db.close()
    }

    /**
     * 24 → 25: заметки получают обвязку двустороннего обмена. С единственной
     * подпиской старые заметки приписываются ей и встают в очередь PUT
     * (сервер их ещё не видел — перенос не должен требовать правки каждой);
     * без подписки или с несколькими заметки остаются локальными.
     */
    @Test
    fun `migrate 24 to 25 attributes notes to the single account`() {
        helper.createDatabase(24).use { db ->
            db.prepare(
                "INSERT INTO calendar_notes (eventDate, text, createdAt, modifiedAt) " +
                    "VALUES ('2026-11-16', 'Полив', 100, 200)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO caldav_accounts (serverUrl, username, collectionUrl, " +
                    "collectionName, lastSyncAt, lastError) " +
                    "VALUES ('https://caldav.yandex.ru', 'taur-lom@yandex.ru', " +
                    "'https://caldav.yandex.ru/calendars/taur-lom%40yandex.ru/events-1/', 'T-Note', 0, NULL)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position) " +
                    "VALUES (2, 'local-1', '2026-11-16', 'Выходной', 'WEEKEND', 'NOTE', 0, " +
                    "NULL, 1, NULL, NULL, NULL, 0, 0)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            25,
            listOf(AppDatabaseMigration.MIGRATION_24_25),
        )
        db.prepare("SELECT caldavAccountId, dirty FROM calendar_notes WHERE eventDate = '2026-11-16'").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(1L, stmt.getLong(0))
            assertEquals(1L, stmt.getLong(1))
        }
        // Старые неприписанные события — тоже в очередь (включая «выходные»).
        db.prepare("SELECT caldavAccountId, dirty FROM scheduled_events WHERE uid = 'local-1'").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(1L, stmt.getLong(0))
            assertEquals(1L, stmt.getLong(1))
        }
        db.close()
    }

    /**
     * 26 → 27: время события. Событию добавляются три nullable-колонки
     * (начало и завершение в минутах от полуночи, дата конца — для событий
     * длиннее суток). Старые события остаются дневными метками — времени
     * у них нет, данные не затрагиваются.
     */
    @Test
    fun `migrate 26 to 27 adds event time columns`() {
        helper.createDatabase(26).use { db ->
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                    "remoteImported, dirty, etag, serverHref, createdAt, modifiedAt) " +
                    "VALUES (1, 'uid-1', '2026-11-16', 'Полив', 'REPEATING', 'NOTE', 0, " +
                    "'WEEKS', 1, 'MO', NULL, NULL, 0, 0, NULL, 0, 0, NULL, NULL, 100, 200)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            27,
            listOf(AppDatabaseMigration.MIGRATION_26_27),
        )
        db.prepare(
            "SELECT title, startMinutes, endMinutes, endDate FROM scheduled_events WHERE id = 1",
        ).use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Полив", stmt.getText(0))
            // Времени у старого события нет — колонки пустые.
            assertTrue(stmt.isNull(1))
            assertTrue(stmt.isNull(2))
            assertTrue(stmt.isNull(3))
        }
        // Новое событие с часами занимает все три колонки.
        db.prepare(
            "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                "remoteImported, dirty, etag, serverHref, createdAt, modifiedAt, " +
                "startMinutes, endMinutes, endDate) " +
                "VALUES (2, 'uid-2', '2026-11-17', 'Созвон', 'REGULAR', 'NOTE', 0, " +
                "NULL, 1, NULL, NULL, NULL, 0, 0, NULL, 0, 0, NULL, NULL, 100, 200, 540, 600, NULL)",
        ).use { it.step() }
        db.prepare(
            "SELECT startMinutes, endMinutes, endDate FROM scheduled_events WHERE id = 2",
        ).use { stmt ->
            assertTrue(stmt.step())
            assertEquals(540L, stmt.getLong(0))
            assertEquals(600L, stmt.getLong(1))
            // Дата конца у события в одни сутки не заполнена.
            assertTrue(stmt.isNull(2))
        }
        db.close()
    }

    /**
     * 27 → 28: счётчик локальных мутаций (CAS-подтверждение отправки).
     * Строкам существующей базы — 0: их содержимое миграция не трогает, а
     * очередь (dirty) остаётся какой была, и первое же подтверждение PUT'а
     * совпадёт с нулём.
     */
    @Test
    fun `migrate 27 to 28 adds local revision counters without touching queue`() {
        helper.createDatabase(27).use { db ->
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                    "remoteImported, dirty, etag, serverHref, createdAt, modifiedAt) " +
                    "VALUES (1, 'uid-1', '2026-11-16', 'Полив', 'REGULAR', 'NOTE', 0, " +
                    "NULL, 1, NULL, NULL, NULL, 0, 0, 1, 0, 1, '\"e1\"', '/c/1.ics', 100, 200)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO calendar_notes (eventDate, text, createdAt, modifiedAt, " +
                    "caldavAccountId, dirty, etag, serverHref) " +
                    "VALUES ('2026-11-16', 'Полив', 100, 200, 1, 1, '\"e2\"', '/c/n.ics')",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            28,
            listOf(AppDatabaseMigration.MIGRATION_27_28),
        )
        db.prepare(
            "SELECT title, dirty, localRevision FROM scheduled_events WHERE id = 1",
        ).use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Полив", stmt.getText(0))
            // Очередь пережила миграцию, счётчик открыт нулём.
            assertEquals(1L, stmt.getLong(1))
            assertEquals(0L, stmt.getLong(2))
        }
        db.prepare(
            "SELECT text, dirty, localRevision FROM calendar_notes WHERE eventDate = '2026-11-16'",
        ).use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Полив", stmt.getText(0))
            assertEquals(1L, stmt.getLong(1))
            assertEquals(0L, stmt.getLong(2))
        }
        db.close()
    }

    /** Без подписки заметки остаются локальными: некуда и незачем ехать. */
    @Test
    fun `migrate 24 to 25 keeps notes local without accounts`() {
        helper.createDatabase(24).use { db ->
            db.prepare(
                "INSERT INTO calendar_notes (eventDate, text, createdAt, modifiedAt) " +
                    "VALUES ('2026-11-16', 'Полив', 100, 200)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position) " +
                    "VALUES (2, 'local-1', '2026-11-16', 'Выходной', 'WEEKEND', 'NOTE', 0, " +
                    "NULL, 1, NULL, NULL, NULL, 0, 0)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            25,
            listOf(AppDatabaseMigration.MIGRATION_24_25),
        )
        db.prepare("SELECT caldavAccountId, dirty FROM calendar_notes WHERE eventDate = '2026-11-16'").use { stmt ->
            assertTrue(stmt.step())
            assertTrue(stmt.isNull(0))
            assertEquals(0L, stmt.getLong(1))
        }
        db.close()
    }

    /**
     * 28 → 29: составная идентичность синхронизации (баг 18). Уникальность
     * UID событий сужается до подписки: один UID с двух серверов теперь
     * две строки, а внутри одной подписки по-прежнему одна. Очередь
     * удалений переезжает на составной PK (uid, accountId) с пересозданием
     * таблицы — старые записи переживают переезд.
     */
    @Test
    fun `migrate 28 to 29 scopes uid identity per account`() {
        helper.createDatabase(28).use { db ->
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                    "remoteImported, dirty, etag, serverHref, createdAt, modifiedAt, localRevision) " +
                    "VALUES (1, 'u1', '2026-11-16', 'Событие', 'REGULAR', 'NOTE', 0, " +
                    "NULL, 1, NULL, NULL, NULL, 0, 0, 1, 1, 0, '\"e1\"', '/c/u1.ics', 100, 200, 0)",
            ).use { it.step() }
            db.prepare(
                "INSERT INTO caldav_tombstones (uid, accountId, href, etag, deletedAt) " +
                    "VALUES ('u1', 1, '/c/u1.ics', '\"e1\"', 42)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            29,
            listOf(AppDatabaseMigration.MIGRATION_28_29),
        )

        // Событие пережило смену индекса.
        db.prepare(
            "SELECT title FROM scheduled_events WHERE uid = 'u1' AND caldavAccountId = 1",
        ).use { stmt ->
            assertTrue(stmt.step())
            assertEquals("Событие", stmt.getText(0))
        }
        // Тот же UID из второй подписки — соседняя строка: глобальный индекс больше не мешает.
        db.prepare(
            "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                "remoteImported, dirty, etag, serverHref, createdAt, modifiedAt, localRevision) " +
                "VALUES (2, 'u1', '2026-11-16', 'Копия', 'REGULAR', 'NOTE', 0, " +
                "NULL, 1, NULL, NULL, NULL, 0, 0, 2, 1, 0, '\"e2\"', '/g/u1.ics', 100, 200, 0)",
        ).use { it.step() }
        // Внутри одной подписки уникальность осталась: повтор пары — конфликт.
        val conflict = try {
            db.prepare(
                "INSERT INTO scheduled_events (id, uid, eventDate, title, type, " +
                    "icon, colorArgb, repeatUnit, repeatInterval, repeatWeekdays, " +
                    "repeatUntil, exdates, hidePast, position, caldavAccountId, " +
                    "remoteImported, dirty, etag, serverHref, createdAt, modifiedAt, localRevision) " +
                    "VALUES (3, 'u1', '2026-11-16', 'Дубль', 'REGULAR', 'NOTE', 0, " +
                    "NULL, 1, NULL, NULL, NULL, 0, 0, 1, 1, 0, '\"e3\"', '/c/u1.ics', 100, 200, 0)",
            ).use { it.step() }
            false
        } catch (_: SQLiteConstraintException) {
            true
        }
        assertTrue("uid внутри подписки по-прежнему уникален", conflict)

        // Очередь удалений пережила пересоздание таблицы...
        db.prepare(
            "SELECT href, etag, deletedAt FROM caldav_tombstones WHERE uid = 'u1' AND accountId = 1",
        ).use { stmt ->
            assertTrue(stmt.step())
            assertEquals("/c/u1.ics", stmt.getText(0))
            assertEquals("\"e1\"", stmt.getText(1))
            assertEquals(42L, stmt.getLong(2))
        }
        // ...и принимает тот же UID второго аккаунта соседней записью.
        db.prepare(
            "INSERT INTO caldav_tombstones (uid, accountId, href, etag, deletedAt) " +
                "VALUES ('u1', 2, '/g/u1.ics', '\"e2\"', 43)",
        ).use { it.step() }
        db.prepare("SELECT COUNT(*) FROM caldav_tombstones WHERE uid = 'u1'").use { stmt ->
            assertTrue(stmt.step())
            assertEquals(2L, stmt.getLong(0))
        }
        db.close()
    }

    /**
     * 29 → 30: строка заметки получает поле фактического UID носителя
     * (баг 15). Существующим строкам заполнять нечем — серверный uid
     * раньше не запоминался, — null; производный ключ работает до первой
     * вычитки, которая запишет настоящее.
     */
    @Test
    fun `migrate 29 to 30 adds carrier remoteUid without touching bindings`() {
        helper.createDatabase(29).use { db ->
            db.prepare(
                "INSERT INTO calendar_notes (eventDate, text, createdAt, modifiedAt, " +
                    "caldavAccountId, dirty, etag, serverHref, localRevision) " +
                    "VALUES ('2026-11-16', 'Полив', 100, 200, 1, 1, '\"e1\"', '/c/n.ics', 3)",
            ).use { it.step() }
        }
        val db = helper.runMigrationsAndValidate(
            30,
            listOf(AppDatabaseMigration.MIGRATION_29_30),
        )
        db.prepare(
            "SELECT text, dirty, localRevision, remoteUid FROM calendar_notes WHERE eventDate = '2026-11-16'",
        ).use { stmt ->
            assertTrue(stmt.step())
            // Привязка и очередь пережили миграцию, uid ещё неизвестен.
            assertEquals("Полив", stmt.getText(0))
            assertEquals(1L, stmt.getLong(1))
            assertEquals(3L, stmt.getLong(2))
            assertTrue(stmt.isNull(3))
        }
        // Поле записываемо: первая же вычитка впишет фактический uid.
        db.prepare(
            "UPDATE calendar_notes SET remoteUid = 'web-note-uid' WHERE eventDate = '2026-11-16'",
        ).use { it.step() }
        db.prepare("SELECT remoteUid FROM calendar_notes").use { stmt ->
            assertTrue(stmt.step())
            assertEquals("web-note-uid", stmt.getText(0))
        }
        db.close()
    }

    @Test
    fun `migrate 30 to 31 preserves documents and photos and adds file attachments`() {
        helper.createDatabase(30).use { db ->
            db.prepare("INSERT INTO documents (id, title, description, createdAt, position) VALUES (1, 'Policy', '', 1, 0)")
                .use { it.step() }
            db.prepare("INSERT INTO document_photos (documentId, photoPath, orderIndex) VALUES (1, 'document_photos/p.jpg', 0)")
                .use { it.step() }
        }
        helper.runMigrationsAndValidate(31, listOf(AppDatabaseMigration.MIGRATION_30_31)).use { db ->
            db.prepare("SELECT title FROM documents WHERE id = 1").use {
                assertTrue(it.step())
                assertEquals("Policy", it.getText(0))
            }
            db.prepare("SELECT COUNT(*) FROM document_photos").use {
                assertTrue(it.step())
                assertEquals(1L, it.getLong(0))
            }
            db.prepare(
                "INSERT INTO document_attachments VALUES ('a', 1, 'document_files/a.pdf', 'Contract.pdf', 'application/pdf', 12, 0)",
            ).use { it.step() }
            db.prepare("SELECT displayName FROM document_attachments").use {
                assertTrue(it.step())
                assertEquals("Contract.pdf", it.getText(0))
            }
        }
    }
}
