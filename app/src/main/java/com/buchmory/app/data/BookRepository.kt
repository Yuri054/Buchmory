package com.buchmory.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val db: BuchmoryDatabase,
) {
    private val books = db.bookDao()
    private val sessions = db.sessionDao()
    private val memos = db.memoDao()
    private val words = db.wordDao()
    private val dictionary = WordLookupService()
    private val search = BookSearchService()

    /** Short messages to show after logging, e.g. the estimated finish date. */
    val logMessages = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** A book that has just become finished, however it happened, for the celebration. */
    val finishedBooks = kotlinx.coroutines.flow.MutableSharedFlow<Book>(extraBufferCapacity = 2)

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

    suspend fun saveBook(book: Book): Long {
        if (book.id == 0L) return books.insert(book)
        val before = books.get(book.id)
        books.update(book)
        if (before != null && before.status != ReadingStatus.FINISHED && book.status == ReadingStatus.FINISHED) finishedBooks.tryEmit(book)
        return book.id
    }

    suspend fun deleteBook(book: Book) {
        val photos = memos.getForBook(book.id).mapNotNull { it.photoPath }
        books.delete(book)
        photos.forEach { MemoPhotos.delete(it) }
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
        /** When the session started; defaults to the current time of day on [date]. */
        startedAt: Long = LocalDateTime.of(date, LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    ) {
        val updated = db.withTransaction {
            insertReading(bookId, endPage, durationSeconds, date, startedAt)
        } ?: return
        val estimate = ReadingStats.finishEstimate(
            sessions.getForBook(bookId), updated.currentPage, updated.total, updated.startDate,
        ) ?: return
        logMessages.tryEmit("At this pace you'll finish ${updated.title} in ${estimate.inWords()} (${estimate.dateText(LocalDate.now())})")
    }

    private suspend fun insertReading(
        bookId: Long,
        endPage: Int,
        durationSeconds: Long,
        date: LocalDate,
        startedAt: Long,
    ): Book? {
        val book = books.get(bookId) ?: return null
        val total = book.total
        val clampedEnd = if (total > 0) endPage.coerceIn(0, total) else endPage.coerceAtLeast(0)
        sessions.insert(
            ReadingSession(
                bookId = bookId,
                date = date,
                startPage = book.currentPage,
                endPage = clampedEnd,
                durationSeconds = durationSeconds,
                createdAt = startedAt,
            )
        )
        val finished = total > 0 && clampedEnd >= total
        val newStatus = when {
            finished -> ReadingStatus.FINISHED
            book.status == ReadingStatus.FINISHED -> ReadingStatus.FINISHED
            else -> ReadingStatus.READING
        }
        val updated = book.copy(
            currentPage = maxOf(book.currentPage, clampedEnd),
            status = newStatus,
            startDate = book.startDate ?: date,
            finishDate = if (finished) book.finishDate ?: date else book.finishDate,
        )
        books.update(updated)
        if (book.status != ReadingStatus.FINISHED && newStatus == ReadingStatus.FINISHED) finishedBooks.tryEmit(updated)
        return updated
    }

    /** Saves an edited session and keeps the book's current page in line with its history. */
    suspend fun updateSession(original: ReadingSession, updated: ReadingSession) = db.withTransaction {
        sessions.update(updated)
        val book = books.get(updated.bookId) ?: return@withTransaction
        if (book.currentPage == original.endPage || updated.endPage > book.currentPage) {
            val latest = sessions.maxEndPage(book.id) ?: return@withTransaction
            books.update(book.copy(currentPage = latest))
        }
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
        if (memo.id == 0L) {
            memos.insert(memo)
        } else {
            val old = memos.get(memo.id)?.photoPath
            memos.update(memo)
            // The photo was replaced or removed.
            if (old != null && old != memo.photoPath) MemoPhotos.delete(old)
        }
    }

    suspend fun deleteMemo(memo: Memo) {
        memos.delete(memo)
        memo.photoPath?.let { MemoPhotos.delete(it) }
    }

    // ── Words ──
    fun observeAllWords(): Flow<List<WordEntry>> = words.observeAllEntries()
    fun observeWords(bookId: Long): Flow<List<SavedWord>> = words.observeForBook(bookId)
    suspend fun getWord(id: Long): SavedWord? = words.get(id)

    /** Inserts or updates; returns the word's id. */
    suspend fun saveWord(word: SavedWord): Long =
        if (word.id == 0L) words.insert(word) else word.id.also { words.update(word) }

    suspend fun deleteWord(word: SavedWord) = words.delete(word)
    suspend fun markWordSent(id: Long) = words.markSent(id, System.currentTimeMillis())
    suspend fun lookUpWord(word: String): WordLookupResult = dictionary.lookup(word)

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
