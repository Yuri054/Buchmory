package com.buchmory.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * Imports a Bookmory backup (".bookmory" file: a zip holding a SQLite key/value database
 * and any custom cover images). Books are added to the library; ones already in it
 * (same title and author, or same ISBN) are skipped.
 */
class BookmoryImporter(
    private val context: Context,
    private val db: BuchmoryDatabase,
    private val search: BookSearchService = BookSearchService(),
) {
    data class Result(val books: Int, val sessions: Int, val notes: Int, val skipped: Int)

    suspend fun import(uri: Uri): Result = withContext(Dispatchers.IO) {
        val work = File(context.cacheDir, "bookmory-import").apply { deleteRecursively(); mkdirs() }
        try {
            var dbFile: File? = null
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open the file")
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name
                    // Only the database and images are needed; never write outside the work folder.
                    val keep = name.endsWith(".db") || name.startsWith("images/")
                    if (!keep || name.contains("..")) continue
                    val target = File(work, name)
                    target.parentFile?.mkdirs()
                    target.outputStream().use { zip.copyTo(it) }
                    if (name.endsWith(".db") && dbFile == null) dbFile = target
                }
            }
            val file = dbFile ?: throw IOException("This doesn't look like a Bookmory backup")

            val (bookRecords, noteRecords) = readStores(file)
            val parsed = BookmoryParser.parse(bookRecords, noteRecords)
            if (parsed.isEmpty() && bookRecords.isNotEmpty()) throw IOException("Couldn't read the books in this backup")

            val existing = db.bookDao().getAll()
            fun key(b: Book) = b.title.lowercase().filter(Char::isLetterOrDigit) + "|" +
                b.author.lowercase().filter(Char::isLetterOrDigit)
            val existingKeys = existing.map(::key).toHashSet()
            val existingIsbns = existing.mapNotNull { it.isbn.takeIf(String::isNotBlank) }.toHashSet()
            val fresh = parsed.filter { key(it.book) !in existingKeys && (it.book.isbn.isBlank() || it.book.isbn !in existingIsbns) }

            // Covers first (network), outside the database transaction.
            val covers = fresh.map { item -> item.coverSource?.let { cover(it, work) } }

            var sessionCount = 0
            var noteCount = 0
            db.withTransaction {
                fresh.forEachIndexed { i, item ->
                    val id = db.bookDao().insert(item.book.copy(coverPath = covers[i]))
                    db.sessionDao().insertAll(item.sessions.map { it.copy(bookId = id) })
                    db.memoDao().insertAll(item.memos.map { it.copy(bookId = id) })
                    sessionCount += item.sessions.size
                    noteCount += item.memos.size
                }
            }
            Result(fresh.size, sessionCount, noteCount, parsed.size - fresh.size)
        } finally {
            work.deleteRecursively()
        }
    }

    /** Reads the live (not deleted) records of the "books" and notes stores. */
    private fun readStores(file: File): Pair<List<Pair<String, String>>, List<Pair<String, String>>> {
        val database = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        database.use { sql ->
            fun store(vararg names: String): List<Pair<String, String>> {
                val placeholders = names.joinToString(",") { "?" }
                sql.rawQuery(
                    "SELECT key, value FROM entry WHERE store IN ($placeholders) AND (deleted IS NULL OR deleted = 0) AND value IS NOT NULL",
                    names,
                ).use { c ->
                    val out = mutableListOf<Pair<String, String>>()
                    while (c.moveToNext()) {
                        val key = if (c.getType(0) == android.database.Cursor.FIELD_TYPE_BLOB) String(c.getBlob(0)) else c.getString(0)
                        out += key to c.getString(1)
                    }
                    return out
                }
            }
            return store("books") to store("notes", "note")
        }
    }

    /** Downloads a web cover, or copies one bundled in the backup, into app storage. */
    private suspend fun cover(source: String, work: File): String? {
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val target = File(dir, "${UUID.randomUUID()}.jpg")
        return runCatching {
            if (source.startsWith("http")) {
                search.download(source.replaceFirst("http://", "https://"), target)
            } else {
                val bundled = File(work, "images/books/${File(source).name}")
                if (!bundled.exists()) return null
                bundled.copyTo(target, overwrite = true)
            }
            target.absolutePath
        }.getOrElse {
            target.delete()
            null
        }
    }
}
