package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.domain.model.Category
import ru.taurlom.tnote.domain.model.ThemeKind
import ru.taurlom.tnote.presentation.theme.AntiqueLine
import ru.taurlom.tnote.presentation.theme.AntiquePaperShape
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.TNoteTheme
import ru.taurlom.tnote.presentation.theme.antiqueCardEngraving
import ru.taurlom.tnote.presentation.theme.antiquePaper

@Composable
fun CategoryCard(category: Category, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val antiqueAtlas = LocalAntiqueAtlas.current
    val categoryColor = Color(category.color)
    val background = if (antiqueAtlas) {
        Modifier.shadow(3.dp, AntiquePaperShape)
            .clip(AntiquePaperShape)
            .antiquePaper(categoryColor.copy(alpha = 0.08f))
            .antiqueCardEngraving(category.id)
            .border(1.dp, AntiqueLine.copy(alpha = 0.65f), AntiquePaperShape)
    } else {
        Modifier.clip(MaterialTheme.shapes.small).background(categoryColor.copy(alpha = 0.15f))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(background)
            .clickable(onClick = onClick)
            .then(
                if (antiqueAtlas) {
                    Modifier.heightIn(min = 70.dp).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                } else {
                    Modifier.padding(16.dp)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = if (antiqueAtlas) Modifier.weight(1f).padding(end = 4.dp) else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(categoryColor),
            )
            Text(
                text = category.name,
                style = if (antiqueAtlas) {
                    MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif)
                } else {
                    MaterialTheme.typography.titleMedium
                },
                maxLines = if (antiqueAtlas) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onEdit) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit),
                    tint = AppTheme.colors.actionIcon,
                )
            }
            if (antiqueAtlas) {
                Box(Modifier.size(width = 1.dp, height = 28.dp).background(AntiqueLine.copy(alpha = 0.42f)))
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

/**
 * Карточка списка в архиве: тот же визуал, что у [CategoryCard], но вместо
 * «изменить/удалить» — «вернуть из архива» и «удалить навсегда».
 */
@Composable
fun ArchiveCategoryCard(category: Category, onRestore: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(Color(category.color).copy(alpha = 0.15f))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(Color(category.color)),
            )
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row {
            IconButton(onClick = onRestore) {
                Icon(
                    painter = painterResource(R.drawable.ic_unarchive),
                    contentDescription = stringResource(R.string.restore),
                    tint = AppTheme.colors.actionIcon,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.delete_forever),
                    tint = AppTheme.colors.actionIcon,
                )
            }
        }
    }
}

// ── Previews ──

private val previewCategory = Category(
    id = 1,
    name = "Продукты",
    color = Category.DEFAULT_COLOR,
    position = 0,
)

@Preview(showBackground = true, name = "Категория")
@Composable
private fun CategoryCardPreview() {
    TNoteTheme {
        CategoryCard(
            category = previewCategory,
            onClick = {},
            onEdit = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Другой цвет")
@Composable
private fun CategoryCardBluePreview() {
    TNoteTheme {
        CategoryCard(
            category = previewCategory.copy(name = "Работа", color = 0xFF42A5F5),
            onClick = {},
            onEdit = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Атлас", widthDp = 360)
@Composable
private fun AntiqueAtlasCategoryCardPreview() {
    TNoteTheme(theme = ThemeKind.ATLAS) {
        CategoryCard(
            category = previewCategory,
            onClick = {},
            onEdit = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true, name = "Архив")
@Composable
private fun ArchiveCategoryCardPreview() {
    TNoteTheme {
        ArchiveCategoryCard(
            category = previewCategory.copy(name = "Старый список"),
            onRestore = {},
            onDelete = {},
        )
    }
}
