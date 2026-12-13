package ru.taurlom.tnote.presentation.screens.documents

import ru.taurlom.tnote.domain.model.Document

data class DocumentsUiState(
    val documents: List<Document> = emptyList(),
    val isSaving: Boolean = false,
    val attachmentCopyFailed: Boolean = false,
    val saveSucceeded: Boolean = false,
    val fileError: ru.taurlom.tnote.domain.repository.DocumentFileException? = null,
)
