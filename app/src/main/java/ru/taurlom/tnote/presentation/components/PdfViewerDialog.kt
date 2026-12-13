package ru.taurlom.tnote.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.taurlom.tnote.R
import ru.taurlom.tnote.data.local.DocumentFileSaver
import ru.taurlom.tnote.domain.model.DocumentAttachment

private sealed interface PdfPageState {
    data object Loading : PdfPageState
    data class Ready(val page: PdfPageImage) : PdfPageState
    data class Failed(val passwordProtected: Boolean) : PdfPageState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PdfViewerDialog(file: DocumentAttachment, onDismiss: () -> Unit, onOpenExternal: () -> Unit) {
    val context = LocalContext.current
    var pageIndex by rememberSaveable(file.id) { mutableIntStateOf(0) }
    var retry by rememberSaveable(file.id) { mutableIntStateOf(0) }
    val targetWidth = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() * 2 }
    // Key the whole producer so a previous page cannot flash during a new render.
    key(file.id, pageIndex, targetWidth, retry) {
        val state by produceState<PdfPageState>(PdfPageState.Loading) {
            value = try {
                val page = withContext(Dispatchers.IO) {
                    readPdfPage(checkNotNull(DocumentFileSaver.resolve(context, file.relativePath)), pageIndex, targetWidth)
                }
                PdfPageState.Ready(page)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                PdfPageState.Failed(passwordProtected = true)
            } catch (_: Exception) {
                PdfPageState.Failed(passwordProtected = false)
            }
        }
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    AppTopBar(
                        title = file.displayName,
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                            }
                        },
                        actions = {
                            AppButtonMenu(listOf(AppMenuAction(stringResource(R.string.pdf_open_external), onClick = onOpenExternal)))
                        },
                    )
                },
                bottomBar = {
                    val ready = state as? PdfPageState.Ready
                    if (ready != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            IconButton(onClick = { pageIndex-- }, enabled = ready.page.pageIndex > 0) {
                                Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.pdf_previous_page))
                            }
                            Text(stringResource(R.string.pdf_page_count, ready.page.pageIndex + 1, ready.page.pageCount))
                            IconButton(onClick = { pageIndex++ }, enabled = ready.page.pageIndex + 1 < ready.page.pageCount) {
                                Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.pdf_next_page))
                            }
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).clipToBounds(), contentAlignment = Alignment.Center) {
                    when (val result = state) {
                        PdfPageState.Loading -> CircularProgressIndicator()

                        is PdfPageState.Ready -> ZoomableImage(
                            model = result.page.bitmap,
                            contentDescription = stringResource(R.string.pdf_page_count, result.page.pageIndex + 1, result.page.pageCount),
                            refreshKey = pageIndex,
                        )

                        is PdfPageState.Failed -> Column(
                            Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                stringResource(if (result.passwordProtected) R.string.pdf_password_protected else R.string.pdf_open_failed),
                            )
                            AppButton(onClick = { retry++ }) { Text(stringResource(R.string.pdf_retry)) }
                            AppButton(onClick = onOpenExternal) { Text(stringResource(R.string.pdf_open_external)) }
                        }
                    }
                }
            }
        }
    }
}
