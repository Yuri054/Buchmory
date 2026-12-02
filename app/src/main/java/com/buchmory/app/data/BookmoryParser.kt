package com.buchmory.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

/** A book read from a Bookmory export, with its history, ready to insert. */
data class ImportedBook(
    val book: Book,
    /** Cover: an https URL, or a path inside the export archive. */
    val coverSource: String?,
    val sessions: List<ReadingSession>,
    val memos: List<Memo>,
)

/**
 * Converts Bookmory's records (a sembast key/value store: one JSON document per book)
 * into Buchmory books, sessions and notes. Pure Kotlin so it can be unit tested.
 *
 * Each Bookmory "read" (first read, re-read…) has a page log: every time the reader
 * saved their page. Consecutive log entries become reading sessions.
 */
object BookmoryParser {

    /** Bookmory stores "no end yet" as JavaScript's max date. */
    private const val MAX_DATE = 8_640_000_000_000_000L

    fun parse(
        books: List<Pair<String, String>>,
        notes: List<Pair<String, String>> = emptyList(),
        defaultZone: ZoneId = ZoneId.systemDefault(),
    ): List<ImportedBook> {
        val notesByBook = notes.mapNotNull { (_, json) -> runCatching { JSONObject(json) }.getOrNull() }
            .groupBy { it.firstString("bid", "book_key", "book_id", "bookKey") }
        return books.mapNotNull { (key, json) ->
            runCatching { parseBook(key, JSONObject(json), notesByBook[key].orEmpty(), defaultZone) }.getOrNull()
        }
    }

    private fun parseBook(key: String, o: JSONObject, notes: List<JSONObject>, zone: ZoneId): ImportedBook? {
        val title = o.optString("title").trim()
        if (title.isEmpty()) return null

        val unit = if (o.optString("page_type") == "PERCENT") ProgressUnit.PERCENT else ProgressUnit.PAGE
        val reads = o.optJSONArray("reads").objects().sortedBy { it.optInt("nth") }

        // Page logs → sessions. Each read starts again from page 0.
        val sessions = mutableListOf<ReadingSession>()
        for (read in reads) {
            var previous = 0
            val logs = read.optJSONArray("page_log_list").objects().sortedBy { it.optLong("created_at") }
            for (log in logs) {
                val page = log.optDouble("page", 0.0).roundToInt()
                val at = log.optLong("created_at")
                if (at <= 0) continue
                sessions += ReadingSession(
                    bookId = 0,
                    date = localDate(at, log, zone),
                    startPage = minOf(previous, page),
                    endPage = page,
                    createdAt = at,
                )
                previous = page
            }
        }

        val lastRead = reads.lastOrNull()
        val statusText = o.optJSONArray("status_list").strings().lastOrNull()
            ?: lastRead?.optString("status").orEmpty()
        val status = when {
            statusText.contains("READING") -> ReadingStatus.READING
            statusText.contains("DONE") || statusText.contains("FINISH") -> ReadingStatus.FINISHED
            statusText.contains("PAUSE") -> ReadingStatus.PAUSED
            statusText.contains("GIVE") || statusText.contains("DROP") || statusText.contains("STOP") -> ReadingStatus.DROPPED
            else -> ReadingStatus.WANT_TO_READ
        }

        val firstStart = reads.map { it.optLong("start") }.firstOrNull { it in 1 until MAX_DATE }
        val doneRead = reads.lastOrNull { it.optString("status") == "DONE" }
        val finishAt = doneRead?.optLong("end")?.takeIf { it in 1 until MAX_DATE }
        val star = o.optDoubleOrNull("last_read_done_star") ?: doneRead?.optDoubleOrNull("star") ?: 0.0
        val review = reads.mapNotNull { r -> r.optStringOrNull("comment")?.trim()?.takeIf { it.isNotEmpty() } }.lastOrNull()

        val totalPages = (lastRead?.optDouble("total_page") ?: o.optDouble("total_page", 0.0)).let {
            if (it.isNaN()) 0 else it.roundToInt()
        }
        val currentPage = o.optDouble("cur_page", lastRead?.optDouble("page") ?: 0.0).let {
            if (it.isNaN()) 0 else it.roundToInt()
        }

        val authors = o.optJSONArray("authors").strings().ifEmpty { listOfNotNull(o.optStringOrNull("author")) }
        val image = o.optStringOrNull("image")

        val book = Book(
            title = title,
            author = authors.joinToString(", "),
            publisher = o.optString("publisher").trim(),
            totalPages = if (unit == ProgressUnit.PERCENT) 0 else totalPages,
            currentPage = if (status == ReadingStatus.FINISHED && unit == ProgressUnit.PAGE && totalPages > 0) totalPages else currentPage,
            status = status,
            rating = star.roundToInt().coerceIn(0, 5),
            review = review.orEmpty(),
            startDate = firstStart?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() },
            finishDate = finishAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() },
            createdAt = o.optLong("created_at").takeIf { it > 0 } ?: System.currentTimeMillis(),
            isbn = o.optString("isbn").trim(),
            description = o.optString("description").trim(),
            format = when (o.optString("book_type").lowercase()) {
                "ebook" -> BookFormat.EBOOK
                "audiobook" -> BookFormat.AUDIOBOOK
                "hardcover", "hardcoverbook" -> BookFormat.HARDCOVER
                else -> BookFormat.PAPERBACK
            },
            progressUnit = unit,
            tags = parseTags(o.optString("tags")),
        )

        val memos = notes.mapNotNull { n ->
            val text = n.firstString("content", "text", "note", "body", "plain_text").trim()
            if (text.isEmpty()) return@mapNotNull null
            Memo(
                bookId = 0,
                text = text,
                page = n.optDoubleOrNull("page")?.roundToInt()?.takeIf { it > 0 },
                isQuote = n.optString("type").contains("quote", ignoreCase = true) ||
                    n.optString("note_type").contains("quote", ignoreCase = true),
                createdAt = n.optLong("created_at").takeIf { it > 0 } ?: System.currentTimeMillis(),
            )
        }

        return ImportedBook(
            book = book,
            coverSource = image?.takeIf { it.isNotBlank() },
            sessions = sessions,
            memos = memos,
        )
    }

    /** The day a log entry was made, in the time zone the reader was in at the time. */
    private fun localDate(at: Long, log: JSONObject, fallback: ZoneId): LocalDate {
        val instant = Instant.ofEpochMilli(at)
        val zoneName = log.optStringOrNull("recorded_tz_name")
        val zone: ZoneId = zoneName?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: log.optIntOrNull("recorded_tz_offset")?.let { ZoneOffset.ofTotalSeconds(it) }
            ?: fallback
        return instant.atZone(zone).toLocalDate()
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).trim().takeIf(String::isNotEmpty) }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun JSONObject.firstString(vararg keys: String): String =
        keys.firstNotNullOfOrNull { k -> optStringOrNull(k)?.takeIf { it.isNotBlank() } }.orEmpty()
}
