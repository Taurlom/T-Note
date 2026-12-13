package ru.taurlom.tnote.presentation.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AntiqueAtlasDivider
import ru.taurlom.tnote.presentation.theme.AntiqueLine
import ru.taurlom.tnote.presentation.theme.AntiquePaperShape
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.TNoteTheme
import ru.taurlom.tnote.presentation.theme.antiquePaper

sealed class BottomNavItem(
    /** Стабильный идентификатор для настроек видимости/порядка. */
    val id: String,
    @DrawableRes val iconRes: Int,
    @StringRes val contentDescriptionRes: Int,
) {
    data object Calendar : BottomNavItem(
        "calendar",
        R.drawable.ic_calendar_month,
        R.string.bottom_nav_calendar,
    )

    data object Documents : BottomNavItem(
        "documents",
        R.drawable.ic_article_person,
        R.string.bottom_nav_documents,
    )

    data object Notes : BottomNavItem(
        "notes",
        R.drawable.ic_contract_edit,
        R.string.bottom_nav_notes,
    )

    data object Settings : BottomNavItem(
        "settings",
        R.drawable.ic_settings,
        R.string.bottom_nav_settings,
    )

    data object Categories : BottomNavItem(
        "categories",
        R.drawable.ic_list_alt,
        R.string.bottom_nav_categories,
    )

    companion object {
        /**
         * Разделы, доступные для скрытия и перетаскивания, в порядке
         * по умолчанию. «Настройки» не участвуют: без них приложение
         * теряет доступ к себе.
         */
        val toggleable: List<BottomNavItem>
            get() = listOf(Categories, Notes, Calendar, Documents)

        /**
         * Порядок страниц пейджера из сохранённого списка id: пустой или
         * null — порядок по умолчанию; незнакомые id (после отката версии)
         * игнорируются; «Настройки» всегда в конце. Хранится только видимая
         * часть — её порядок и есть порядок в баре.
         */
        fun itemsFor(visibleIds: List<String>?): List<BottomNavItem> {
            val known = toggleable.associateBy { it.id }
            val visible = if (visibleIds.isNullOrEmpty()) {
                toggleable
            } else {
                visibleIds.mapNotNull { known[it] }
            }
            // Скрыть последний раздел нельзя, но повреждённый список не должен
            // оставить бар без страниц.
            return (if (visible.isEmpty()) toggleable else visible) + Settings
        }
    }
}

/**
 * Нижняя навигационная панель разделов.
 *
 * Живёт внутри экрана разделов ([ru.taurlom.tnote.presentation.navigation.Routes.MAIN]),
 * поэтому на drill-down экранах (список задач, документ) её просто не видно,
 * а сама панель не пересоздаётся при переключении страниц пейджера.
 */
@Composable
fun BottomNavBar(
    items: List<BottomNavItem>,
    selectedItem: BottomNavItem?,
    onItemSelected: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val antiqueAtlas = LocalAntiqueAtlas.current
    if (antiqueAtlas) {
        Box(
            modifier.fillMaxWidth().antiquePaper().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            NavigationBar(
                modifier = Modifier.height(60.dp)
                    .clip(AntiquePaperShape)
                    .antiquePaper()
                    .border(1.dp, AntiqueLine.copy(alpha = 0.74f), AntiquePaperShape),
                containerColor = Color.Transparent,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                items.forEachIndexed { index, item ->
                    if (index != 0) {
                        Box(
                            Modifier.align(Alignment.CenterVertically)
                                .width(1.dp).height(25.dp).background(AntiqueLine.copy(alpha = 0.58f)),
                        )
                    }
                    BottomNavEntry(item, selectedItem == item, onItemSelected)
                }
            }
            AntiqueAtlasDivider(Modifier.align(Alignment.TopCenter).padding(horizontal = 9.dp))
            AntiqueAtlasDivider(Modifier.align(Alignment.BottomCenter).padding(horizontal = 9.dp))
        }
        return
    }
    NavigationBar(
        containerColor = AppTheme.colors.bottomNavContainer,
        modifier = modifier,
    ) {
        items.forEach { item ->
            BottomNavEntry(item, selectedItem == item, onItemSelected)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BottomNavEntry(
    item: BottomNavItem,
    selected: Boolean,
    onItemSelected: (BottomNavItem) -> Unit,
) {
    NavigationBarItem(
        icon = {
            Icon(
                painter = painterResource(item.iconRes),
                contentDescription = stringResource(item.contentDescriptionRes),
            )
        },
        selected = selected,
        onClick = { onItemSelected(item) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = AppTheme.colors.bottomNavActiveIcon,
            unselectedIconColor = AppTheme.colors.bottomNavInactiveIcon,
            indicatorColor = AppTheme.colors.bottomNavIndicator,
        ),
    )
}

// ── Preview ──

@Preview(showBackground = true)
@Composable
private fun BottomNavBarPreview() {
    TNoteTheme {
        BottomNavBar(
            items = BottomNavItem.toggleable + BottomNavItem.Settings,
            selectedItem = BottomNavItem.Categories,
            onItemSelected = {},
        )
    }
}
