package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.domain.model.Task
import ru.taurlom.tnote.domain.model.ThemeKind
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.TNoteTheme

@Composable
fun TaskItem(task: Task, onToggleCompletion: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current

    // Отметка — главное микродействие списка: короткая вибрация
    // подтверждает его, даже когда палец уже ушёл с экрана. LongPress —
    // единственный общесистемный тип отклика в текущем Compose UI
    // (тонкие Confirm/SegmentTick появятся со стеком 1.8+). Обработчик
    // общий для обоих путей: тапа по чекбоксу и по строке.
    fun toggleWithHaptic() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggleCompletion()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .listItemSurface()
            .clickable(onClick = ::toggleWithHaptic)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppCheckbox(
            checked = task.isCompleted,
            onCheckedChange = { toggleWithHaptic() },
            onDarkBackground = true,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
            )
            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row {
            IconButton(onClick = onEdit) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit),
                    tint = AppTheme.colors.actionIcon,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete),
                    tint = AppTheme.colors.actionIcon,
                )
            }
        }
    }
}

// ── Previews ──

private val previewTask = Task(
    id = 1,
    title = "Купить молоко и хлеб",
    description = "В магазине у дома, до 20:00",
    categoryId = 1,
    createdAt = 0L,
)

@Preview(showBackground = true, name = "Активная")
@Composable
private fun TaskItemActivePreview() {
    TNoteTheme {
        TaskItem(
            task = previewTask,
            onToggleCompletion = {},
            onEdit = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Завершённая")
@Composable
private fun TaskItemCompletedPreview() {
    TNoteTheme {
        TaskItem(
            task = previewTask.copy(isCompleted = true, description = ""),
            onToggleCompletion = {},
            onEdit = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Атлас — задачи", widthDp = 360)
@Composable
private fun AtlasTaskItemsPreview() {
    TNoteTheme(theme = ThemeKind.ATLAS) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TaskItem(task = previewTask, onToggleCompletion = {}, onEdit = {}, onDelete = {})
            TaskItem(
                task = previewTask.copy(isCompleted = true, description = ""),
                onToggleCompletion = {},
                onEdit = {},
                onDelete = {},
            )
        }
    }
}
