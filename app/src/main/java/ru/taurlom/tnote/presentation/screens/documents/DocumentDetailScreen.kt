package ru.taurlom.tnote.presentation.screens.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.components.AppScaffold
import ru.taurlom.tnote.presentation.components.AppTopBar
import ru.taurlom.tnote.presentation.components.ConfirmDeleteDialog
import ru.taurlom.tnote.presentation.components.DocumentFileList
import ru.taurlom.tnote.presentation.components.PhotoGalleryDialog
import ru.taurlom.tnote.presentation.components.PhotoTile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(onBackClick: () -> Unit, viewModel: DocumentDetailViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val document = uiState.document
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var galleryIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var photoVersion by remember { mutableIntStateOf(0) }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = document?.title ?: stringResource(R.string.document_detail),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (document != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.delete),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (document == null) {
            if (!uiState.isLoading) {
                Text(
                    text = stringResource(R.string.document_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                )
            }
            return@AppScaffold
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
        ) {
            Text(
                text = document.title,
                style = MaterialTheme.typography.headlineSmall,
            )

            if (document.description.isNotBlank()) {
                Text(
                    text = document.description,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            Text(
                text = stringResource(R.string.created_at, document.createdAt.formatDate()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (document.photoPaths.isNotEmpty()) {
                // Плитка по два крупных фото в ряд; ряды формируются
                // автоматически, одиночное фото последней строки не тянется
                // на всю ширину.
                document.photoPaths.chunked(2).forEachIndexed { rowIndex, rowPaths ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowPaths.forEachIndexed { colIndex, path ->
                            val index = rowIndex * 2 + colIndex
                            PhotoTile(
                                model = File(context.filesDir, path).toUri(),
                                version = photoVersion,
                                onClick = { galleryIndex = index },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        }
                        if (rowPaths.size == 1) {
                            // Пустая правая ячейка, чтобы одиночное фото
                            // последней строки осталось половинной ширины.
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            if (document.attachments.isNotEmpty()) {
                DocumentFileList(document.attachments, viewModel::removeAttachment)
            }
        }
    }

    galleryIndex?.let { index ->
        PhotoGalleryDialog(
            photoPaths = document?.photoPaths ?: emptyList(),
            initialIndex = index,
            onDismiss = {
                galleryIndex = null
                photoVersion++
            },
            onCropComplete = { oldPath, newPath ->
                viewModel.updatePhotoPath(oldPath, newPath)
            },
        )
    }

    if (showDeleteDialog && document != null) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.delete),
            text = stringResource(R.string.delete_document_confirm, document.title),
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                // Диалог закрываем сразу: он не должен ждать записи в базу,
                // иначе быстрый двойной тап приводит к повторному onDeleted().
                showDeleteDialog = false
                viewModel.deleteDocument(onDeleted = onBackClick)
            },
        )
    }
}

private fun Long.formatDate(): String = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(this)
