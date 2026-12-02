package com.buchmory.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.Book
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.ReadingStats
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.data.YearStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StatsUiState(
    val year: YearStats = ReadingStats.forYear(ReadingStats.currentYear(), emptyList(), emptyList()),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val statusCounts: Map<ReadingStatus, Int> = emptyMap(),
    val totalBooks: Int = 0,
    val finishedThisYear: List<Book> = emptyList(),
)

class StatsViewModel(repository: BookRepository) : ViewModel() {
    private val year = MutableStateFlow(ReadingStats.currentYear())

    val uiState: StateFlow<StatsUiState> = combine(
        repository.observeBooks(), repository.observeAllSessions(), year,
    ) { books, entries, y ->
        val sessions = entries.map { it.session }
        val dates = sessions.map { it.date }
        StatsUiState(
            year = ReadingStats.forYear(y, books, sessions),
            currentStreak = ReadingStats.currentStreak(dates),
            longestStreak = ReadingStats.longestStreak(dates),
            statusCounts = books.groupingBy { it.status }.eachCount(),
            totalBooks = books.size,
            finishedThisYear = books
                .filter { it.status == ReadingStatus.FINISHED && it.finishDate?.year == y }
                .sortedByDescending { it.finishDate },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun previousYear() { year.value-- }
    fun nextYear() { year.value++ }
}
