package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AntiqueAtlasDivider
import ru.taurlom.tnote.presentation.theme.AntiquePaperShape
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.antiqueDialogMap

/**
 * Базовый диалог приложения: фон и форма из дизайн-системы, заголовок
 * единого стиля с крестиком закрытия в правом верхнем углу, контент —
 * скроллируемая колонка с едиными отступами.
 *
 * Крестик вызывает [onDismissRequest] — то же самое, что «Отмена» ранее:
 * диалог убирается из композиции, все введённые в нём значения (remember-состояние)
 * сбрасываются.
 */
@Composable
fun AppDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    text: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val atlas = LocalAntiqueAtlas.current
    val shape = if (atlas) AntiquePaperShape else MaterialTheme.shapes.small
    val frame = modifier.border(1.dp, AppTheme.colors.dialogBorder, shape)
    AlertDialog(
        onDismissRequest = onDismissRequest,
        // Контур role-цветом dialogBorder: в тёмной теме диалог красят цветом
        // фона экрана, и без рамки он сливается с подложкой; в светлых темах
        // роль прозрачна, и рамки нет.
        modifier = if (atlas) frame.clip(shape).antiqueDialogMap() else frame,
        containerColor = if (atlas) Color.Transparent else AppTheme.colors.dialogContainer,
        textContentColor = if (atlas) AppTheme.colors.dialogContent else AlertDialogDefaults.textContentColor,
        shape = shape,
        title = {
            Column {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        color = AppTheme.colors.dialogTitle,
                        fontFamily = if (atlas) FontFamily.Serif else null,
                        // Отступ справа, чтобы заголовок не залезал под крестик.
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(end = 40.dp),
                    )
                    IconButton(
                        onClick = onDismissRequest,
                        // Сдвигаем 48-dp зону касания: край иконки встаёт на линию контента.
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 13.dp, y = (-13).dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.close),
                            tint = AppTheme.colors.dialogTitle,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (atlas) AntiqueAtlasDivider(Modifier.padding(top = 4.dp))
            }
        },
        text = text?.let {
            {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = it,
                )
            }
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}
