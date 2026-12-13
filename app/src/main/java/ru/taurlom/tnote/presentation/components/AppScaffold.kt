package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ru.taurlom.tnote.presentation.theme.LocalAntiqueAtlas
import ru.taurlom.tnote.presentation.theme.antiqueMap

/** Atlas artwork sits behind the native Scaffold slots and never changes their layout. */
@Composable
internal fun AppScaffold(
    modifier: Modifier = Modifier,
    showAtlasShip: Boolean = false,
    topBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {
    val atlas = LocalAntiqueAtlas.current
    Scaffold(
        modifier = if (atlas) modifier.antiqueMap(showShip = showAtlasShip) else modifier,
        containerColor = if (atlas) Color.Transparent else MaterialTheme.colorScheme.background,
        // The text color cannot be inferred from a transparent container.
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = topBar,
        snackbarHost = snackbarHost,
        floatingActionButton = floatingActionButton,
        contentWindowInsets = contentWindowInsets,
        content = content,
    )
}
