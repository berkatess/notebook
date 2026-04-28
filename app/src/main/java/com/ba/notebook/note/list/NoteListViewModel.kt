package com.ba.notebook.note.list

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ba.core.data.FetchStrategy
import com.ba.core.network.NetworkMonitor
import com.ba.core.result.Result
import com.ba.domain.auth.usecase.ObserveGoogleUserUseCase
import com.ba.domain.category.model.Category
import com.ba.domain.category.usecase.DeleteCategoryUseCase
import com.ba.domain.category.usecase.ObserveCategoriesUseCase
import com.ba.domain.note.model.Note
import com.ba.domain.note.usecase.DeleteNoteUseCase
import com.ba.domain.note.usecase.GetNotesUseCase
import com.ba.domain.note.usecase.HasAnyNotesLocallyUseCase
import com.ba.notebook.R
import com.ba.notebook.error.toMessageResOrNull
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NoteListItemUiModel(
    val id: String,
    val title: String,
    val contentPreview: String,
    val categoryName: String?,
    val categoryColorHex: String?
)

sealed interface NotesUiState {
    object Loading : NotesUiState
    data class Success(
        val notes: List<NoteListItemUiModel>,
        val categories: List<Category>,
        val selectedCategoryId: String?,
        val searchQuery: String
    ) : NotesUiState

    data class Error(val messageRes: Int) : NotesUiState
}

data class NoteListConfirmationUiState(
    @StringRes val titleRes: Int,
    @StringRes val messageRes: Int,
    @StringRes val confirmTextRes: Int,
    @StringRes val dismissTextRes: Int,
    val action: NoteListConfirmationAction
)

sealed interface NoteListConfirmationAction {
    data class DeleteNote(val noteId: String) : NoteListConfirmationAction
    data class DeleteCategory(val categoryId: String) : NoteListConfirmationAction
}

private data class CombinedState(
    val notesResult: Result<List<Note>>,
    val categoriesResult: Result<List<Category>>,
    val selectedCategoryId: String?,
    val query: String
)

@HiltViewModel
class NoteListViewModel @Inject constructor(
    private val getNotesUseCase: GetNotesUseCase,
    private val observeCategoriesUseCase: ObserveCategoriesUseCase,
    private val deleteCategoryUseCase: DeleteCategoryUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,
    private val hasAnyNotesLocallyUseCase: HasAnyNotesLocallyUseCase,
    private val networkMonitor: NetworkMonitor,
    private val observeGoogleUserUseCase: ObserveGoogleUserUseCase
) : ViewModel() {

    /**
     * SSOT output for other screens (e.g., Detail).
     *
     * Home already owns the source-of-truth stream.
     * We simply expose the full Note list here so Detail can select a single note by id
     * without creating another data source (no extra remote/db fetch in detail).
     *
     * This does NOT change Home behavior.
     */
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = _categories

    private val _uiState = MutableStateFlow<NotesUiState>(NotesUiState.Loading)
    val uiState: StateFlow<NotesUiState> = _uiState

    private val _confirmationUiState = MutableStateFlow<NoteListConfirmationUiState?>(null)
    val confirmationUiState: StateFlow<NoteListConfirmationUiState?> = _confirmationUiState

    private val userPreferredStrategy = MutableStateFlow(FetchStrategy.FAST)

    private val searchQuery = MutableStateFlow("")
    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun clearSearch() {
        searchQuery.value = ""
    }

    private val selectedCategoryId = MutableStateFlow<String?>(null)
    fun onCategorySelected(categoryId: String?) {
        val current = selectedCategoryId.value
        selectedCategoryId.value = if (current == categoryId) null else categoryId
    }

    private val isOnline: StateFlow<Boolean> =
        networkMonitor.isOnline
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val isSignedIn: StateFlow<Boolean> =
        observeGoogleUserUseCase()
            .map { it != null }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val canUseRemote: StateFlow<Boolean> =
        combine(isOnline, isSignedIn) { online, signedIn ->
            online && signedIn
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val effectiveStrategy: StateFlow<FetchStrategy> =
        combine(userPreferredStrategy, canUseRemote) { preferred, remoteAllowed ->
            if (!remoteAllowed) FetchStrategy.CACHED else preferred
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FetchStrategy.FAST)

    init {
        observeNotesAndCategories()

        // Initial sync when remote is allowed and local storage is empty.
        viewModelScope.launch {
            val remoteAllowedNow = networkMonitor.isOnlineNow() && observeGoogleUserUseCase().first() != null
            if (remoteAllowedNow && !hasAnyNotesLocallyUseCase()) {
                getNotesUseCase(FetchStrategy.SYNCED).first()
            }
        }

        // When coming back online, try to sync if remote is allowed and local storage is empty.
        viewModelScope.launch {
            networkMonitor.isOnline
                .filter { it }
                .collect {
                    val remoteAllowedNow = observeGoogleUserUseCase().first() != null
                    if (remoteAllowedNow && !hasAnyNotesLocallyUseCase()) {
                        getNotesUseCase(FetchStrategy.SYNCED).first()
                    }
                }
        }
    }

    fun requestDeleteCategory(category: Category) {
        _confirmationUiState.value = NoteListConfirmationUiState(
            titleRes = R.string.delete_category_title,
            messageRes = R.string.delete_category_message,
            confirmTextRes = R.string.common_delete,
            dismissTextRes = R.string.common_cancel,
            action = NoteListConfirmationAction.DeleteCategory(categoryId = category.id)
        )
    }

    fun requestDeleteNote(note: NoteListItemUiModel) {
        _confirmationUiState.value = NoteListConfirmationUiState(
            titleRes = R.string.delete_note_title,
            messageRes = R.string.delete_note_message,
            confirmTextRes = R.string.common_delete,
            dismissTextRes = R.string.common_cancel,
            action = NoteListConfirmationAction.DeleteNote(noteId = note.id)
        )
    }

    fun dismissConfirmation() {
        _confirmationUiState.value = null
    }

    fun confirmPendingAction() {
        when (val action = _confirmationUiState.value?.action) {
            is NoteListConfirmationAction.DeleteCategory -> deleteCategory(action.categoryId)
            is NoteListConfirmationAction.DeleteNote -> deleteNote(action.noteId)
            null -> Unit
        }
    }

    private fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            val result = deleteCategoryUseCase(categoryId)
            if (result is Result.Success) {
                if (selectedCategoryId.value == categoryId) {
                    selectedCategoryId.value = null
                }
            }
            _confirmationUiState.value = null
        }
    }

    fun onHomeVisible() {
        viewModelScope.launch {
            val remoteAllowedNow = networkMonitor.isOnlineNow() && observeGoogleUserUseCase().first() != null
            if (remoteAllowedNow) {
                getNotesUseCase(FetchStrategy.SYNCED).first()
            }
        }
    }

    private fun observeNotesAndCategories() {
        val notesFlow = effectiveStrategy.flatMapLatest { strategy ->
            getNotesUseCase(strategy)
        }

        val categoriesFlow = effectiveStrategy.flatMapLatest { strategy ->
            observeCategoriesUseCase(strategy)
        }

        viewModelScope.launch {
            combine(
                notesFlow,
                categoriesFlow,
                selectedCategoryId,
                searchQuery
            ) { notesResult, categoriesResult, selectedCategoryId, query ->
                CombinedState(
                    notesResult = notesResult,
                    categoriesResult = categoriesResult,
                    selectedCategoryId = selectedCategoryId,
                    query = query
                )
            }.collectLatest { state ->

                if (state.notesResult is Result.Loading || state.categoriesResult is Result.Loading) {
                    _uiState.value = NotesUiState.Loading
                    return@collectLatest
                }

                if (state.notesResult is Result.Error) {
                    _uiState.value = NotesUiState.Error(
                        state.notesResult.error.toMessageResOrNull()
                            ?: R.string.note_error_load_failed_fallback
                    )
                    return@collectLatest
                }

                if (state.categoriesResult is Result.Error) {
                    _uiState.value = NotesUiState.Error(
                        state.categoriesResult.error.toMessageResOrNull()
                            ?: R.string.category_error_load_failed_fallback
                    )
                    return@collectLatest
                }

                if (state.notesResult is Result.Success && state.categoriesResult is Result.Success) {
                    val notes: List<Note> = state.notesResult.data
                    val categories: List<Category> = state.categoriesResult.data
                    val categoriesById = categories.associateBy { it.id }

                    _notes.value = notes
                    _categories.value = categories

                    val categoryFiltered = if (state.selectedCategoryId == null) {
                        notes
                    } else {
                        notes.filter { it.categoryId == state.selectedCategoryId }
                    }

                    val q = state.query.trim()
                    val fullyFiltered = if (q.isBlank()) {
                        categoryFiltered
                    } else {
                        val needle = q.lowercase()
                        categoryFiltered.filter { note ->
                            note.title.lowercase().contains(needle) ||
                                    note.content.lowercase().contains(needle)
                        }
                    }

                    val uiModels = fullyFiltered.map { note ->
                        val cat = note.categoryId?.let { categoriesById[it] }
                        NoteListItemUiModel(
                            id = note.id,
                            title = note.title,
                            contentPreview = note.content.take(120),
                            categoryName = cat?.name,
                            categoryColorHex = cat?.colorHex
                        )
                    }

                    _uiState.value = NotesUiState.Success(
                        notes = uiModels,
                        categories = categories,
                        selectedCategoryId = state.selectedCategoryId,
                        searchQuery = state.query
                    )
                }
            }
        }
    }

    private fun deleteNote(noteId: String) {
        viewModelScope.launch {
            deleteNoteUseCase(noteId)
            _confirmationUiState.value = null
        }
    }
}