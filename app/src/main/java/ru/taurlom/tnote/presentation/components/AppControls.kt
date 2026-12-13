package ru.taurlom.tnote.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.TNoteTheme

/**
 * Флажок. Правило дизайн-системы: на тёмном фоне — золотой (secondary),
 * в диалогах — контейнер [AppColors.chipSelectedContainer] (в тёмной теме
 * диалоги тоже тёмные, поэтому акцент общий, в светлых — их primary).
 * [uncheckedColor] переопределяется там, где стандартный приглушённый цвет
 * сливается с фоном.
 */
@Composable
fun AppCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    onDarkBackground: Boolean,
    modifier: Modifier = Modifier,
    uncheckedColor: Color = AppTheme.colors.dialogContentMuted,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = AppTheme.colors
    Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = if (onDarkBackground) {
            CheckboxDefaults.colors(
                checkedColor = scheme.secondary,
                checkmarkColor = if (LocalAntiqueAtlas.current) scheme.onSecondary else scheme.primary,
                uncheckedColor = scheme.secondary,
            )
        } else {
            CheckboxDefaults.colors(
                checkedColor = colors.chipSelectedContainer,
                checkmarkColor = colors.chipSelectedContent,
                uncheckedColor = uncheckedColor,
            )
        },
    )
}

/** Выборочный чип с иконкой — единый стиль для групп переключателей. */
@Composable
fun AppFilterChip(selected: Boolean, onClick: () -> Unit, label: String, @DrawableRes iconRes: Int, modifier: Modifier = Modifier) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
        colors = appChipColors(),
    )
}

/** Палитра чипов дизайн-системы. */
@Composable
fun appChipColors(): SelectableChipColors {
    val colors = AppTheme.colors
    return FilterChipDefaults.filterChipColors(
        selectedContainerColor = colors.chipSelectedContainer,
        selectedLabelColor = colors.chipSelectedContent,
        selectedLeadingIconColor = colors.chipSelectedContent,
        containerColor = colors.chipContainer,
        labelColor = colors.chipContent,
        iconColor = colors.chipContent,
    )
}

// ── Previews ──

@Preview(showBackground = true, name = "Чекбокс — отмечен")
@Composable
private fun AppCheckboxCheckedPreview() {
    TNoteTheme {
        AppCheckbox(checked = true, onCheckedChange = {}, onDarkBackground = true)
    }
}

@Preview(showBackground = true, name = "Чекбокс — не отмечен")
@Composable
private fun AppCheckboxUncheckedPreview() {
    TNoteTheme {
        AppCheckbox(checked = false, onCheckedChange = {}, onDarkBackground = true)
    }
}

@Preview(showBackground = true, name = "Чип — выбран")
@Composable
private fun AppFilterChipSelectedPreview() {
    TNoteTheme {
        AppFilterChip(
            selected = true,
            onClick = {},
            label = "Все",
            iconRes = R.drawable.ic_list_alt,
        )
    }
}

@Preview(showBackground = true, name = "Чип — не выбран")
@Composable
private fun AppFilterChipUnselectedPreview() {
    TNoteTheme {
        AppFilterChip(
            selected = false,
            onClick = {},
            label = "Активные",
            iconRes = R.drawable.ic_check,
        )
    }
}
