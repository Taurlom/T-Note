package ru.taurlom.tnote.presentation.screens.notes

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AntiqueLine
import ru.taurlom.tnote.presentation.theme.AntiquePaperShape
import ru.taurlom.tnote.presentation.theme.antiquePaper

/** A quiet reading surface: no cartographic lines underneath the text. */
@Composable
internal fun Modifier.atlasNotePaper(): Modifier = shadow(3.dp, AntiquePaperShape)
    .clip(AntiquePaperShape)
    .antiquePaper(tint = MaterialTheme.colorScheme.surface.copy(alpha = 0.87f))
    .border(1.dp, AntiqueLine.copy(alpha = 0.62f), AntiquePaperShape)
    .drawWithCache {
        val inset = 5.dp.toPx()
        val stroke = Stroke(1.dp.toPx())
        onDrawBehind {
            if (size.minDimension > inset * 2f) {
                drawRoundRect(
                    color = AntiqueLine.copy(alpha = 0.30f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                    style = stroke,
                )
            }
        }
    }

@Composable
internal fun AtlasNoteEndpiece() {
    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.CenterEnd) {
        Box(
            Modifier.size(width = 92.dp, height = 64.dp).paint(
                painterResource(R.drawable.antique_atlas_ship),
                sizeToIntrinsics = false,
                contentScale = ContentScale.Fit,
                alpha = 0.43f,
            ),
        )
    }
}
