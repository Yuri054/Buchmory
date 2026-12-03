package com.buchmory.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observe(id: Long): Flow<Book?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): Book?

    @Insert
    suspend fun insert(book: Book): Long

    @Update
    suspend fun update(book: Book)

    @Delete
    suspend fun delete(book: Book)

    @Query("SELECT * FROM books")
    suspend fun getAll(): List<Book>

    @Insert
    suspend fun insertAll(books: List<Book>)

    @Query("DELETE FROM books")
    suspend fun deleteAll()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE bookId = :bookId ORDER BY date DESC, createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<ReadingSession>>

    @Query("SELECT * FROM sessions WHERE bookId = :bookId")
    suspend fun getForBook(bookId: Long): List<ReadingSession>

    @Query(
        """
        SELECT s.*, b.title AS bookTitle, b.coverPath AS coverPath
        FROM sessions s INNER JOIN books b ON s.bookId = b.id
        ORDER BY s.date DESC, s.createdAt DESC
        """
    )
    fun observeAllEntries(): Flow<List<SessionEntry>>

    @Insert
    suspend fun insert(session: ReadingSession): Long

    @Delete
    suspend fun delete(session: ReadingSession)

    @Update
    suspend fun update(session: ReadingSession)

    @Query("SELECT MAX(endPage) FROM sessions WHERE bookId = :bookId")
    suspend fun maxEndPage(bookId: Long): Int?

    @Query("SELECT * FROM sessions")
    suspend fun getAll(): List<ReadingSession>

    @Insert
    suspend fun insertAll(sessions: List<ReadingSession>)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()
}

@Dao
interface MemoDao {
    @Query("SELECT * FROM memos WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<Memo>>

    @Insert
    suspend fun insert(memo: Memo): Long

    @Update
    suspend fun update(memo: Memo)

    @Delete
    suspend fun delete(memo: Memo)

    @Query(
        """
        SELECT m.*, b.title AS bookTitle, b.author AS bookAuthor, b.coverPath AS coverPath
        FROM memos m INNER JOIN books b ON m.bookId = b.id
        ORDER BY m.createdAt DESC
        """
    )
    fun observeAllEntries(): Flow<List<MemoEntry>>

    @Query("SELECT bookId, COUNT(*) AS count FROM memos GROUP BY bookId")
    fun observeCounts(): Flow<List<BookCount>>

    @Query("SELECT * FROM memos")
    suspend fun getAll(): List<Memo>

    @Query("SELECT * FROM memos WHERE id = :id")
    suspend fun get(id: Long): Memo?

    @Query("SELECT * FROM memos WHERE bookId = :bookId")
    suspend fun getForBook(bookId: Long): List<Memo>

    @Insert
    suspend fun insertAll(memos: List<Memo>)

    @Query("DELETE FROM memos")
    suspend fun deleteAll()
}

@Dao
interface WordDao {
    @Query(
        """
        SELECT w.*, b.title AS bookTitle, b.author AS bookAuthor
        FROM words w LEFT JOIN books b ON w.bookId = b.id
        ORDER BY w.createdAt DESC
        """
    )
    fun observeAllEntries(): Flow<List<WordEntry>>

    @Query("SELECT * FROM words WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<SavedWord>>

    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun get(id: Long): SavedWord?

    @Insert
    suspend fun insert(word: SavedWord): Long

    @Update
    suspend fun update(word: SavedWord)

    @Delete
    suspend fun delete(word: SavedWord)

    @Query("UPDATE words SET sentAt = :time WHERE id = :id")
    suspend fun markSent(id: Long, time: Long)

    @Query("SELECT * FROM words")
    suspend fun getAll(): List<SavedWord>

    @Insert
    suspend fun insertAll(words: List<SavedWord>)

    @Query("DELETE FROM words")
    suspend fun deleteAll()
}
