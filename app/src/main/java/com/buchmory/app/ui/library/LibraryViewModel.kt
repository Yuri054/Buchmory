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

enum class LibrarySort(val label: String) {
    STATUS("Status"),
    RECENT("Recently added"),
    TITLE("Title"),
    AUTHOR("Author"),
    RATING("Rating"),
    FINISHED("Date finished"),
}

data class LibraryUiState(
    val books: List<Book> = emptyList(),
    val filter: ReadingStatus? = null,
    val query: String = "",
    val counts: Map<ReadingStatus, Int> = emptyMap(),
    val total: Int = 0,
    val gridView: Boolean = false,
    val sort: LibrarySort = LibrarySort.STATUS,
    val tag: String? = null,
    /** All tags in the library, most used first. */
    val allTags: List<String> = emptyList(),
    val loading: Boolean = true,
)

class LibraryViewModel(repository: BookRepository) : ViewModel() {
    private val filter = MutableStateFlow<ReadingStatus?>(null)
    private val query = MutableStateFlow("")
    private val gridView = MutableStateFlow(false)
    private val sort = MutableStateFlow(LibrarySort.STATUS)
    private val tag = MutableStateFlow<String?>(null)
    private val options = combine(gridView, sort, tag) { grid, order, t -> Triple(grid, order, t) }

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeBooks(), filter, query, options,
    ) { books, f, q, (grid, order, t) ->
        val visible = books
            .filter { f == null || it.status == f }
            .filter { t == null || it.tags.any { tg -> tg.equals(t, ignoreCase = true) } }
            .filter {
                q.isBlank() || it.title.contains(q, ignoreCase = true) ||
                    it.author.contains(q, ignoreCase = true) ||
                    it.tags.any { tg -> tg.contains(q, ignoreCase = true) }
            }
            .sortedWith(comparatorFor(order))
        LibraryUiState(
            books = visible,
            filter = f,
            query = q,
            counts = books.groupingBy { it.status }.eachCount(),
            total = books.size,
            gridView = grid,
            sort = order,
            tag = t,
            allTags = books.flatMap { it.tags }.groupingBy { it }.eachCount()
                .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key },
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun setFilter(status: ReadingStatus?) { filter.value = status }
    fun setQuery(text: String) { query.value = text }
    fun toggleGrid() { gridView.value = !gridView.value }
    fun setSort(value: LibrarySort) { sort.value = value }
    fun setTag(value: String?) { tag.value = value }

    private fun comparatorFor(order: LibrarySort): Comparator<Book> = when (order) {
        LibrarySort.STATUS -> compareBy<Book> { it.status.ordinal }.thenByDescending { it.createdAt }
        LibrarySort.RECENT -> compareByDescending<Book> { it.createdAt }
        LibrarySort.TITLE -> compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.title }
        LibrarySort.AUTHOR -> compareBy<Book, String>(String.CASE_INSENSITIVE_ORDER) { it.author.ifBlank { "\uFFFF" } }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        LibrarySort.RATING -> compareByDescending<Book> { it.rating }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        LibrarySort.FINISHED -> compareByDescending<Book> { it.finishDate?.toEpochDay() ?: Long.MIN_VALUE }
            .thenByDescending { it.createdAt }
    }
}
