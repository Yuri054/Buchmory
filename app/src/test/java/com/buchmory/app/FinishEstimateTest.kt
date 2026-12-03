package com.buchmory.app

import com.buchmory.app.data.ReadingSession
import com.buchmory.app.data.ReadingStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FinishEstimateTest {
    private val today = LocalDate.of(2026, 12, 3)
    private fun s(daysAgo: Long, from: Int, to: Int) = ReadingSession(bookId = 1, date = today.minusDays(daysAgo), startPage = from, endPage = to)

    @Test
    fun usesPagesPerDaySinceStarting() {
        // 100 pages over 4 days (counting today) = 25/day; 200 left → 8 days.
        val e = ReadingStats.finishEstimate(listOf(s(3, 0, 60), s(1, 60, 100)), 100, 300, today.minusDays(3), today)!!
        assertEquals(25.0, e.perDay, 0.001)
        assertEquals(8, e.daysLeft)
        assertEquals(LocalDate.of(2026, 12, 11), e.date)
    }

    @Test
    fun roundsUpAndCountsTodayAsADay() {
        val e = ReadingStats.finishEstimate(listOf(s(0, 0, 30)), 30, 100, today, today)!!
        assertEquals(3, e.daysLeft) // 70 left at 30/day
    }

    @Test
    fun nothingToEstimate() {
        assertNull(ReadingStats.finishEstimate(emptyList(), 0, 300, null, today))
        assertNull(ReadingStats.finishEstimate(listOf(s(0, 0, 30)), 30, 0, today, today))
        assertNull(ReadingStats.finishEstimate(listOf(s(0, 0, 300)), 300, 300, today, today))
    }
}
