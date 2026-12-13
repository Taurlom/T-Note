package ru.taurlom.tnote.presentation.screens.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.taurlom.tnote.R
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.presentation.components.AppFab
import ru.taurlom.tnote.presentation.components.AppScaffold
import ru.taurlom.tnote.presentation.components.ConfirmDeleteDialog
import ru.taurlom.tnote.presentation.components.DocumentInputDialog
import ru.taurlom.tnote.presentation.components.DocumentItem
import ru.taurlom.tnote.presentation.components.EmptyState
import ru.taurlom.tnote.presentation.components.ReorderableLazyColumn
import ru.taurlom.tnote.presentation.components.SearchTopBar
import ru.taurlom.tnote.presentation.components.SectionTopBar
import ru.taurlom.tnote.presentation.components.rememberSearchState
import ru.taurlom.tnote.presentation.components.searchMatch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(onDocumentClick: (Long) -> Unit, showBrandHeader: Boolean, viewModel: DocumentsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var documentToEditId by rememberSaveable { mutableStateOf<Long?>(null) }
    var documentToDelete by remember { mutableStateOf<Document?>(null) }

    LaunchedEffect(uiState.saveSucceeded) {
        if (uiState.saveSucceeded) {
            showAddDialog = false
            documentToEditId = null
            viewModel.saveResultShown()
        }
    }

    val search = rememberSearchState()
    val query = search.query
    val visibleDocuments = remember(uiState.documents, query) {
        uiState.documents.filter { searchMatch(query, it.title, it.description) }
    }

    AppScaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .fillMaxSize(),
        // Нижний бар лежит под пейджером в MainTabsScreen — его не учитываем.
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
        topBar = {
            if (search.active) {
                SearchTopBar(
                    query = query,
                    onQueryChange = search::onQueryChange,
                    onClose = search::close,
                    placeholder = stringResource(R.string.search_documents_hint),
                )
            } else {
                SectionTopBar(
                    title = stringResource(R.string.documents_title),
                    showBrandHeader = showBrandHeader,
                    scrollBehavior = scrollBehavior,
                    onSearchClick = search::open,
                )
            }
        },
        floatingActionButton = {
            // В режиме поиска новый документ не нужен — FAB мешает результатам.
            if (!search.active) {
                AppFab(
                    onClick = { showAddDialog = true },
                    contentDescriptionRes = R.string.add_document,
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (visibleDocuments.isEmpty()) {
                EmptyState(
                    iconRes = if (query.isNotBlank()) R.drawable.ic_search else R.drawable.ic_article_person,
                    messageRes = if (query.isNotBlank()) R.string.no_search_results else R.string.no_documents,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                ReorderableLazyColumn(
                    items = visibleDocuments,
                    key = { it.id },
                    onReorder = { viewModel.onEvent(DocumentsEvent.OnReorderDocuments(it)) },
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    // Drag-and-drop только в полном списке: перетаскивание
                    // отфильтрованного сломало бы позиции остальных документов.
                    reorderEnabled = !search.active,
                    modifier = Modifier.fillMaxSize(),
                ) { document, _ ->
                    DocumentItem(
                        document = document,
                        onClick = { onDocumentClick(document.id) },
                        onEdit = { documentToEditId = document.id },
                        onDelete = { documentToDelete = document },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        DocumentInputDialog(
            isSaving = uiState.isSaving,
            attachmentCopyFailed = uiState.attachmentCopyFailed,
            fileError = uiState.fileError,
            onDismiss = {
                viewModel.clearAttachmentError()
                showAddDialog = false
            },
            onConfirm = viewModel::save,
        )
    }

    uiState.documents.firstOrNull { it.id == documentToEditId }?.let { document ->
        DocumentInputDialog(
            document = document,
            isSaving = uiState.isSaving,
            attachmentCopyFailed = uiState.attachmentCopyFailed,
            fileError = uiState.fileError,
            onDismiss = {
                viewModel.clearAttachmentError()
                documentToEditId = null
            },
            onConfirm = viewModel::save,
        )
    }

    documentToDelete?.let { document ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.delete),
            text = stringResource(R.string.delete_document_confirm, document.title),
            onDismiss = { documentToDelete = null },
            onConfirm = {
                viewModel.onEvent(DocumentsEvent.OnDeleteDocument(document))
                documentToDelete = null
            },
        )
    }
}
