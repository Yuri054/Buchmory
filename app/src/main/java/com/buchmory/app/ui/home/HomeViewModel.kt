package com.buchmory.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.AppSettings
import com.buchmory.app.data.Book
import com.buchmory.app.data.FinishEstimate
import com.buchmory.app.data.total
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.Memo
import com.buchmory.app.data.ReadingStats
import com.buchmory.app.data.ReadingStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ReadingCard(
    val book: Book,
    val memoCount: Int,
    /** Day of reading, counting the start date as day 1. */
    val day: Int?,
    /** Days until the target date; negative when overdue. */
    val daysLeft: Long?,
    /** When it should be finished at the pace so far. */
    val estimate: FinishEstimate? = null,
)

data class HomeUiState(
    val reading: List<ReadingCard> = emptyList(),
    val upNext: List<Book> = emptyList(),
    val finishedThisYear: Int = 0,
    val yearlyGoal: Int = 0,
    val pagesThisWeek: Int = 0,
    val secondsThisWeek: Long = 0,
    val streak: Int = 0,
    val hasBooks: Boolean = false,
    val loading: Boolean = true,
)

class HomeViewModel(
    private val repository: BookRepository,
    settings: AppSettings,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeBooks(),
        repository.observeAllSessions(),
        repository.observeMemoCounts(),
        settings.yearlyGoal,
    ) { books, entries, counts, goal ->
        val today = LocalDate.now()
        val sessions = entries.map { it.session }
        val lastRead = sessions.groupBy { it.bookId }.mapValues { (_, s) -> s.maxOf { it.createdAt } }
        val byBook = sessions.groupBy { it.bookId }
        val memoCounts = counts.associate { it.bookId to it.count }
        val weekStart = today.minusDays(6)
        val thisWeek = sessions.filter { !it.date.isBefore(weekStart) && !it.date.isAfter(today) }
        HomeUiState(
            // Most recently read first, so the book you're in the middle of is on top.
            reading = books
                .filter { it.status == ReadingStatus.READING }
                .sortedByDescending { lastRead[it.id] ?: it.createdAt }
                .map { book ->
                    ReadingCard(
                        book = book,
                        memoCount = memoCounts[book.id] ?: 0,
                        day = book.startDate?.let { ChronoUnit.DAYS.between(it, today).toInt() + 1 },
                        daysLeft = book.targetDate?.let { ChronoUnit.DAYS.between(today, it) },
                        estimate = ReadingStats.finishEstimate(
                            byBook[book.id].orEmpty(), book.currentPage, book.total, book.startDate, today,
                        ),
                    )
                },
            upNext = books.filter { it.status == ReadingStatus.WANT_TO_READ },
            finishedThisYear = books.count {
                it.status == ReadingStatus.FINISHED && it.finishDate?.year == today.year
            },
            yearlyGoal = goal,
            pagesThisWeek = thisWeek.sumOf { it.pagesRead },
            secondsThisWeek = thisWeek.sumOf { it.durationSeconds },
            streak = ReadingStats.currentStreak(sessions.map { it.date }, today),
            hasBooks = books.isNotEmpty(),
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun logReading(bookId: Long, endPage: Int, seconds: Long, date: LocalDate) {
        viewModelScope.launch { repository.logReading(bookId, endPage, seconds, date) }
    }

    fun addMemo(bookId: Long, text: String, page: Int?, isQuote: Boolean, photoPath: String?) {
        viewModelScope.launch {
            repository.saveMemo(Memo(bookId = bookId, text = text, page = page, isQuote = isQuote, photoPath = photoPath))
        }
    }
}
