package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.presentation.theme.AntiqueLine
import ru.taurlom.tnote.presentation.theme.AntiquePaperShape
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.antiquePaper

@Composable
internal fun Modifier.listItemSurface(flatBackground: Color = MaterialTheme.colorScheme.surface): Modifier =
    if (LocalAntiqueAtlas.current) {
        shadow(2.dp, AntiquePaperShape)
            .clip(AntiquePaperShape)
            .antiquePaper(tint = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .border(1.dp, AntiqueLine.copy(alpha = 0.55f), AntiquePaperShape)
    } else {
        clip(MaterialTheme.shapes.small).background(flatBackground)
    }
