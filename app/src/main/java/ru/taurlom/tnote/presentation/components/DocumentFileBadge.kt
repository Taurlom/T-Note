package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun DocumentFileBadge(type: DocumentFileType) {
    val color = when (type.kind) {
        DocumentFileKind.PDF -> Color(0xFFB3262E)
        DocumentFileKind.EXCEL -> Color(0xFF217346)
        DocumentFileKind.WORD -> Color(0xFF2458A6)
        DocumentFileKind.OTHER -> Color(0xFF596579)
    }
    Box(
        modifier = Modifier.size(48.dp).background(color, RoundedCornerShape(6.dp)).padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = type.extension,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontSize = if (type.extension.length > 4) 10.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
