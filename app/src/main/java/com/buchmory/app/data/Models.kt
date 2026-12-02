package com.buchmory.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class ReadingStatus(val label: String) {
    READING("Reading"),
    WANT_TO_READ("Want to read"),
    FINISHED("Finished"),
    PAUSED("Paused"),
    DROPPED("Dropped"),
}

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String = "",
    val publisher: String = "",
    val totalPages: Int = 0,
    val currentPage: Int = 0,
    val status: ReadingStatus = ReadingStatus.WANT_TO_READ,
    /** 0 = unrated, otherwise 1..5 */
    val rating: Int = 0,
    val coverPath: String? = null,
    val review: String = "",
    val startDate: LocalDate? = null,
    val finishDate: LocalDate? = null,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val isbn: String = "",
    @ColumnInfo(defaultValue = "''") val description: String = "",
    /** Date the reader wants to finish by. */
    val targetDate: LocalDate? = null,
)

/** Reading progress between 0 and 1. */
fun Book.progress(): Float =
    if (totalPages <= 0) 0f else (currentPage.toFloat() / totalPages).coerceIn(0f, 1f)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId"), Index("date")],
)
data class ReadingSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val date: LocalDate,
    val startPage: Int,
    val endPage: Int,
    val durationSeconds: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val pagesRead: Int get() = (endPage - startPage).coerceAtLeast(0)
}

@Entity(
    tableName = "memos",
    foreignKeys = [
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("bookId")],
)
data class Memo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val text: String,
    /** Page the memo refers to, or null. */
    val page: Int? = null,
    /** True when the memo is a quote from the book rather than the reader's own thought. */
    val isQuote: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A reading session joined with the book it belongs to. */
data class SessionEntry(
    @Embedded val session: ReadingSession,
    val bookTitle: String,
    val coverPath: String?,
)

/** A memo joined with the book it belongs to. */
data class MemoEntry(
    @Embedded val memo: Memo,
    val bookTitle: String,
    val bookAuthor: String,
    val coverPath: String?,
)

data class BookCount(val bookId: Long, val count: Int)
