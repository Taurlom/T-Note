package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AntiqueAtlasDivider
import ru.taurlom.tnote.presentation.theme.AppTheme

/**
 * Шапка раздела главной панели: у первого по настройке раздела — бренд-шапка
 * с логотипом и названием; у остальных — обычный [AppTopBar] с названием.
 *
 * Вторичные действия раздела живут в меню ⋮ ([SectionMenu]), чтобы не плодить
 * иконки в шапке: «Загрузить список» (импорт `.tnote`) — только у раздела
 * «Списки» ([onImportLists], диалог подтверждения живёт в AppNavigation),
 * «Архив» — тоже только у «Списков» ([onArchiveClick]). Если не передано
 * ни одного действия, меню ⋮ не показывается вовсе.
 *
 * [onSearchClick] открывает режим поиска раздела (см. [SearchTopBar]) —
 * кнопка 🔍 показывается только если колбэк передан. В календаре поиска пока
 * нет (кандидат на будущее: фильтр событий/заметок по тексту), поэтому он
 * колбэк не передаёт и иконку не получает.
 *
 * [onSyncClick] — ручная синхронизация CalDAV из шапки (иконка ⇄): календарь
 * передаёт её, когда подписка подключена; остальным разделам кнопка не нужна.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionTopBar(
    title: String,
    showBrandHeader: Boolean,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    onSyncClick: (() -> Unit)? = null,
    onImportLists: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onArchiveClick: (() -> Unit)? = null,
    overAntiqueMap: Boolean = false,
) {
    val menuActions: @Composable () -> Unit = {
        if (onImportLists != null || onArchiveClick != null) {
            SectionMenu(
                onImportLists = onImportLists,
                onArchiveClick = onArchiveClick,
                iconTint = if (showBrandHeader) AppTheme.colors.brandTitle else null,
            )
        }
    }
    if (showBrandHeader) {
        // Название раздела у первого не показываем: бренд-шапка — это
        // логотип и «T-Note», имя раздела своё у обычной шапки.
        AppBrandHeader(
            actions = {
                if (onSyncClick != null) {
                    IconButton(onClick = onSyncClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sync),
                            contentDescription = stringResource(R.string.sync_refresh),
                            tint = AppTheme.colors.brandTitle,
                        )
                    }
                }
                if (onSearchClick != null) {
                    IconButton(onClick = onSearchClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = stringResource(R.string.search),
                            tint = AppTheme.colors.brandTitle,
                        )
                    }
                }
                menuActions()
            },
        )
    } else {
        val topBar: @Composable () -> Unit = {
            AppTopBar(
                title = title,
                scrollBehavior = scrollBehavior,
                transparentContainer = overAntiqueMap,
                actions = {
                    if (onSyncClick != null) {
                        IconButton(onClick = onSyncClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_sync),
                                contentDescription = stringResource(R.string.sync_refresh),
                            )
                        }
                    }
                    if (onSearchClick != null) {
                        IconButton(onClick = onSearchClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = stringResource(R.string.search),
                            )
                        }
                    }
                    menuActions()
                },
            )
        }
        if (overAntiqueMap) {
            Column {
                topBar()
                AntiqueAtlasDivider(Modifier.padding(horizontal = 14.dp))
            }
        } else {
            topBar()
        }
    }
}

/** Available section actions share their appearance with attachment menus. */
@Composable
private fun SectionMenu(onImportLists: (() -> Unit)?, onArchiveClick: (() -> Unit)?, iconTint: Color? = null) {
    val importTitle = stringResource(R.string.load_list)
    val archiveTitle = stringResource(R.string.archive_title)
    AppButtonMenu(
        iconTint = iconTint ?: AppTheme.colors.appBarContent,
        actions = buildList {
            onImportLists?.let { add(AppMenuAction(importTitle, R.drawable.ic_file_download, onClick = it)) }
            onArchiveClick?.let { add(AppMenuAction(archiveTitle, R.drawable.ic_inventory_2, onClick = it)) }
        },
    )
}
