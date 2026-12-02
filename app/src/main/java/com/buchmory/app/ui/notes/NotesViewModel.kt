package com.buchmory.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.MemoEntry
import com.buchmory.app.data.WordEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NoteFilter(val label: String) { ALL("All"), QUOTES("Quotes"), THOUGHTS("Thoughts"), WORDS("Words") }

data class NotesUiState(
    val notes: List<MemoEntry> = emptyList(),
    val total: Int = 0,
    val words: List<WordEntry> = emptyList(),
    val totalWords: Int = 0,
    val filter: NoteFilter = NoteFilter.ALL,
    val query: String = "",
    val loading: Boolean = true,
)

class NotesViewModel(private val repository: BookRepository) : ViewModel() {
    private val filter = MutableStateFlow(NoteFilter.ALL)
    private val query = MutableStateFlow("")

    val uiState: StateFlow<NotesUiState> = combine(
        repository.observeAllMemos(), repository.observeAllWords(), filter, query,
    ) { all, words, f, q ->
        NotesUiState(
            words = words.filter {
                q.isBlank() || it.word.word.contains(q, ignoreCase = true) ||
                    it.word.definition.contains(q, ignoreCase = true) ||
                    it.bookTitle?.contains(q, ignoreCase = true) == true
            },
            totalWords = words.size,
            notes = all
                .filter {
                    when (f) {
                        NoteFilter.ALL -> true
                        NoteFilter.QUOTES -> it.memo.isQuote
                        NoteFilter.THOUGHTS -> !it.memo.isQuote
                        NoteFilter.WORDS -> false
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
    fun markWordSent(id: Long) = viewModelScope.launch { repository.markWordSent(id) }
}
