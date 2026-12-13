package ru.taurlom.tnote.presentation.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import kotlin.math.sin

internal val AntiquePaperShape = RoundedCornerShape(7.dp)

/** A deckle-edged sheet; the native field keeps its label inside this silhouette. */
@Composable
internal fun Modifier.antiqueFieldPaper(focused: Boolean = false, showCompass: Boolean = false): Modifier {
    if (!LocalAntiqueAtlas.current) return this
    val paper = painterResource(R.drawable.antique_atlas_paper)
    val compass = if (showCompass) painterResource(R.drawable.antique_atlas_compass) else null
    val surface = AtlasTheme.colorScheme.surface
    val focusColor = AppTheme.colors.fieldBorder
    return drawWithCache {
        val inset = 3.dp.toPx()
        val tooth = 1.dp.toPx()
        val width = (size.width - inset * 2).coerceAtLeast(0f)
        val height = (size.height - inset * 2).coerceAtLeast(0f)
        val outline = Path().apply {
            moveTo(inset + 3.dp.toPx(), inset)
            fun edge(x: Float, y: Float, dx: Float, dy: Float, length: Float, seed: Int) {
                val steps = (length / 2.dp.toPx()).toInt().coerceAtLeast(1)
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val ripple = sin((i + seed) * 0.53f) * tooth + sin((i + seed) * 0.19f) * tooth * 0.7f
                    lineTo(x + dx * t - dy.signum() * ripple, y + dy * t + dx.signum() * ripple)
                }
            }
            edge(inset, inset, width, 0f, width, 3)
            edge(size.width - inset, inset, 0f, height, height, 11)
            edge(size.width - inset, size.height - inset, -width, 0f, width, 7)
            edge(inset, size.height - inset, 0f, -height, height, 19)
            close()
        }
        val aging = Brush.horizontalGradient(
            0f to AntiqueLine.copy(alpha = 0.24f),
            0.035f to Color.Transparent,
            0.965f to Color.Transparent,
            1f to AntiqueLine.copy(alpha = 0.24f),
        )
        onDrawWithContent {
            translate(top = 2.dp.toPx()) {
                for (spread in 6 downTo 1) {
                    drawPath(outline, AntiqueInk.copy(alpha = 0.025f), style = Stroke(spread.dp.toPx()))
                }
            }
            clipPath(outline) {
                drawRect(surface)
                with(paper) { draw(size, alpha = 0.24f) }
                drawRect(aging)
                if (compass != null) {
                    val edge = 52.dp.toPx().coerceAtMost(size.minDimension * 0.25f)
                    translate(size.width - edge - 10.dp.toPx(), size.height - edge - 10.dp.toPx()) {
                        with(compass) { draw(Size(edge, edge), alpha = 0.14f) }
                    }
                }
            }
            drawPath(
                outline,
                if (focused) focusColor.copy(alpha = 0.85f) else AntiqueLine.copy(alpha = 0.40f),
                style = Stroke(if (focused) 1.dp.toPx() else 0.5.dp.toPx()),
            )
            drawContent()
        }
    }
}

private fun Float.signum(): Float = when {
    this > 0f -> 1f
    this < 0f -> -1f
    else -> 0f
}

/** Draw behind the entire header, including its status-bar inset, without affecting measurement. */
@Composable
internal fun Modifier.antiqueWoodHeader(): Modifier {
    val wood = painterResource(R.drawable.antique_atlas_header_wood)
    return drawWithCache {
        onDrawWithContent {
            // Fit the full board so its fine lower bevel survives different header heights.
            with(wood) { draw(size) }
            drawContent()
        }
    }
}

@Composable
internal fun Modifier.antiqueMap(showShip: Boolean): Modifier {
    val map = painterResource(R.drawable.antique_atlas_map)
    val ship = if (showShip) painterResource(R.drawable.antique_atlas_ship) else null
    val mapAlpha = if (showShip) 0.68f else 0.28f
    return drawWithCache {
        val scale = ContentScale.Crop.computeScaleFactor(map.intrinsicSize, size)
        val mapSize = Size(map.intrinsicSize.width * scale.scaleX, map.intrinsicSize.height * scale.scaleY)
        val width = minOf(size.width * 0.57f, size.height * 0.40f, 290.dp.toPx())
        val shipSize = ship?.intrinsicSize?.let { Size(width, width * it.height / it.width) }
        val left = if (layoutDirection == LayoutDirection.Ltr) 4.dp.toPx() else size.width - width - 4.dp.toPx()
        onDrawWithContent {
            drawRect(AtlasTheme.colorScheme.background)
            // Crop scales the map beyond the page bounds. Clip only the artwork so
            // a prefetched pager page cannot paint over the current page's controls.
            clipRect {
                translate((size.width - mapSize.width) / 2f, (size.height - mapSize.height) / 2f) {
                    with(map) { draw(mapSize, alpha = mapAlpha) }
                }
                if (ship != null && shipSize != null) {
                    translate(left = left, top = size.height - shipSize.height - 5.dp.toPx()) {
                        with(ship) { draw(shipSize, alpha = 0.74f) }
                    }
                }
            }
            drawContent()
        }
    }
}

@Composable
internal fun Modifier.antiqueDialogMap(): Modifier {
    val map = painterResource(R.drawable.antique_atlas_map)
    val compass = painterResource(R.drawable.antique_atlas_compass)
    val land = AppTheme.colors.dialogContainer
    val line = AppTheme.colors.dialogBorder
    return drawWithCache {
        val scale = ContentScale.Crop.computeScaleFactor(map.intrinsicSize, size)
        val mapSize = Size(map.intrinsicSize.width * scale.scaleX, map.intrinsicSize.height * scale.scaleY)
        val veil = Brush.horizontalGradient(
            0f to land.copy(alpha = 0.16f),
            0.16f to land.copy(alpha = 0.78f),
            0.50f to land.copy(alpha = 0.88f),
            0.84f to land.copy(alpha = 0.78f),
            1f to land.copy(alpha = 0.16f),
        )
        val compassSize = 66.dp.toPx().coerceAtMost(size.minDimension / 2f)
        val inset = 5.dp.toPx()
        val compassLeft = if (layoutDirection == LayoutDirection.Ltr) 8.dp.toPx() else size.width - compassSize - 8.dp.toPx()
        onDrawWithContent {
            drawRect(land)
            translate((size.width - mapSize.width) / 2, (size.height - mapSize.height) / 2) {
                with(map) { draw(mapSize, alpha = 0.62f) }
            }
            drawRect(veil)
            translate(compassLeft, size.height - compassSize - 8.dp.toPx()) {
                with(compass) { draw(Size(compassSize, compassSize), alpha = 0.31f) }
            }
            if (size.minDimension > inset * 2f) {
                drawRoundRect(
                    color = line.copy(alpha = 0.68f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                    style = Stroke(1.dp.toPx()),
                )
                for (x in listOf(inset, size.width - inset)) {
                    for (y in listOf(inset, size.height - inset)) {
                        drawCircle(line, radius = 1.5.dp.toPx(), center = Offset(x, y))
                    }
                }
            }
            drawContent()
        }
    }
}

@Composable
internal fun Modifier.antiquePaper(tint: Color = Color.Transparent): Modifier {
    val paper = painterResource(R.drawable.antique_atlas_paper)
    // A draw-only texture must not change the measured height of cards or the bottom bar.
    return drawWithCache {
        onDrawWithContent {
            drawRect(AntiqueCard)
            with(paper) { draw(size, alpha = 0.50f) }
            if (tint != Color.Transparent) drawRect(tint)
            drawContent()
        }
    }
}

@Composable
internal fun Modifier.antiqueCardEngraving(id: Long): Modifier {
    val resource = when ((id and 3L).toInt()) {
        1 -> R.drawable.antique_atlas_mountains
        2 -> R.drawable.antique_atlas_lighthouse
        3 -> R.drawable.antique_atlas_seagull
        else -> R.drawable.antique_atlas_ship
    }
    val engraving = painterResource(resource)
    return drawWithCache {
        val ratio = engraving.intrinsicSize.width / engraving.intrinsicSize.height
        val width = minOf(size.width * 0.36f, size.height * 0.84f * ratio, 152.dp.toPx())
        val imageSize = Size(width, width / ratio)
        val inset = minOf(79.dp.toPx(), size.width * 0.26f)
        val left = if (layoutDirection == LayoutDirection.Ltr) size.width - width - inset else inset
        onDrawWithContent {
            translate(left, (size.height - imageSize.height) / 2f) {
                with(engraving) { draw(imageSize, alpha = 0.34f) }
            }
            drawContent()
        }
    }
}

@Composable
internal fun Modifier.antiqueCompass(): Modifier = paint(
    painterResource(R.drawable.antique_atlas_compass),
    sizeToIntrinsics = false,
    alignment = Alignment.Center,
    contentScale = ContentScale.Fit,
    alpha = 0.50f,
)

@Composable
internal fun AntiqueAtlasDivider(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val cx = center.x
        val cy = center.y
        val radius = 6.dp.toPx()
        val color = AntiqueLine.copy(alpha = 0.80f)
        val path = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + radius * 0.24f, cy - radius * 0.24f)
            lineTo(cx + radius, cy)
            lineTo(cx + radius * 0.24f, cy + radius * 0.24f)
            lineTo(cx, cy + radius)
            lineTo(cx - radius * 0.24f, cy + radius * 0.24f)
            lineTo(cx - radius, cy)
            lineTo(cx - radius * 0.24f, cy - radius * 0.24f)
            close()
        }
        drawLine(color, Offset(0f, cy), Offset(cx - radius, cy), strokeWidth = 1.dp.toPx())
        drawLine(color, Offset(cx + radius, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
        drawPath(path, color)
        drawCircle(AntiqueCard, radius = 1.dp.toPx())
    }
}
