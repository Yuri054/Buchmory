package com.buchmory.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.SessionEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val selected: LocalDate = LocalDate.now(),
    val byDate: Map<LocalDate, List<SessionEntry>> = emptyMap(),
    val monthPages: Int = 0,
    val monthSeconds: Long = 0,
    val monthDays: Int = 0,
)

class CalendarViewModel(repository: BookRepository) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val selected = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<CalendarUiState> = combine(
        repository.observeAllSessions(), month, selected,
    ) { entries, m, sel ->
        val byDate = entries.groupBy { it.session.date }
        val inMonth = entries.filter { YearMonth.from(it.session.date) == m }
        CalendarUiState(
            month = m,
            selected = sel,
            byDate = byDate,
            monthPages = inMonth.sumOf { it.session.pagesRead },
            monthSeconds = inMonth.sumOf { it.session.durationSeconds },
            monthDays = inMonth.map { it.session.date }.distinct().size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun previousMonth() { month.value = month.value.minusMonths(1) }
    fun nextMonth() { month.value = month.value.plusMonths(1) }
    fun select(date: LocalDate) { selected.value = date }
    fun goToToday() {
        month.value = YearMonth.now()
        selected.value = LocalDate.now()
    }
}
