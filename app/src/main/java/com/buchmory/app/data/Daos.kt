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
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE bookId = :bookId ORDER BY date DESC, createdAt DESC")
    fun observeForBook(bookId: Long): Flow<List<ReadingSession>>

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
}
