package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AntiqueAtlasDivider
import ru.taurlom.tnote.presentation.theme.AppTheme
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.antiqueCompass
import ru.taurlom.tnote.presentation.theme.antiqueWoodHeader

/**
 * Шапка главного экрана: логотип и название приложения на фоне экрана
 * (в отличие от [AppTopBar] — без панели-контейнера).
 *
 * Цвета — ролей темы [AppTheme.colors.brandLogo] и `brandTitle`, поэтому
 * в каждой теме шапка своя.
 */
@Composable
fun AppBrandHeader(
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.app_name),
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (LocalAntiqueAtlas.current) {
        Column(modifier.antiqueWoodHeader().statusBarsPadding().fillMaxWidth()) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.align(Alignment.CenterEnd)
                        .padding(end = 94.dp)
                        .size(88.dp)
                        .antiqueCompass(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(start = 16.dp, end = 6.dp),
                ) {
                    BrandLogo(Modifier.size(52.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.colors.brandTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    actions()
                }
            }
            AntiqueAtlasDivider(Modifier.padding(horizontal = 14.dp))
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
    ) {
        BrandLogo(Modifier.size(44.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.brandTitle,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
private fun BrandLogo(modifier: Modifier) {
    Icon(
        painter = painterResource(R.drawable.logo_vector),
        contentDescription = null,
        tint = AppTheme.colors.brandLogo,
        modifier = modifier,
    )
}
