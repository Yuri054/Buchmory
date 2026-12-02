package com.buchmory.app.data

import java.time.LocalDate
import java.time.Year

/** Aggregated reading numbers for one year. Pure Kotlin so it is easy to unit test. */
data class YearStats(
    val year: Int,
    val booksFinished: Int,
    val pagesRead: Int,
    val secondsRead: Long,
    val daysRead: Int,
    val pagesPerMonth: List<Int>,
    val booksPerMonth: List<Int>,
    val averageRating: Float?,
)

object ReadingStats {

    fun forYear(year: Int, books: List<Book>, sessions: List<ReadingSession>): YearStats {
        val inYear = sessions.filter { it.date.year == year }
        val finished = books.filter { it.status == ReadingStatus.FINISHED && it.finishDate?.year == year }
        val pagesPerMonth = IntArray(12)
        inYear.forEach { pagesPerMonth[it.date.monthValue - 1] += it.pagesRead }
        val booksPerMonth = IntArray(12)
        finished.forEach { b -> b.finishDate?.let { booksPerMonth[it.monthValue - 1]++ } }
        val rated = finished.filter { it.rating > 0 }
        return YearStats(
            year = year,
            booksFinished = finished.size,
            pagesRead = inYear.sumOf { it.pagesRead },
            secondsRead = inYear.sumOf { it.durationSeconds },
            daysRead = inYear.map { it.date }.distinct().size,
            pagesPerMonth = pagesPerMonth.toList(),
            booksPerMonth = booksPerMonth.toList(),
            averageRating = if (rated.isEmpty()) null else rated.map { it.rating }.average().toFloat(),
        )
    }

    /**
     * Number of consecutive days, ending today (or yesterday, so the streak isn't lost
     * before today's reading), on which at least one session was logged.
     */
    fun currentStreak(sessionDates: Collection<LocalDate>, today: LocalDate = LocalDate.now()): Int {
        val days = sessionDates.toHashSet()
        var day = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (day in days) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    fun longestStreak(sessionDates: Collection<LocalDate>): Int {
        val sorted = sessionDates.distinct().sorted()
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in sorted) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    fun currentYear(): Int = Year.now().value
}
