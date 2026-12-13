package ru.taurlom.tnote.presentation.screens.settings

import android.Manifest
import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import ru.taurlom.tnote.R
import ru.taurlom.tnote.domain.model.AppFont
import ru.taurlom.tnote.domain.model.CaldavAccount
import ru.taurlom.tnote.domain.model.CaldavCalendarRef
import ru.taurlom.tnote.domain.model.CaldavProvider
import ru.taurlom.tnote.domain.model.StorageUsage
import ru.taurlom.tnote.domain.model.ThemeKind
import ru.taurlom.tnote.domain.repository.BackupDescription
import ru.taurlom.tnote.presentation.components.AppButton
import ru.taurlom.tnote.presentation.components.AppDialog
import ru.taurlom.tnote.presentation.components.AppDropdown
import ru.taurlom.tnote.presentation.components.AppTabs
import ru.taurlom.tnote.presentation.components.AppTextButton
import ru.taurlom.tnote.presentation.components.AppTextField
import ru.taurlom.tnote.presentation.components.AppTimePicker
import ru.taurlom.tnote.presentation.components.ConfirmDeleteDialog
import ru.taurlom.tnote.presentation.lock.DeviceCredential
import ru.taurlom.tnote.presentation.lock.rememberDeviceCredentialVerifier
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.fontFamily
import ru.taurlom.tnote.presentation.theme.labelRes
import ru.taurlom.tnote.presentation.update.UpdateViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Содержимое экрана настроек: все секции собраны в одном скроллящемся
 * Column, чтобы SettingsScreen сосредоточился на скоупе состояний
 * и запускаторах активностей.
 *
 * @param contentPadding отступы от Scaffold (высота верхней панели):
 * без них первый элемент экрана уезжает под закреплённый TopAppBar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsContent(
    uiState: SettingsUiState,
    storageUsage: StorageUsage?,
    pendingImport: BackupDescription?,
    pendingImportUri: Uri?,
    viewModel: SettingsViewModel,
    updateViewModel: UpdateViewModel,
    notificationsBlocked: Boolean,
    notificationPermissionLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    exportLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    importLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    showClearDialog: Boolean,
    onShowClearDialogChange: (Boolean) -> Unit,
    showPastDialog: Boolean,
    onShowPastDialogChange: (Boolean) -> Unit,
    showTimeDialog: Boolean,
    onShowTimeDialogChange: (Boolean) -> Unit,
    showRestartDialog: Boolean,
    restoreMissingPhotos: Int,
    cancelRestore: () -> Unit,
    onPendingImportUriChange: (Uri?) -> Unit,
    restartApp: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val context = LocalContext.current
    val resources = LocalResources.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
    ) {
        AppTabs(
            titles = listOf(
                stringResource(R.string.settings_tab_personalization),
                stringResource(R.string.settings_tab_calendar),
                stringResource(R.string.settings_tab_security),
                stringResource(R.string.settings_tab_data),
                stringResource(R.string.settings_tab_app),
            ),
            selectedTab = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(top = 8.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            when (selectedTab) {
                0 -> PersonalizationTab(uiState, viewModel)

                1 -> CalendarTab(
                    uiState = uiState,
                    viewModel = viewModel,
                    notificationsBlocked = notificationsBlocked,
                    notificationPermissionLauncher = notificationPermissionLauncher,
                    onShowTimeDialogChange = onShowTimeDialogChange,
                    onShowPastDialogChange = onShowPastDialogChange,
                    onShowClearDialogChange = onShowClearDialogChange,
                )

                2 -> SecurityTab(uiState, viewModel)

                3 -> DataTab(uiState, storageUsage, exportLauncher, importLauncher, viewModel)

                else -> AppTab(updateViewModel)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
        // ── Диалоги внутри Column ──

        if (showClearDialog) {
            ConfirmDeleteDialog(
                title = stringResource(R.string.clear_calendar),
                text = stringResource(R.string.clear_calendar_message),
                onDismiss = { onShowClearDialogChange(false) },
                onConfirm = {
                    viewModel.clearCalendar()
                    onShowClearDialogChange(false)
                },
            )
        }

        if (showPastDialog) {
            ConfirmDeleteDialog(
                title = stringResource(R.string.delete_past),
                text = stringResource(R.string.delete_past_message),
                onDismiss = { onShowPastDialogChange(false) },
                onConfirm = {
                    onShowPastDialogChange(false)
                    viewModel.deletePastCalendar { cleanup ->
                        Toast.makeText(
                            context,
                            resources.getString(
                                R.string.delete_past_done,
                                cleanup.events,
                                cleanup.notes,
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }

        if (showTimeDialog) {
            val timeState = rememberTimePickerState(
                initialHour = uiState.reminderTimeMinutes / 60,
                initialMinute = uiState.reminderTimeMinutes % 60,
                is24Hour = true,
            )
            AppDialog(
                title = stringResource(R.string.reminders_time_dialog_title),
                onDismissRequest = { onShowTimeDialogChange(false) },
                confirmButton = {
                    AppTextButton(
                        onClick = {
                            viewModel.applyReminderTime(
                                timeState.hour * 60 + timeState.minute,
                            )
                            onShowTimeDialogChange(false)
                        },
                        textRes = R.string.done,
                    )
                },
                text = {
                    AppTimePicker(state = timeState)
                },
            )
        }

        pendingImportUri?.let { uri ->
            AppDialog(
                title = stringResource(R.string.backup_import_confirm_title),
                onDismissRequest = {
                    onPendingImportUriChange(null)
                    viewModel.dismissPendingImport()
                },
                text = {
                    Text(
                        text = stringResource(R.string.backup_import_confirm_text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTheme.colors.dialogContent,
                    )
                    pendingImport?.let { meta ->
                        Text(
                            text = if (meta.missingPhotos > 0) {
                                stringResource(
                                    R.string.backup_import_meta_missing,
                                    formatDateTime(meta.createdAt),
                                    meta.photos + meta.files,
                                    meta.missingPhotos,
                                )
                            } else {
                                stringResource(
                                    R.string.backup_import_meta,
                                    formatDateTime(meta.createdAt),
                                    meta.photos + meta.files,
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.colors.dialogContentMuted,
                        )
                    }
                },
                confirmButton = {
                    AppTextButton(
                        onClick = {
                            onPendingImportUriChange(null)
                            viewModel.dismissPendingImport()
                            viewModel.importBackup(uri)
                        },
                        textRes = R.string.backup_restore,
                    )
                },
            )
        }

        if (showRestartDialog) {
            AppDialog(
                title = stringResource(R.string.backup_restart_title),
                onDismissRequest = cancelRestore,
                text = {
                    Text(
                        text = stringResource(R.string.backup_restart_text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTheme.colors.dialogContent,
                    )
                    if (restoreMissingPhotos > 0) {
                        Text(
                            text = stringResource(R.string.backup_restore_missing, restoreMissingPhotos),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTheme.colors.dialogContent,
                        )
                    }
                },
                confirmButton = {
                    AppTextButton(
                        onClick = restartApp,
                        textRes = R.string.backup_restart_action,
                    )
                },
                dismissButton = { AppTextButton(onClick = cancelRestore, textRes = R.string.cancel) },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = AppTheme.colors.sectionTitle,
    )
    Spacer(modifier = Modifier.height(8.dp))
}

// ── CalDAV-подписка (Яндекс-календарь) ──

/**
 * Секция «Синхронизация»: карточка каждого подключённого календаря с
 * действиями «Обновить»/«Отключить» и кнопка формы подключения.
 */
@Composable
private fun CaldavSyncSection(viewModel: SettingsViewModel) {
    val accounts by viewModel.caldavAccounts.collectAsState()
    val busy by viewModel.caldavBusy.collectAsState()
    val localOnlyCount by viewModel.localOnlyCount.collectAsState()
    // Аккаунт, ждущий подтверждения отключения; null — диалог закрыт.
    var pendingDisconnect by remember { mutableStateOf<CaldavAccount?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.sync_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        accounts.forEach { account ->
            CaldavAccountCard(
                account = account,
                busy = busy,
                viewModel = viewModel,
                onDisconnectRequest = { pendingDisconnect = account },
            )
        }
        // Старые события (созданные до подключения подписки) ещё не видны
        // серверу: кнопка ставит их в очередь отправки. Прячется сама,
        // когда таких не остаётся.
        if (accounts.size == 1 && localOnlyCount > 0) {
            AppTextButton(
                onClick = { viewModel.publishLocalEvents(accounts[0].id) },
                textRes = R.string.sync_publish_old,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // Один сторонний календарь — поддерживаемая пока конфигурация:
        // пока подписка подключена, форма добавления не предлагается.
        if (accounts.isEmpty()) {
            AppTextButton(
                onClick = viewModel::openCaldavDialog,
                textRes = R.string.sync_add_account,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingDisconnect?.let { account ->
        CaldavDisconnectDialog(
            account = account,
            onDismiss = { pendingDisconnect = null },
            onDisconnect = { keepEvents ->
                viewModel.disconnectCaldavAccount(account.id, keepEvents)
                pendingDisconnect = null
            },
        )
    }

    CaldavAddAccountDialog(viewModel)
    CaldavSyncResultToast(viewModel)
    CaldavPublishResultToast(viewModel)
}

/**
 * Диалог отключения календаря: «Отключить» убирает события этого календаря
 * из приложения (на сервере переживают только уже отправленные),
 * «Отключить и оставить события» — отвязывает их от подписки, и они
 * остаются как обычные локальные события. Заметки дня остаются в приложении
 * в обоих случаях. Крестик закрывает без отключения.
 */
@Composable
private fun CaldavDisconnectDialog(account: CaldavAccount, onDismiss: () -> Unit, onDisconnect: (keepEvents: Boolean) -> Unit) {
    AppDialog(
        title = account.collectionName,
        onDismissRequest = onDismiss,
        text = {
            Text(
                text = stringResource(R.string.sync_disconnect_message),
                style = MaterialTheme.typography.bodyLarge,
                color = AppTheme.colors.dialogContent,
            )
        },
        dismissButton = {
            AppTextButton(
                onClick = { onDisconnect(true) },
                textRes = R.string.sync_disconnect_keep,
            )
        },
        confirmButton = {
            AppTextButton(
                onClick = { onDisconnect(false) },
                textRes = R.string.sync_disconnect,
            )
        },
    )
}

/** Итог «залить старые события» — тост с числом поставленных в очередь. */
@Composable
private fun CaldavPublishResultToast(viewModel: SettingsViewModel) {
    val published by viewModel.caldavPublishResult.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    LaunchedEffect(published) {
        published?.let {
            Toast.makeText(
                context,
                resources.getString(R.string.sync_publish_result, it),
                Toast.LENGTH_SHORT,
            ).show()
            viewModel.caldavPublishResultShown()
        }
    }
}

/** Карточка подписки: имена, последняя синхронизация (или ошибка), кнопки. */
@Composable
private fun CaldavAccountCard(account: CaldavAccount, busy: Boolean, viewModel: SettingsViewModel, onDisconnectRequest: () -> Unit) {
    val lastSyncText = remember(account.lastSyncAt) {
        if (account.lastSyncAt == 0L) {
            null
        } else {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).format(
                Instant.ofEpochMilli(account.lastSyncAt).atZone(ZoneId.systemDefault()),
            )
        }
    }
    val errorText = account.lastError?.takeIf { it.isNotBlank() }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = account.collectionName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = account.username + " · " + account.serverUrl,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = errorText ?: (
                lastSyncText?.let { stringResource(R.string.sync_last_at, it) }
                    ?: stringResource(R.string.sync_last_never)
                ),
            style = MaterialTheme.typography.labelMedium,
            color = if (errorText != null) {
                AppTheme.colors.errorAccent
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextButton(
                onClick = { viewModel.syncCaldavAccount(account.id) },
                textRes = R.string.sync_refresh,
                enabled = !busy,
            )
            AppTextButton(
                onClick = onDisconnectRequest,
                textRes = R.string.sync_disconnect,
                enabled = !busy,
            )
        }
    }
}

/** Итог ручной «Обновить» — тост с числами добавленных/обновлённых/удалённых/отправленных. */
@Composable
private fun CaldavSyncResultToast(viewModel: SettingsViewModel) {
    val result by viewModel.caldavResult.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    LaunchedEffect(result) {
        result?.let {
            Toast.makeText(
                context,
                resources.getString(R.string.sync_result, it.added, it.updated, it.removed, it.pushed),
                Toast.LENGTH_SHORT,
            ).show()
            viewModel.caldavResultShown()
        }
    }
}

/**
 * Форма «Подключение календаря»: сервер/логин/пароль приложения → поиск
 * → выбор календаря → подключение с первой синхронизацией.
 */
@Composable
private fun CaldavAddAccountDialog(viewModel: SettingsViewModel) {
    val state by viewModel.caldavAddState.collectAsState()
    if (!state.open) return

    // Глазок видимости пароля: rememberSaveable, чтобы состояние
    // пережило пересоздание Activity (смена темы/языка/поворот).
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    // Выбор аккаунта Google: результат — адрес аккаунта
    // (AccountManager.KEY_ACCOUNT_NAME), после него сразу поиск календарей
    // (он же вызовет диалог согласия, если тот ещё не выдан).
    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val account = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (!account.isNullOrBlank()) {
            viewModel.updateCaldavUsername(account)
            viewModel.discoverCaldavCalendars()
        }
    }
    // Диалог согласия Google закрыт — поиск календарей повторяется.
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.discoverCaldavCalendars() }

    // Намерение согласия показывается, как только попало в состояние.
    LaunchedEffect(state.consentIntent) {
        state.consentIntent?.let { intent ->
            consentLauncher.launch(intent)
            viewModel.caldavConsentLaunched()
        }
    }

    AppDialog(
        title = stringResource(R.string.sync_add_title),
        onDismissRequest = viewModel::closeCaldavDialog,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Источник: Яндекс (CalDAV) или Google (Calendar API) —
                // один активный аккаунт, переключение сбрасывает форму.
                Text(
                    text = stringResource(R.string.sync_provider),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppTheme.colors.dialogContent,
                )
                // Каждый вариант — своей строкой: в узком диалоге два
                // радио в ряд не помещаются, подпись сжималась в столбик.
                // Кликабельна вся строка: тап по логотипу тоже переключает.
                listOf(CaldavProvider.YANDEX, CaldavProvider.GOOGLE).forEach { provider ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = { viewModel.selectCaldavProvider(provider) }),
                    ) {
                        RadioButton(
                            selected = state.provider == provider,
                            onClick = { viewModel.selectCaldavProvider(provider) },
                            // Неактивная радиокнопка на фоне диалога
                            // терялась — красим и её цветом текста.
                            colors = radioColors(),
                        )
                        ProviderLogo(provider)
                    }
                }

                when (state.provider) {
                    CaldavProvider.YANDEX -> {
                        AppTextField(
                            value = state.server,
                            onValueChange = viewModel::updateCaldavServer,
                            label = stringResource(R.string.sync_server),
                            singleLine = true,
                        )
                        AppTextField(
                            value = state.username,
                            onValueChange = viewModel::updateCaldavUsername,
                            label = stringResource(R.string.sync_login),
                            singleLine = true,
                        )
                        AppTextField(
                            value = state.password,
                            onValueChange = viewModel::updateCaldavPassword,
                            label = stringResource(R.string.sync_password),
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                // Показываем действие, которое произойдёт по нажатию:
                                // видимый пароль — иконка «скрыть», и наоборот.
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        painter = painterResource(
                                            if (passwordVisible) {
                                                R.drawable.ic_visibility_off
                                            } else {
                                                R.drawable.ic_visibility
                                            },
                                        ),
                                        contentDescription = stringResource(
                                            if (passwordVisible) {
                                                R.string.sync_password_hide
                                            } else {
                                                R.string.sync_password_show
                                            },
                                        ),
                                    )
                                }
                            },
                        )
                        Text(
                            text = stringResource(R.string.sync_password_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppTheme.colors.dialogContent,
                        )
                    }

                    CaldavProvider.GOOGLE -> {
                        // Пароля нет: токен берётся OAuth'ом у выбранного аккаунта.
                        Text(
                            text = if (state.username.isNotBlank()) {
                                stringResource(R.string.sync_google_account, state.username)
                            } else {
                                stringResource(R.string.sync_google_account_none)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppTheme.colors.dialogContent,
                        )
                        Text(
                            text = stringResource(R.string.sync_google_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppTheme.colors.dialogContent,
                        )
                    }
                }

                if (state.calendars.isEmpty()) {
                    CaldavAddErrorText(state)
                } else {
                    Text(
                        text = stringResource(R.string.sync_pick),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppTheme.colors.dialogContent,
                    )
                    state.calendars.forEach { calendar ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = calendar.url == state.selectedUrl,
                                onClick = { viewModel.selectCaldavCalendar(calendar) },
                                colors = radioColors(),
                            )
                            Text(
                                text = calendar.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppTheme.colors.dialogContent,
                            )
                        }
                    }
                    CaldavAddErrorText(state)
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (state.calendars.isEmpty()) {
                    when (state.provider) {
                        // У Google поиск ведёт выбор аккаунта: после пикера
                        // поиск запускается сам (и повторяется после выдачи
                        // согласия), поэтому ручной кнопки поиска нет.
                        CaldavProvider.GOOGLE -> AppTextButton(
                            onClick = {
                                val picker = AccountManager.newChooseAccountIntent(
                                    null,
                                    null,
                                    arrayOf("com.google"),
                                    null,
                                    null,
                                    null,
                                    null,
                                )
                                accountPickerLauncher.launch(picker)
                            },
                            textRes = R.string.sync_google_pick,
                            enabled = !state.discovering,
                        )

                        CaldavProvider.YANDEX -> AppTextButton(
                            onClick = viewModel::discoverCaldavCalendars,
                            textRes = R.string.sync_find,
                            enabled = state.username.isNotBlank() &&
                                state.password.isNotBlank() &&
                                !state.discovering,
                        )
                    }
                } else {
                    AppTextButton(
                        onClick = viewModel::connectCaldavAccount,
                        textRes = R.string.sync_connect,
                        enabled = state.selectedUrl != null && !state.connecting,
                    )
                }
            }
        },
    )
}

/** Цвет радиокнопок в диалоге: активная и неактивная — [AppColors.dialogRadioContent]
 * (в тёмной теме — акцент Gold). */
@Composable
private fun radioColors() = RadioButtonDefaults.colors(
    selectedColor = AppTheme.colors.dialogRadioContent,
    unselectedColor = AppTheme.colors.dialogRadioContent,
)

/**
 * Логотип провайдера синхронизации вместо текстовой подписи: фирменное
 * начертание + иконка календаря провайдера. У Яндекса две версии логотипа —
 * на русском (если язык приложения русский) и латиницей для остальных.
 */
@Composable
private fun ProviderLogo(provider: CaldavProvider, modifier: Modifier = Modifier) {
    val isRussian = LocalConfiguration.current.locales[0].language == "ru"
    // Логотипы многокрасочные: tint = Unspecified, чтобы Icon не перекрашивал
    // vector текущим цветом контента. Пропорции задаются aspectRatio по
    // исходному viewBox: intrinsic у vector фиксирован 24×24dp и ширину
    // иначе сплющивает.
    val noTint = Color.Unspecified
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        when (provider) {
            CaldavProvider.YANDEX -> {
                // Логотип в двух слоях с общим viewport: фиксированный красный
                // глиф «Я» + буквы, красящиеся цветом темы. Роль dialogContent:
                // логотип показан внутри диалога подключения, у которой в
                // каждой теме подобран свой цвет контента (у тёмных тем фон
                // диалога тёмный, у светлых и «Осени» — светлый).
                Box(
                    modifier = Modifier
                        .height(16.dp)
                        .aspectRatio(if (isRussian) 745f / 215f else 789f / 190f),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isRussian) R.drawable.ic_yandex_ru else R.drawable.ic_yandex_en,
                        ),
                        contentDescription = stringResource(R.string.sync_provider_yandex),
                        tint = noTint,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Icon(
                        painter = painterResource(
                            if (isRussian) R.drawable.ic_yandex_ru_letters else R.drawable.ic_yandex_en_letters,
                        ),
                        contentDescription = null,
                        tint = AppTheme.colors.dialogContent,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_ya_cal),
                    contentDescription = null,
                    tint = noTint,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(20.dp),
                )
            }

            CaldavProvider.GOOGLE -> {
                Icon(
                    painter = painterResource(R.drawable.ic_google_full),
                    contentDescription = stringResource(R.string.sync_provider_google),
                    tint = noTint,
                    modifier = Modifier
                        .height(20.dp)
                        .aspectRatio(140f / 44f)
                        // Глиф «Google» прижат к верху viewBox (снизу ~10 ед.
                        // пустоты) — опускаю, чтобы надпись сидела по центру
                        // строки рядом с радио и иконкой календаря.
                        .offset(y = 2.dp),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_google_cal),
                    contentDescription = null,
                    tint = noTint,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(24.dp),
                )
            }
        }
    }
}

/** Подпись отказа формы: типизированный вид из [CaldavErrorKind]. */
@Composable
private fun CaldavAddErrorText(state: CaldavAddState) {
    // Пока ошибки нет — и подписи нет: оба шага формы вызывают функцию
    // безусловно, свежая форма приходит с error = null.
    val kind = state.error ?: return
    Text(
        text = when (kind) {
            CaldavErrorKind.NETWORK -> stringResource(R.string.sync_error_network)
            CaldavErrorKind.AUTH -> stringResource(R.string.sync_error_auth)
            CaldavErrorKind.NO_CALENDARS -> stringResource(R.string.sync_error_no_calendars)
            CaldavErrorKind.CONSENT -> stringResource(R.string.sync_consent_needed)
            CaldavErrorKind.OTHER -> stringResource(R.string.sync_error_other, state.errorMessage.orEmpty())
        },
        style = MaterialTheme.typography.bodySmall,
        // Один источник цвета ошибок — AppColors.errorAccent (он же цвет
        // звёздочки обязательного поля; в тёмной теме — Red).
        color = AppTheme.colors.errorAccent,
    )
}

/**
 * Тумблер защиты «Документов». Любая смена — только через системное
 * подтверждение разблокировки телефона: иначе на разблокированном
 * телефоне чужой отключил бы защиту одним движением. Если блокировка
 * экрана не настроена, защищать нечем — подсказка тостом.
 */
@Composable
private fun DocumentsLockSwitch(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    // Куда переключить тумблер после подтверждения; null — запроса нет.
    var pendingLockChange by remember { mutableStateOf<Boolean?>(null) }
    val startVerification = rememberDeviceCredentialVerifier(
        title = stringResource(R.string.documents_lock_prompt_title),
        onResult = { confirmed ->
            val target = pendingLockChange
            pendingLockChange = null
            if (confirmed && target != null) {
                viewModel.applyDocumentsLockEnabled(target)
            }
        },
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.documents_lock_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.documents_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = uiState.documentsLockEnabled,
            onCheckedChange = { enabled ->
                if (DeviceCredential.isAvailable(context)) {
                    pendingLockChange = enabled
                    startVerification()
                } else {
                    Toast.makeText(
                        context,
                        R.string.documents_lock_unavailable,
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }
}

private fun formatDateTime(millis: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(millis)

/** «09:00» из минут от полуночи. Локаль фиксирована — разрядность и разделитель стабильны. */
private fun formatReminderTime(minutes: Int): String = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

// ── Вкладки настроек ──

/** Вкладка «Персонализация»: шрифт, тема, язык, настройка разделов заметок. */
@Composable
private fun PersonalizationTab(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    SectionTitle(stringResource(R.string.font_label))
    AppDropdown(
        label = stringResource(R.string.font_label),
        selectedLabel = uiState.selectedFont.displayName,
        options = AppFont.entries.toList(),
        optionText = { font ->
            Text(
                text = font.displayName,
                fontFamily = font.fontFamily,
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        onSelect = { viewModel.applyFont(it) },
        onDarkBackground = true,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(R.string.theme_label))
    AppDropdown(
        label = stringResource(R.string.theme_label),
        selectedLabel = stringResource(uiState.selectedTheme.labelRes),
        options = ThemeKind.entries.toList(),
        optionText = { theme ->
            Text(
                text = stringResource(theme.labelRes),
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        onSelect = { viewModel.applyTheme(it) },
        onDarkBackground = true,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(24.dp))
    // Язык: «Как в системе» или явный выбор (пересоздаёт экран).
    AppDropdown(
        label = stringResource(R.string.language_label),
        selectedLabel = stringResource(uiState.selectedLanguage.labelRes),
        options = AppLanguage.entries.toList(),
        optionText = { language ->
            Text(
                text = stringResource(language.labelRes),
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        onSelect = { viewModel.applyLanguage(it) },
        onDarkBackground = true,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(24.dp))
    // Порядок и видимость разделов заметок — тоже про внешний вид интерфейса.
    AppTextButton(
        onClick = { viewModel.openSectionsDialog() },
        textRes = R.string.sections_button,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Вкладка «Календарь»: напоминания, чистки и подключённые синхронизации. */
@Composable
private fun CalendarTab(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    notificationsBlocked: Boolean,
    notificationPermissionLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    onShowTimeDialogChange: (Boolean) -> Unit,
    onShowPastDialogChange: (Boolean) -> Unit,
    onShowClearDialogChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.reminders_switch_title),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.reminders_switch_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = uiState.remindersEnabled,
            enabled = uiState.remindersLoaded,
            onCheckedChange = { enabled ->
                viewModel.applyRemindersEnabled(enabled)
                if (enabled && Build.VERSION.SDK_INT >= 33 && notificationsBlocked) {
                    notificationPermissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS,
                    )
                }
            },
        )
    }
    if (uiState.remindersEnabled && notificationsBlocked) {
        Text(
            text = stringResource(R.string.reminders_blocked_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Spacer(modifier = Modifier.height(12.dp))
    AppButton(
        onClick = { onShowTimeDialogChange(true) },
        enabled = uiState.remindersEnabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(
                R.string.reminders_time_value,
                formatReminderTime(uiState.reminderTimeMinutes),
            ),
        )
    }
    if (uiState.remindersEnabled) {
        Text(
            text = stringResource(R.string.reminders_battery_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Spacer(modifier = Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextButton(
            onClick = { onShowPastDialogChange(true) },
            textRes = R.string.delete_past,
            modifier = Modifier.weight(1f),
        )
        AppTextButton(
            onClick = { onShowClearDialogChange(true) },
            textRes = R.string.clear_calendar,
            modifier = Modifier.weight(1f),
        )
    }

    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(R.string.sync_section))
    CaldavSyncSection(viewModel)
}

/** Вкладка «Безопасность»: защита раздела «Документы» биометрией/кодом. */
@Composable
private fun SecurityTab(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    DocumentsLockSwitch(uiState, viewModel)
}

/** Вкладка «Данные»: использование хранилища, резервные копии — экспорт и импорт. */
@Composable
private fun DataTab(
    uiState: SettingsUiState,
    storageUsage: StorageUsage?,
    exportLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    importLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    viewModel: SettingsViewModel,
) {
    // Пересчёт на каждое открытие вкладки: файлы меняются в любое время
    // (фото, бэкапы, DataStore), а Flow на размерах каталогов не построить.
    LaunchedEffect(Unit) { viewModel.refreshStorageUsage() }

    SectionTitle(stringResource(R.string.storage_section))
    StorageUsageCard(usage = storageUsage)

    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(R.string.backup_section))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextButton(
            onClick = {
                exportLauncher.launch("tnote-backup-${LocalDate.now()}.zip")
            },
            textRes = R.string.backup_export,
            enabled = !uiState.isBackupBusy,
            modifier = Modifier.weight(1f),
        )
        AppTextButton(
            onClick = {
                importLauncher.launch(
                    arrayOf("application/zip", "application/octet-stream"),
                )
            },
            textRes = R.string.backup_restore,
            enabled = !uiState.isBackupBusy,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Вкладка «Приложение»: проверка обновлений, версия и ссылки. */
@Composable
private fun AppTab(updateViewModel: UpdateViewModel) {
    val context = LocalContext.current
    val resources = LocalResources.current
    AppTextButton(
        onClick = updateViewModel::checkManually,
        textRes = R.string.update_check_button,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = remember(context) {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            resources.getString(
                R.string.app_version,
                info.versionName ?: "?",
                PackageInfoCompat.getLongVersionCode(info),
            )
        },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(24.dp))
    SectionTitle(stringResource(R.string.settings_links_section))
    // Политика конфиденциальности: язык страницы подставляется по языку
    // приложения (?lang=); страница без параметра выбирает язык сама.
    AppTextButton(
        onClick = { openUrl(context, privacyPolicyUrl(context)) },
        textRes = R.string.settings_privacy_policy,
        modifier = Modifier.fillMaxWidth(),
    )
    AppTextButton(
        onClick = { openUrl(context, updateViewModel.storePageUrl()) },
        textRes = R.string.settings_rustore_page,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Открывает [url] в браузере; без браузера на устройстве — молча. */
private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

/**
 * Ссылка на политику конфиденциальности. Язык — тот, что применён к
 * приложению: явный выбор в настройках или язык системы, если выбран
 * «Как в системе». Для языков вне ru/en/es параметр не ставится —
 * страница сама выбирает язык по языку браузера.
 */
private fun privacyPolicyUrl(context: Context): String {
    val appLocales = AppCompatDelegate.getApplicationLocales()
    val language = if (appLocales.isEmpty) {
        context.resources.configuration.locales[0].language
    } else {
        appLocales[0]?.language.orEmpty()
    }
    return if (language in SUPPORTED_POLICY_LANGUAGES) {
        "$PRIVACY_POLICY_URL?lang=$language"
    } else {
        PRIVACY_POLICY_URL
    }
}

private const val PRIVACY_POLICY_URL = "https://taurlom.github.io/T-Note/privacy.html"

/** Языки, на которых переведена политика конфиденциальности. */
private val SUPPORTED_POLICY_LANGUAGES = setOf("ru", "en", "es")
