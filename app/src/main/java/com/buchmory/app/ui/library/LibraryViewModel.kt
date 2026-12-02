package com.buchmory.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.Book
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.ReadingStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LibraryUiState(
    val books: List<Book> = emptyList(),
    val filter: ReadingStatus? = null,
    val query: String = "",
    val counts: Map<ReadingStatus, Int> = emptyMap(),
    val total: Int = 0,
    val gridView: Boolean = false,
    val loading: Boolean = true,
)

class LibraryViewModel(repository: BookRepository) : ViewModel() {
    private val filter = MutableStateFlow<ReadingStatus?>(null)
    private val query = MutableStateFlow("")
    private val gridView = MutableStateFlow(false)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeBooks(), filter, query, gridView,
    ) { books, f, q, grid ->
        val visible = books
            .filter { f == null || it.status == f }
            .filter {
                q.isBlank() || it.title.contains(q, ignoreCase = true) ||
                    it.author.contains(q, ignoreCase = true)
            }
            .sortedWith(compareBy<Book> { it.status.ordinal }.thenByDescending { it.createdAt })
        LibraryUiState(
            books = visible,
            filter = f,
            query = q,
            counts = books.groupingBy { it.status }.eachCount(),
            total = books.size,
            gridView = grid,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setFilter(status: ReadingStatus?) { filter.value = status }
    fun setQuery(text: String) { query.value = text }
    fun toggleGrid() { gridView.value = !gridView.value }
}
