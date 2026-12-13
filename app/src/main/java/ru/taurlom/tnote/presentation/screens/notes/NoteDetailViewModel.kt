package ru.taurlom.tnote.presentation.screens.notes

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import ru.taurlom.tnote.domain.model.Note
import ru.taurlom.tnote.domain.repository.NoteShareRepository
import ru.taurlom.tnote.domain.repository.PhotoCopyException
import ru.taurlom.tnote.domain.usecase.note.AddNoteUseCase
import ru.taurlom.tnote.domain.usecase.note.DeleteNoteUseCase
import ru.taurlom.tnote.domain.usecase.note.GetNoteByIdUseCase
import ru.taurlom.tnote.domain.usecase.note.UpdateNoteUseCase
import ru.taurlom.tnote.presentation.error.launchCatching
import javax.inject.Inject

data class NoteDetailUiState(
    val note: Note? = null,
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    // Флаги выполняющейся записи: пока true, повторный вызов игнорируется.
    // Защита от двойного тапа по «Сохранить»/«Удалить» до того, как UI
    // успеет отреагировать на первое нажатие.
    val isSaving: Boolean = false,
    val attachmentCopyFailed: Boolean = false,
    val isDeleting: Boolean = false,
)

@HiltViewModel
class NoteDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getNoteByIdUseCase: GetNoteByIdUseCase,
    private val addNoteUseCase: AddNoteUseCase,
    private val updateNoteUseCase: UpdateNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,
    private val noteShareRepository: NoteShareRepository,
) : ViewModel() {

    private val noteId: Long = checkNotNull(savedStateHandle["noteId"])

    private val _uiState = MutableStateFlow(
        NoteDetailUiState(
            // Новая заметка сразу в редакторе; существующая — в просмотре.
            isLoading = noteId != NEW_NOTE_ID,
            isEditing = noteId == NEW_NOTE_ID,
        ),
    )
    val uiState: StateFlow<NoteDetailUiState> = _uiState.asStateFlow()

    val isNew: Boolean get() = noteId == NEW_NOTE_ID

    init {
        if (noteId != NEW_NOTE_ID) {
            getNoteByIdUseCase(noteId)
                .onEach { note ->
                    _uiState.update { it.copy(note = note, isLoading = false) }
                }
                .launchIn(viewModelScope)
        }
    }

    fun startEditing() = _uiState.update { it.copy(isEditing = true) }

    fun stopEditing() {
        _uiState.update { it.copy(isEditing = false, attachmentCopyFailed = false) }
    }

    /**
     * Файл `.tnote` текущей заметки для «Поделиться файлом».
     * null — заметка ещё не загрузилась или не удалось записать файл.
     */
    suspend fun createShareFileUri(): Uri? {
        val note = _uiState.value.note ?: return null
        return runCatching { noteShareRepository.exportNote(note) }.getOrNull()
    }

    /**
     * Сохранение: пустой заголовок не пишем, [onSaved] — только после записи.
     * [content] — markdown из редактора: позиции фото — ссылки `![](path)`
     * в тексте, новые фото сидят в нём content:// URI из [newPhotoUris].
     * Перепись ссылок на файлы и чистка исчезнувших — на use-case.
     * [tags] — уже нормализованный список (NoteTags.fromInput из строки
     * редактора).
     */
    fun save(
        title: String,
        content: String,
        tags: List<String> = emptyList(),
        newPhotoUris: List<Uri> = emptyList(),
        onSaved: () -> Unit = {},
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        // Двойной тап до перекомпозиции: второй вызов видит isSaving = true
        // и выходит, иначе оба увидят note == null и добавят заметку дважды.
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, attachmentCopyFailed = false) }
        launchCatching {
            // Domain работает с URI строками, не зная android.net.Uri.
            val uriStrings = newPhotoUris.map(Uri::toString)
            val current = _uiState.value.note
            try {
                if (current == null) {
                    addNoteUseCase(
                        Note(title = trimmed, content = content, createdAt = 0L, tags = tags),
                        uriStrings,
                    )
                } else {
                    updateNoteUseCase(
                        current.copy(title = trimmed, content = content, tags = tags),
                        newPhotoUris = uriStrings,
                    )
                }
            } catch (_: PhotoCopyException) {
                _uiState.update { it.copy(attachmentCopyFailed = true) }
                return@launchCatching
            } finally {
                // Даже при отказе флаг снимаем: иначе «Сохранить» осталось
                // бы заблокированным до ухода с экрана, повторить попытку
                // нельзя.
                _uiState.update { it.copy(isSaving = false) }
            }
            _uiState.update { it.copy(isEditing = false) }
            onSaved()
        }
    }

    fun deleteNote(onDeleted: () -> Unit) {
        val note = _uiState.value.note ?: return
        // Диалог закрывается синхронно, но очень быстрый двойной тап может
        // пройти до рекомпозиции — второй вызов отсекается флагом, иначе
        // onDeleted() (popBackStack) выполнится дважды.
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(isDeleting = true) }
        launchCatching {
            try {
                deleteNoteUseCase(note)
            } finally {
                // При отказе флаг снимаем — иначе повторное удаление было
                // бы заблокировано. onDeleted() в этом случае не зовём:
                // пользователь остаётся на экране и может повторить.
                _uiState.update { it.copy(isDeleting = false) }
            }
            onDeleted()
        }
    }
}
