package ru.taurlom.tnote.presentation.screens.documents

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import ru.taurlom.tnote.domain.model.Document
import ru.taurlom.tnote.domain.repository.DocumentFileException
import ru.taurlom.tnote.domain.repository.PhotoCopyException
import ru.taurlom.tnote.domain.usecase.document.AddDocumentUseCase
import ru.taurlom.tnote.domain.usecase.document.DeleteDocumentUseCase
import ru.taurlom.tnote.domain.usecase.document.GetDocumentsUseCase
import ru.taurlom.tnote.domain.usecase.document.ReorderDocumentsUseCase
import ru.taurlom.tnote.domain.usecase.document.UpdateDocumentUseCase
import ru.taurlom.tnote.presentation.error.launchCatching
import javax.inject.Inject

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val getDocumentsUseCase: GetDocumentsUseCase,
    private val addDocumentUseCase: AddDocumentUseCase,
    private val updateDocumentUseCase: UpdateDocumentUseCase,
    private val deleteDocumentUseCase: DeleteDocumentUseCase,
    private val reorderDocumentsUseCase: ReorderDocumentsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DocumentsUiState())
    val uiState: StateFlow<DocumentsUiState> = _uiState.asStateFlow()

    init {
        loadDocuments()
    }

    private fun loadDocuments() {
        getDocumentsUseCase()
            .onEach { documents ->
                _uiState.update { it.copy(documents = documents) }
            }
            .launchIn(viewModelScope)
    }

    fun onEvent(event: DocumentsEvent) {
        when (event) {
            is DocumentsEvent.OnDeleteDocument -> {
                launchCatching {
                    deleteDocumentUseCase(event.document)
                }
            }

            is DocumentsEvent.OnReorderDocuments -> {
                launchCatching {
                    reorderDocumentsUseCase(
                        event.documents.mapIndexed { index, document ->
                            document.copy(position = index)
                        },
                    )
                }
            }
        }
    }

    fun clearAttachmentError() {
        _uiState.update { it.copy(attachmentCopyFailed = false, fileError = null) }
    }

    fun saveResultShown() {
        _uiState.update { it.copy(saveSucceeded = false) }
    }

    fun save(
        document: Document,
        photoUris: List<Uri>,
        removedPhotoPaths: List<String>,
        fileUris: List<Uri>,
        removedFileIds: List<String>,
    ) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, attachmentCopyFailed = false, fileError = null) }
        launchCatching {
            try {
                val sources = photoUris.map(Uri::toString)
                if (document.id == 0L) {
                    addDocumentUseCase(document, sources, fileUris.map(Uri::toString))
                } else {
                    updateDocumentUseCase(document, sources, removedPhotoPaths, fileUris.map(Uri::toString), removedFileIds)
                }
            } catch (e: DocumentFileException) {
                _uiState.update { it.copy(fileError = e) }
                return@launchCatching
            } catch (_: PhotoCopyException) {
                _uiState.update { it.copy(attachmentCopyFailed = true) }
                return@launchCatching
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
            _uiState.update { it.copy(saveSucceeded = true) }
        }
    }
}
