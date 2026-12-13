package ru.taurlom.tnote.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.TNoteTheme

/**
 * Основная filled-кнопка — единственный источник стиля для всех кнопок приложения.
 *
 * Форма берётся из [MaterialTheme.shapes] (бренд: угол 3.dp), палитра — из
 * ролей дизайн-системы.
 */
@Composable
fun AppButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppTheme.colors.buttonContainer,
            contentColor = AppTheme.colors.buttonContent,
            disabledContainerColor = AppTheme.colors.buttonDisabledContainer,
            disabledContentColor = AppTheme.colors.buttonDisabledContent,
        ),
        content = content,
    )
}

/** Кнопка «Сохранить» — самая частая в диалогах. */
@Composable
fun AppSaveButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Text(stringResource(R.string.save))
    }
}

/** Кнопка с текстовым id ресурса (например «Удалить», «Применить»). */
@Composable
fun AppTextButton(onClick: () -> Unit, @StringRes textRes: Int, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        Text(stringResource(textRes))
    }
}

/** Контурная кнопка диалогов: текст, иконка и контур — [AppColors.outlinedButtonContent]
 * и [AppColors.outlinedButtonBorder] (в тёмной теме — Gold). */
@Composable
fun AppOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppTheme.colors.outlinedButtonContent),
        border = BorderStroke(1.dp, AppTheme.colors.outlinedButtonBorder),
        content = content,
    )
}

/** Плавающая кнопка «Добавить» — единый стиль для всех разделов. */
@Composable
fun AppFab(onClick: () -> Unit, @StringRes contentDescriptionRes: Int, modifier: Modifier = Modifier) {
    val antiqueAtlas = LocalAntiqueAtlas.current
    FloatingActionButton(
        onClick = onClick,
        modifier = if (antiqueAtlas) {
            modifier.size(66.dp).paint(
                painterResource(R.drawable.antique_atlas_seal),
                sizeToIntrinsics = false,
                contentScale = ContentScale.Fit,
            )
        } else {
            modifier
        },
        shape = if (antiqueAtlas) CircleShape else MaterialTheme.shapes.small,
        containerColor = if (antiqueAtlas) Color.Transparent else AppTheme.colors.fabContainer,
        contentColor = AppTheme.colors.fabContent,
        elevation = if (antiqueAtlas) {
            FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
        } else {
            FloatingActionButtonDefaults.elevation()
        },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = stringResource(contentDescriptionRes),
            modifier = Modifier.size(28.dp),
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// Previews — все варианты кнопок в одной панели
// ═══════════════════════════════════════════════════════════════════════

@Preview(showBackground = true)
@Composable
private fun AppButtonPreview() {
    TNoteTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppButton(onClick = {}) { Text("Обычная") }
            AppButton(onClick = {}, enabled = false) { Text("Заблокирована") }
            AppSaveButton(onClick = {})
            AppFab(onClick = {}, contentDescriptionRes = R.string.add_task)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AppTextAndOutlinedButtonPreview() {
    TNoteTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppTextButton(onClick = {}, textRes = R.string.save, modifier = Modifier.fillMaxWidth())
            AppTextButton(onClick = {}, textRes = R.string.delete, enabled = false, modifier = Modifier.fillMaxWidth())
            AppOutlinedButton(onClick = {}) { Text("Контурная") }
        }
    }
}
