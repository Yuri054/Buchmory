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

enum class BookFormat(val label: String) {
    PAPERBACK("Paperback"),
    HARDCOVER("Hardcover"),
    EBOOK("E-book"),
    AUDIOBOOK("Audiobook"),
}

/** How progress is tracked: by page number, or by percentage (handy for e-books and audiobooks). */
enum class ProgressUnit(val label: String) {
    PAGE("Pages"),
    PERCENT("Percent"),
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
    @ColumnInfo(defaultValue = "'PAPERBACK'") val format: BookFormat = BookFormat.PAPERBACK,
    @ColumnInfo(defaultValue = "'PAGE'") val progressUnit: ProgressUnit = ProgressUnit.PAGE,
    /** Genres / topics, e.g. "History". Stored without a leading '#'. */
    @ColumnInfo(defaultValue = "''") val tags: List<String> = emptyList(),
)

/** Normalises user- or import-supplied tags: trims, drops '#', removes duplicates. */
fun cleanTags(raw: Iterable<String>): List<String> =
    raw.map { it.trim().removePrefix("#").trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

/** Parses "#History #Politics" or "History, Politics". */
fun parseTags(text: String): List<String> =
    cleanTags(if (text.contains(',')) text.split(',') else text.split(Regex("\\s+(?=#)|^#")))

/** Total in the book's progress unit (100 for percent), or 0 when unknown. */
val Book.total: Int get() = if (progressUnit == ProgressUnit.PERCENT) 100 else totalPages

/** "p. 42" or "42%", depending on the book's progress unit. */
fun Book.position(value: Int): String =
    if (progressUnit == ProgressUnit.PERCENT) "$value%" else "p. $value"

/** "16 pages" or "16%" for an amount read. */
fun Book.amount(value: Int): String =
    if (progressUnit == ProgressUnit.PERCENT) "$value%" else if (value == 1) "1 page" else "$value pages"

/** Reading progress between 0 and 1. */
fun Book.progress(): Float =
    if (total <= 0) 0f else (currentPage.toFloat() / total).coerceIn(0f, 1f)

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
    /** A photo of the page, stored in the app's files, or null. */
    val photoPath: String? = null,
)

/**
 * An interesting word met while reading, with the same fields a Word Nerd
 * entry has so it can be sent there.
 */
@Entity(
    tableName = "words",
    foreignKeys = [
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("bookId")],
)
data class SavedWord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The book it was found in, or null. */
    val bookId: Long? = null,
    val word: String,
    val pronunciation: String = "",
    val partOfSpeech: String = "",
    val definition: String = "",
    val origin: String = "",
    val example: String = "",
    val page: Int? = null,
    /** Last time it was sent to Word Nerd, or null if never. */
    val sentAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A saved word with the title and author of its book, if any. */
data class WordEntry(
    @Embedded val word: SavedWord,
    val bookTitle: String?,
    val bookAuthor: String?,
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
