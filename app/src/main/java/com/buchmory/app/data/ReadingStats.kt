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

/** When a book should be finished at the reader's pace so far. */
data class FinishEstimate(
    /** Whole days still to read, at least 1. */
    val daysLeft: Int,
    val date: LocalDate,
    /** Average amount read per day (pages or percent) since starting the book. */
    val perDay: Double,
) {
    /** "about 6 days", "tomorrow" etc. */
    fun inWords(): String = when (daysLeft) {
        1 -> "about a day"
        else -> "about $daysLeft days"
    }

    /** "Tue, Dec 9" style date, with the year only when it isn't this year. */
    fun dateText(today: LocalDate): String {
        val pattern = if (date.year == today.year) "EEE, MMM d" else "MMM d, yyyy"
        return date.format(java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.getDefault()))
    }
}

object ReadingStats {

    /**
     * Estimates when a book will be finished, like Bookmory: the amount logged so far divided by
     * the days since starting (counting today), applied to what's left. Null when there's no
     * length, nothing logged yet, or the book is done.
     */
    fun finishEstimate(
        sessions: List<ReadingSession>,
        currentPage: Int,
        total: Int,
        startDate: LocalDate?,
        today: LocalDate = LocalDate.now(),
    ): FinishEstimate? {
        if (total <= 0 || currentPage >= total) return null
        val read = sessions.sumOf { it.pagesRead }
        if (read <= 0) return null
        val first = listOfNotNull(startDate, sessions.minOfOrNull { it.date }).min()
        val last = maxOf(today, sessions.maxOf { it.date })
        val days = java.time.temporal.ChronoUnit.DAYS.between(first, last) + 1
        val perDay = read.toDouble() / days.coerceAtLeast(1)
        val left = kotlin.math.ceil((total - currentPage) / perDay).toLong().coerceIn(1, 36_500)
        return FinishEstimate(left.toInt(), today.plusDays(left), perDay)
    }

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
     * Days read in the streak running up to today. Forgiving: it only ends after more than two
     * missed days in a week (see [Streaks]).
     */
    fun currentStreak(sessionDates: Collection<LocalDate>, today: LocalDate = LocalDate.now()): Int =
        Streaks.current(sessionDates, today)

    fun longestStreak(sessionDates: Collection<LocalDate>): Int = Streaks.longest(sessionDates)

    fun currentYear(): Int = Year.now().value
}
