package com.buchmory.app

import com.buchmory.app.data.Book
import com.buchmory.app.data.ReadingSession
import com.buchmory.app.data.ReadingStats
import com.buchmory.app.data.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReadingStatsTest {
    private val today = LocalDate.of(2026, 3, 10)

    @Test
    fun streakCountsBackFromToday() {
        val dates = listOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(4))
        // One missed day doesn't end it.
        assertEquals(4, ReadingStats.currentStreak(dates, today))
    }

    @Test
    fun streakSurvivesUntilTodayIsLogged() {
        val dates = listOf(today.minusDays(1), today.minusDays(2))
        assertEquals(2, ReadingStats.currentStreak(dates, today))
    }

    @Test
    fun streakSurvivesTwoMissedDaysButNotThree() {
        assertEquals(1, ReadingStats.currentStreak(listOf(today.minusDays(3)), today))
        assertEquals(0, ReadingStats.currentStreak(listOf(today.minusDays(4)), today))
    }

    @Test
    fun streakEndsAfterThreeMissesInAWeek() {
        // Every other day: the third miss within seven days ends it.
        val dates = listOf(0L, 2, 4, 6, 8).map { today.minusDays(it) }
        assertEquals(3, ReadingStats.currentStreak(dates, today))
    }

    @Test
    fun longestStreakFindsBestRun() {
        val dates = listOf(1, 2, 3, 7, 8, 9, 10, 20).map { LocalDate.of(2026, 1, it) }
        assertEquals(4, ReadingStats.longestStreak(dates))
    }

    @Test
    fun yearStatsAggregateSessionsAndFinishedBooks() {
        val books = listOf(
            Book(id = 1, title = "A", status = ReadingStatus.FINISHED, rating = 4, finishDate = LocalDate.of(2026, 2, 1)),
            Book(id = 2, title = "B", status = ReadingStatus.FINISHED, rating = 2, finishDate = LocalDate.of(2025, 12, 1)),
            Book(id = 3, title = "C", status = ReadingStatus.READING),
        )
        val sessions = listOf(
            ReadingSession(bookId = 1, date = LocalDate.of(2026, 1, 5), startPage = 0, endPage = 50, durationSeconds = 600),
            ReadingSession(bookId = 1, date = LocalDate.of(2026, 1, 5), startPage = 50, endPage = 80, durationSeconds = 300),
            ReadingSession(bookId = 3, date = LocalDate.of(2026, 2, 1), startPage = 0, endPage = 20),
            ReadingSession(bookId = 2, date = LocalDate.of(2025, 11, 1), startPage = 0, endPage = 99),
        )
        val stats = ReadingStats.forYear(2026, books, sessions)
        assertEquals(1, stats.booksFinished)
        assertEquals(100, stats.pagesRead)
        assertEquals(900L, stats.secondsRead)
        assertEquals(2, stats.daysRead)
        assertEquals(80, stats.pagesPerMonth[0])
        assertEquals(20, stats.pagesPerMonth[1])
        assertEquals(1, stats.booksPerMonth[1])
        assertEquals(4f, stats.averageRating)
    }
}
