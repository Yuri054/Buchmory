package com.buchmory.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val db: BuchmoryDatabase,
) {
    private val books = db.bookDao()
    private val sessions = db.sessionDao()
    private val memos = db.memoDao()
    private val search = BookSearchService()

    /** Online search across Google Books and Open Library. */
    suspend fun searchBooks(query: String, language: SearchLanguage = SearchLanguage.ANY): List<BookSearchResult> =
        search.search(query, language)

    /** Downloads a cover from a search result into app storage. */
    suspend fun importCoverFromUrl(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "covers").apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            search.download(url, file)
            file.absolutePath
        }.getOrNull()
    }

    fun observeBooks(): Flow<List<Book>> = books.observeAll()
    fun observeBook(id: Long): Flow<Book?> = books.observe(id)
    fun observeSessions(bookId: Long): Flow<List<ReadingSession>> = sessions.observeForBook(bookId)
    fun observeAllSessions(): Flow<List<SessionEntry>> = sessions.observeAllEntries()
    fun observeMemos(bookId: Long): Flow<List<Memo>> = memos.observeForBook(bookId)
    fun observeAllMemos(): Flow<List<MemoEntry>> = memos.observeAllEntries()
    fun observeMemoCounts(): Flow<List<BookCount>> = memos.observeCounts()

    suspend fun getBook(id: Long): Book? = books.get(id)

    suspend fun saveBook(book: Book): Long =
        if (book.id == 0L) books.insert(book) else book.id.also { books.update(book) }

    suspend fun deleteBook(book: Book) {
        books.delete(book)
        book.coverPath?.let { deleteCover(it) }
    }

    /**
     * Records a reading session that ends on [endPage] and advances the book's progress.
     * Starting to read moves the book to "Reading"; reaching the last page marks it finished.
     */
    suspend fun logReading(
        bookId: Long,
        endPage: Int,
        durationSeconds: Long,
        date: LocalDate,
    ) = db.withTransaction {
        val book = books.get(bookId) ?: return@withTransaction
        val clampedEnd = if (book.totalPages > 0) endPage.coerceIn(0, book.totalPages) else endPage.coerceAtLeast(0)
        sessions.insert(
            ReadingSession(
                bookId = bookId,
                date = date,
                startPage = book.currentPage,
                endPage = clampedEnd,
                durationSeconds = durationSeconds,
            )
        )
        val finished = book.totalPages > 0 && clampedEnd >= book.totalPages
        val newStatus = when {
            finished -> ReadingStatus.FINISHED
            book.status == ReadingStatus.FINISHED -> ReadingStatus.FINISHED
            else -> ReadingStatus.READING
        }
        books.update(
            book.copy(
                currentPage = maxOf(book.currentPage, clampedEnd),
                status = newStatus,
                startDate = book.startDate ?: date,
                finishDate = if (finished) book.finishDate ?: date else book.finishDate,
            )
        )
    }

    /** Deletes a session; removing the latest one rolls the book's page back to where it started. */
    suspend fun deleteSession(session: ReadingSession) = db.withTransaction {
        sessions.delete(session)
        val book = books.get(session.bookId) ?: return@withTransaction
        if (book.currentPage == session.endPage && session.startPage < session.endPage) {
            books.update(book.copy(currentPage = session.startPage))
        }
    }

    suspend fun saveMemo(memo: Memo) {
        if (memo.id == 0L) memos.insert(memo) else memos.update(memo)
    }

    suspend fun deleteMemo(memo: Memo) = memos.delete(memo)

    /** Copies a picked image into app storage so it survives the picker's temporary grant. */
    suspend fun importCover(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "covers").apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { input.copyTo(it) }
            } ?: return@runCatching null
            file.absolutePath
        }.getOrNull()
    }

    suspend fun deleteCover(path: String) = withContext(Dispatchers.IO) {
        File(path).takeIf { it.parentFile?.name == "covers" }?.delete()
    }
}
