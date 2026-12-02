package com.buchmory.app.ui.book

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.Book
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.Memo
import com.buchmory.app.data.ReadingSession
import com.buchmory.app.data.SavedWord
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.data.total
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class BookDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository,
) : ViewModel() {
    private val bookId: Long = checkNotNull(savedStateHandle.get<Long>("bookId"))

    val book: StateFlow<Book?> = repository.observeBook(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val sessions: StateFlow<List<ReadingSession>> = repository.observeSessions(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val memos: StateFlow<List<Memo>> = repository.observeMemos(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val words: StateFlow<List<SavedWord>> = repository.observeWords(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun logReading(endPage: Int, durationSeconds: Long, date: LocalDate) {
        viewModelScope.launch { repository.logReading(bookId, endPage, durationSeconds, date) }
    }

    fun setStatus(status: ReadingStatus) = updateBook { b ->
        val today = LocalDate.now()
        b.copy(
            status = status,
            startDate = if (status == ReadingStatus.READING || status == ReadingStatus.FINISHED) b.startDate ?: today else b.startDate,
            finishDate = if (status == ReadingStatus.FINISHED) b.finishDate ?: today else b.finishDate,
            currentPage = if (status == ReadingStatus.FINISHED && b.total > 0) b.total else b.currentPage,
        )
    }

    fun setRating(rating: Int) = updateBook { it.copy(rating = rating) }

    fun deleteSession(session: ReadingSession) {
        viewModelScope.launch { repository.deleteSession(session) }
    }

    fun saveMemo(memo: Memo) {
        viewModelScope.launch { repository.saveMemo(memo.copy(bookId = bookId)) }
    }

    fun deleteMemo(memo: Memo) {
        viewModelScope.launch { repository.deleteMemo(memo) }
    }

    fun deleteBook(onDeleted: () -> Unit) {
        val b = book.value ?: return
        viewModelScope.launch {
            repository.deleteBook(b)
            onDeleted()
        }
    }

    private fun updateBook(transform: (Book) -> Book) {
        val b = book.value ?: return
        viewModelScope.launch { repository.saveBook(transform(b)) }
    }
}
