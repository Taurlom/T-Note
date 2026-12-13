package ru.taurlom.tnote.presentation.screens.documents

import ru.taurlom.tnote.domain.model.Document

sealed class DocumentsEvent {
    data class OnDeleteDocument(val document: Document) : DocumentsEvent()

    /** Новый порядок всего списка после перетаскивания. */
    data class OnReorderDocuments(val documents: List<Document>) : DocumentsEvent()
}
