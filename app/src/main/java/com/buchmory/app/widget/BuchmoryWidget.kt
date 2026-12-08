package com.buchmory.app.widget

import android.content.Context
import com.buchmory.app.data.BuchmoryDatabase
import com.buchmory.app.data.ReadingStats
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.data.position
import com.buchmory.app.data.progress
import com.buchmory.app.data.total
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import kotlin.math.roundToInt

/** The book you're in the middle of (the one read most recently), how far in you are, and the reading streak. */
class BuchmoryWidget : GildroidWidget() {
    override fun content(context: Context): WidgetContent = runBlocking {
        val db = BuchmoryDatabase.get(context)
        val sessions = db.sessionDao().getAll()
        val lastRead = sessions.groupBy { it.bookId }.mapValues { (_, s) -> s.maxOf { it.createdAt } }
        val book = db.bookDao().getAll()
            .filter { it.status == ReadingStatus.READING }
            .maxByOrNull { lastRead[it.id] ?: it.createdAt }
        val streak = ReadingStats.currentStreak(sessions.map { it.date }, LocalDate.now())
        if (book == null) {
            WidgetContent("Nothing on the go", "Start a book in Buchmory and it shows here", streak = streak)
        } else {
            val where = if (book.total > 0) {
                "${book.position(book.currentPage)} of ${book.total} · ${(book.progress() * 100).roundToInt()}%"
            } else {
                book.position(book.currentPage)
            }
            WidgetContent(
                headline = book.title,
                detail = listOf(book.author, where).filter { it.isNotBlank() }.joinToString("\n"),
                progress = if (book.total > 0) book.progress().toDouble() else null,
                streak = streak,
            )
        }
    }
}
