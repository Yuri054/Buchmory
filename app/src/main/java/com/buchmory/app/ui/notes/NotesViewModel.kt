package com.buchmory.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.MemoEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class NoteFilter(val label: String) { ALL("All"), QUOTES("Quotes"), THOUGHTS("Thoughts") }

data class NotesUiState(
    val notes: List<MemoEntry> = emptyList(),
    val total: Int = 0,
    val filter: NoteFilter = NoteFilter.ALL,
    val query: String = "",
    val loading: Boolean = true,
)

class NotesViewModel(repository: BookRepository) : ViewModel() {
    private val filter = MutableStateFlow(NoteFilter.ALL)
    private val query = MutableStateFlow("")

    val uiState: StateFlow<NotesUiState> = combine(repository.observeAllMemos(), filter, query) { all, f, q ->
        NotesUiState(
            notes = all
                .filter {
                    when (f) {
                        NoteFilter.ALL -> true
                        NoteFilter.QUOTES -> it.memo.isQuote
                        NoteFilter.THOUGHTS -> !it.memo.isQuote
                    }
                }
                .filter {
                    q.isBlank() || it.memo.text.contains(q, ignoreCase = true) ||
                        it.bookTitle.contains(q, ignoreCase = true) ||
                        it.bookAuthor.contains(q, ignoreCase = true)
                },
            total = all.size,
            filter = f,
            query = q,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun setFilter(value: NoteFilter) { filter.value = value }
    fun setQuery(value: String) { query.value = value }
}
