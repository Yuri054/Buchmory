package com.buchmory.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backs the whole library up to a single .zip file (data as JSON plus cover images)
 * and restores it again. The user picks the file, e.g. on Google Drive or local storage.
 */
class BackupManager(private val context: Context, private val db: BuchmoryDatabase) {

    data class Summary(val books: Int, val sessions: Int, val memos: Int, val words: Int = 0)

    private val coversDir get() = File(context.filesDir, "covers")

    suspend fun export(uri: Uri): Summary = withContext(Dispatchers.IO) {
        val books = db.bookDao().getAll()
        val sessions = db.sessionDao().getAll()
        val memos = db.memoDao().getAll()
        val words = db.wordDao().getAll()
        val json = JSONObject()
            .put("format", "buchmory-backup")
            .put("version", 1)
            .put("books", JSONArray(books.map { it.toJson() }))
            .put("sessions", JSONArray(sessions.map { it.toJson() }))
            .put("memos", JSONArray(memos.map { it.toJson() }))
            .put("words", JSONArray(words.map { it.toJson() }))
        val out = context.contentResolver.openOutputStream(uri) ?: throw IOException("Can't write the file")
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(json.toString().toByteArray())
            zip.closeEntry()
            books.mapNotNull { it.coverPath?.let(::File) }.filter { it.exists() }.forEach { file ->
                zip.putNextEntry(ZipEntry("covers/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            memos.mapNotNull { it.photoPath?.let(::File) }.filter { it.exists() }.forEach { file ->
                zip.putNextEntry(ZipEntry("photos/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        Summary(books.size, sessions.size, memos.size, words.size)
    }

    /** Replaces all current data with the backup's contents. */
    suspend fun restore(uri: Uri): Summary = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        val photoStaging = File(context.cacheDir, "restore-photos").apply { deleteRecursively(); mkdirs() }
        var data: String? = null
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open the file")
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == DATA_ENTRY -> data = zip.readBytes().decodeToString()
                    entry.name.startsWith("covers/") && !entry.isDirectory -> {
                        val name = File(entry.name).name // drop any path parts
                        File(staging, name).outputStream().use { zip.copyTo(it) }
                    }
                    entry.name.startsWith("photos/") && !entry.isDirectory -> {
                        val name = File(entry.name).name
                        File(photoStaging, name).outputStream().use { zip.copyTo(it) }
                    }
                }
            }
        }
        val json = JSONObject(data ?: throw IOException("This isn't a Buchmory backup"))
        if (json.optString("format") != "buchmory-backup") throw IOException("This isn't a Buchmory backup")

        val books = json.getJSONArray("books").objects().map { bookFromJson(it) }
        val sessions = json.getJSONArray("sessions").objects().map { sessionFromJson(it) }
        val memos = json.getJSONArray("memos").objects().map { memoFromJson(it) }
        // Older backups have no words.
        val words = json.optJSONArray("words")?.objects()?.map { wordFromJson(it) }.orEmpty()

        // Swap the cover images in, then the data.
        coversDir.deleteRecursively()
        coversDir.mkdirs()
        staging.listFiles()?.forEach { it.renameTo(File(coversDir, it.name)) }
        staging.deleteRecursively()
        val photosDir = MemoPhotos.dir(context)
        photosDir.deleteRecursively()
        photosDir.mkdirs()
        photoStaging.listFiles()?.forEach { it.renameTo(File(photosDir, it.name)) }
        photoStaging.deleteRecursively()

        db.withTransaction {
            db.wordDao().deleteAll()
            db.memoDao().deleteAll()
            db.sessionDao().deleteAll()
            db.bookDao().deleteAll()
            db.bookDao().insertAll(books)
            db.sessionDao().insertAll(sessions)
            db.memoDao().insertAll(memos)
            db.wordDao().insertAll(words)
        }
        Summary(books.size, sessions.size, memos.size, words.size)
    }

    private fun Book.toJson() = JSONObject()
        .put("id", id).put("title", title).put("author", author).put("publisher", publisher)
        .put("totalPages", totalPages).put("currentPage", currentPage).put("status", status.name)
        .put("rating", rating).put("cover", coverPath?.let { File(it).name } ?: JSONObject.NULL)
        .put("review", review).put("startDate", startDate.str()).put("finishDate", finishDate.str())
        .put("targetDate", targetDate.str()).put("createdAt", createdAt)
        .put("isbn", isbn).put("description", description)
        .put("format", format.name).put("progressUnit", progressUnit.name)
        .put("tags", JSONArray(tags))

    private fun bookFromJson(o: JSONObject) = Book(
        id = o.getLong("id"),
        title = o.getString("title"),
        author = o.optString("author"),
        publisher = o.optString("publisher"),
        totalPages = o.optInt("totalPages"),
        currentPage = o.optInt("currentPage"),
        status = runCatching { ReadingStatus.valueOf(o.getString("status")) }.getOrDefault(ReadingStatus.WANT_TO_READ),
        rating = o.optInt("rating"),
        coverPath = o.optNullableString("cover")?.let { File(coversDir, File(it).name).absolutePath },
        review = o.optString("review"),
        startDate = o.optDate("startDate"),
        finishDate = o.optDate("finishDate"),
        targetDate = o.optDate("targetDate"),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        isbn = o.optString("isbn"),
        description = o.optString("description"),
        format = runCatching { BookFormat.valueOf(o.getString("format")) }.getOrDefault(BookFormat.PAPERBACK),
        progressUnit = runCatching { ProgressUnit.valueOf(o.getString("progressUnit")) }.getOrDefault(ProgressUnit.PAGE),
        tags = o.optJSONArray("tags")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
    )

    private fun ReadingSession.toJson() = JSONObject()
        .put("id", id).put("bookId", bookId).put("date", date.toString())
        .put("startPage", startPage).put("endPage", endPage)
        .put("durationSeconds", durationSeconds).put("createdAt", createdAt)

    private fun sessionFromJson(o: JSONObject) = ReadingSession(
        id = o.getLong("id"),
        bookId = o.getLong("bookId"),
        date = LocalDate.parse(o.getString("date")),
        startPage = o.optInt("startPage"),
        endPage = o.optInt("endPage"),
        durationSeconds = o.optLong("durationSeconds"),
        createdAt = o.optLong("createdAt"),
    )

    private fun Memo.toJson() = JSONObject()
        .put("id", id).put("bookId", bookId).put("text", text)
        .put("page", page ?: JSONObject.NULL).put("isQuote", isQuote).put("createdAt", createdAt)
        .put("photo", photoPath?.let { File(it).name } ?: JSONObject.NULL)

    private fun memoFromJson(o: JSONObject) = Memo(
        id = o.getLong("id"),
        bookId = o.getLong("bookId"),
        text = o.getString("text"),
        page = if (o.isNull("page")) null else o.optInt("page"),
        isQuote = o.optBoolean("isQuote"),
        createdAt = o.optLong("createdAt"),
        photoPath = if (o.has("photo")) {
            o.optNullableString("photo")?.let { File(MemoPhotos.dir(context), File(it).name).absolutePath }
        } else null,
    )

    private fun SavedWord.toJson() = JSONObject()
        .put("id", id).put("bookId", bookId ?: JSONObject.NULL).put("word", word)
        .put("pronunciation", pronunciation).put("partOfSpeech", partOfSpeech)
        .put("definition", definition).put("origin", origin).put("example", example)
        .put("page", page ?: JSONObject.NULL).put("sentAt", sentAt ?: JSONObject.NULL)
        .put("createdAt", createdAt)

    private fun wordFromJson(o: JSONObject) = SavedWord(
        id = o.getLong("id"),
        bookId = if (o.isNull("bookId")) null else o.optLong("bookId"),
        word = o.getString("word"),
        pronunciation = o.optString("pronunciation"),
        partOfSpeech = o.optString("partOfSpeech"),
        definition = o.optString("definition"),
        origin = o.optString("origin"),
        example = o.optString("example"),
        page = if (o.isNull("page")) null else o.optInt("page"),
        sentAt = if (o.isNull("sentAt")) null else o.optLong("sentAt"),
        createdAt = o.optLong("createdAt"),
    )

    private fun LocalDate?.str(): Any = this?.toString() ?: JSONObject.NULL
    private fun JSONObject.optNullableString(key: String) = if (isNull(key)) null else optString(key).ifEmpty { null }
    private fun JSONObject.optDate(key: String) = optNullableString(key)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }

    private companion object {
        const val DATA_ENTRY = "buchmory.json"
    }
}
