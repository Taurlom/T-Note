package ru.taurlom.tnote

import android.app.Application
import android.content.Context
import android.util.Log
import android.widget.Toast
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.taurlom.tnote.data.backup.BackupRestoreJournal
import ru.taurlom.tnote.data.security.PasswordStore
import ru.taurlom.tnote.data.sync.CaldavSyncScheduler
import ru.taurlom.tnote.data.update.UpdateCheckScheduler
import ru.taurlom.tnote.domain.notifications.ReminderScheduler
import ru.taurlom.tnote.domain.repository.SettingsRepository
import ru.taurlom.tnote.domain.usecase.ScheduleNextDailyDigestUseCase
import ru.taurlom.tnote.presentation.widget.TodayWidgetUpdater
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class TimeManagerApplication : Application() {

    // Скоуп процесса: живёт, пока живёт процесс, включая воркеров
    // WorkManager, поднимающих его без UI.
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Inject
    lateinit var scheduleNextDailyDigest: ScheduleNextDailyDigestUseCase

    @Inject
    lateinit var updateCheckScheduler: UpdateCheckScheduler

    @Inject
    lateinit var todayWidgetUpdater: TodayWidgetUpdater

    @Inject
    lateinit var settingsRepository: Provider<SettingsRepository>

    @Inject
    lateinit var caldavSyncScheduler: Provider<CaldavSyncScheduler>

    private var restoreRolledBack = false

    override fun onCreate() {
        // До super: Hilt создаёт зависимости, а Room не должен видеть полуподмену.
        val restore = BackupRestoreJournal(this)
        val result = restore.applyOnStartup()
        restoreRolledBack = result == BackupRestoreJournal.Result.ROLLED_BACK
        val installed = result == BackupRestoreJournal.Result.INSTALLED
        val secretsCleared = !installed || PasswordStore(this).clearAllForRestore()
        super.onCreate()
        applicationScope.launch(Dispatchers.IO) {
            runCatching { restore.cleanDiscarded() }.onFailure { Log.w("BackupRestore", "Could not remove restore temp files", it) }
        }
        if (installed) {
            if (secretsCleared) {
                applicationScope.launch(Dispatchers.IO) {
                    runCatching {
                        caldavSyncScheduler.get().cancelAll()
                        restore.finishCommitted(settingsRepository.get())
                    }
                        .onFailure { Log.e("BackupRestore", "Could not finish installing the backup", it) }
                }
            } else {
                Log.e("BackupRestore", "Could not clear old sync credentials; restore cleanup will retry on next launch")
            }
        }
        // Самовосстановление цепочки сводки: задачи WorkManager переживают
        // перезагрузку и обновление приложения, но принудительная остановка
        // и агрессивная экономия батареи OEM цепочку срезают. Каждый старт
        // процесса тихо проверяет расписание; IF_IDLE не трогает живую
        // задачу — процесс мог быть поднят самим WorkManager'ом ради
        // бегущего воркера, и замена отменила бы его.
        applicationScope.launch {
            // Ошибка на старте не должна ронять приложение: расписание
            // подлечится при следующем запуске.
            runCatching { scheduleNextDailyDigest(ReminderScheduler.Mode.IF_IDLE) }
        }
        // Ежедневная фоновая проверка обновлений (UpdateCheckScheduler):
        // та же самопомощь расписанию — KEEP не трогает живую задачу и
        // восстанавливает срезанную.
        applicationScope.launch {
            runCatching { updateCheckScheduler.ensureScheduled() }
        }
        // Виджет «Сегодня»: первичная отрисовка и наблюдение за таблицей
        // событий. Наблюдателю нужен процесс приложения — он и так поднят,
        // раз мы здесь; когда процесс умрёт, виджет дотянется до свежих
        // данных по updatePeriodMillis или при следующем запуске.
        todayWidgetUpdater.start()
    }

    companion object {
        internal fun showRestoreStatus(context: Context) {
            val app = context.applicationContext as? TimeManagerApplication ?: return
            if (app.restoreRolledBack) {
                app.restoreRolledBack = false
                Toast.makeText(context, R.string.backup_restore_rolled_back, Toast.LENGTH_LONG).show()
            }
        }
    }
}
