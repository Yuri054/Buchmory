package com.buchmory.app.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

/**
 * Shares your reading streak with Gildroid Home's progress page: numbers only, never your books.
 * content://com.buchmory.app.progress/today
 */
class ProgressProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val cursor = MatrixCursor(COLUMNS)
        val context = context ?: return cursor
        if (!GildroidCallers.isGildroid(context)) throw SecurityException("Only Gildroid apps can read this.")
        val today = LocalDate.now()
        val sessions = runCatching {
            runBlocking { BuchmoryDatabase.get(context).sessionDao().getAll() }
        }.getOrDefault(emptyList())
        val dates = sessions.map { it.date }
        val todays = sessions.filter { it.date == today }
        val pages = todays.sumOf { it.pagesRead }
        val minutes = todays.sumOf { it.durationSeconds } / 60
        val summary = when {
            todays.isEmpty() -> "Nothing read yet today"
            pages > 0 && minutes > 0 -> "${plural(pages, "page")} in ${minutes} min today"
            pages > 0 -> "${plural(pages, "page")} today"
            minutes > 0 -> "$minutes min today"
            else -> "Read today"
        }
        cursor.addRow(
            arrayOf<Any?>(
                "Days read",
                ReadingStats.currentStreak(dates, today),
                ReadingStats.longestStreak(dates),
                if (todays.isNotEmpty()) 1 else 0,
                summary,
                -1.0, // Buchmory has no daily goal, so there's nothing to measure against.
            ),
        )
        return cursor
    }

    private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.gildroid.progress"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0

    private companion object {
        /** The Gildroid progress columns: see Gildroid Home's Progress.kt. */
        val COLUMNS = arrayOf("name", "streak", "best", "done_today", "summary", "progress")
    }
}
