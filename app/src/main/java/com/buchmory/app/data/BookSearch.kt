package com.buchmory.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class SearchSource(val label: String) {
    GOOGLE_BOOKS("Google Books"),
    OPEN_LIBRARY("Open Library"),
}

/** Language filter for online search, with the codes each catalogue expects. */
enum class SearchLanguage(val label: String, val googleCode: String, val openLibraryCode: String) {
    ANY("Any language", "", ""),
    ENGLISH("English", "en", "eng"),
    GERMAN("German", "de", "ger"),
    FRENCH("French", "fr", "fre"),
    SPANISH("Spanish", "es", "spa"),
    ITALIAN("Italian", "it", "ita"),
    PORTUGUESE("Portuguese", "pt", "por"),
    DUTCH("Dutch", "nl", "dut"),
    RUSSIAN("Russian", "ru", "rus"),
    POLISH("Polish", "pl", "pol"),
    JAPANESE("Japanese", "ja", "jpn"),
    KOREAN("Korean", "ko", "kor"),
    CHINESE("Chinese", "zh", "chi"),
}

/** One book found by online search. */
data class BookSearchResult(
    val title: String,
    val subtitle: String = "",
    val authors: List<String> = emptyList(),
    val publisher: String = "",
    val year: Int? = null,
    val pageCount: Int = 0,
    val isbn: String = "",
    val coverUrl: String? = null,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val source: SearchSource,
) {
    fun toJson(): String = JSONObject()
        .put("title", title)
        .put("subtitle", subtitle)
        .put("authors", JSONArray(authors))
        .put("publisher", publisher)
        .put("year", year ?: JSONObject.NULL)
        .put("pageCount", pageCount)
        .put("isbn", isbn)
        .put("coverUrl", coverUrl ?: JSONObject.NULL)
        .put("description", description)
        .put("tags", JSONArray(tags))
        .put("source", source.name)
        .toString()

    companion object {
        fun fromJson(json: String): BookSearchResult? = runCatching {
            val o = JSONObject(json)
            BookSearchResult(
                title = o.getString("title"),
                subtitle = o.optString("subtitle"),
                authors = o.optJSONArray("authors").strings(),
                publisher = o.optString("publisher"),
                year = if (o.isNull("year")) null else o.optInt("year"),
                pageCount = o.optInt("pageCount"),
                isbn = o.optString("isbn"),
                coverUrl = if (o.isNull("coverUrl")) null else o.optString("coverUrl"),
                description = o.optString("description"),
                tags = o.optJSONArray("tags").strings(),
                source = SearchSource.valueOf(o.getString("source")),
            )
        }.getOrNull()
    }
}

/**
 * Parsing and merging of search results. Kept free of networking so it can be unit tested.
 */
object BookSearchParser {

    private val isbnPattern = Regex("^(97[89])?\\d{9}[\\dX]$")
    private const val MAX_TAGS = 6

    /** Returns the query as a bare ISBN-10/13 if that's what the user typed, else null. */
    fun asIsbn(query: String): String? =
        query.replace("-", "").replace(" ", "").uppercase().takeIf { isbnPattern.matches(it) }

    fun parseGoogleBooks(body: String): List<BookSearchResult> {
        val items = JSONObject(body).optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { i ->
            val info = items.optJSONObject(i)?.optJSONObject("volumeInfo") ?: return@mapNotNull null
            val title = info.optString("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            val ids = info.optJSONArray("industryIdentifiers")
            val isbns = (0 until (ids?.length() ?: 0)).mapNotNull { ids?.optJSONObject(it) }
            val isbn = isbns.firstOrNull { it.optString("type") == "ISBN_13" }?.optString("identifier")
                ?: isbns.firstOrNull { it.optString("type") == "ISBN_10" }?.optString("identifier")
                ?: ""
            val images = info.optJSONObject("imageLinks")
            val cover = (images?.optString("thumbnail")?.takeIf { it.isNotEmpty() }
                ?: images?.optString("smallThumbnail")?.takeIf { it.isNotEmpty() })
                ?.replace("http://", "https://")
                ?.replace("&edge=curl", "")
            BookSearchResult(
                title = title,
                subtitle = info.optString("subtitle").trim(),
                authors = info.optJSONArray("authors").strings(),
                publisher = info.optString("publisher").trim(),
                year = info.optString("publishedDate").take(4).toIntOrNull(),
                pageCount = info.optInt("pageCount"),
                isbn = isbn,
                coverUrl = cover,
                description = stripHtml(info.optString("description")),
                // Categories look like "History / Europe / Great Britain".
                tags = cleanTags(info.optJSONArray("categories").strings().flatMap { it.split('/') }).take(MAX_TAGS),
                source = SearchSource.GOOGLE_BOOKS,
            )
        }
    }

    fun parseOpenLibrary(body: String): List<BookSearchResult> {
        val docs = JSONObject(body).optJSONArray("docs") ?: return emptyList()
        return (0 until docs.length()).mapNotNull { i ->
            val doc = docs.optJSONObject(i) ?: return@mapNotNull null
            val title = doc.optString("title").trim()
            if (title.isEmpty()) return@mapNotNull null
            val isbns = doc.optJSONArray("isbn").strings()
            val coverId = doc.optLong("cover_i", 0L)
            BookSearchResult(
                title = title,
                subtitle = doc.optString("subtitle").trim(),
                authors = doc.optJSONArray("author_name").strings(),
                publisher = doc.optJSONArray("publisher").strings().firstOrNull().orEmpty(),
                year = doc.optInt("first_publish_year").takeIf { it > 0 },
                pageCount = doc.optInt("number_of_pages_median"),
                isbn = isbns.firstOrNull { it.length == 13 } ?: isbns.firstOrNull().orEmpty(),
                coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-L.jpg" else null,
                // Subjects are numerous and noisy; keep the first few short ones.
                tags = cleanTags(doc.optJSONArray("subject").strings().filter { it.length <= 24 }).take(MAX_TAGS),
                source = SearchSource.OPEN_LIBRARY,
            )
        }
    }

    /**
     * Google Books results first (best relevance and metadata), then Open Library books that
     * Google didn't return. Duplicates are merged: missing page counts etc. are filled in and the larger cover is used.
     */
    fun merge(
        google: List<BookSearchResult>,
        openLibrary: List<BookSearchResult>,
        limit: Int = 40,
    ): List<BookSearchResult> {
        val merged = google.toMutableList()
        for (ol in openLibrary) {
            val index = merged.indexOfFirst { sameBook(it, ol) }
            if (index >= 0) {
                val g = merged[index]
                merged[index] = g.copy(
                    // Open Library covers are higher resolution than Google's thumbnails.
                    coverUrl = ol.coverUrl ?: g.coverUrl,
                    pageCount = if (g.pageCount > 0) g.pageCount else ol.pageCount,
                    isbn = g.isbn.ifEmpty { ol.isbn },
                    year = g.year ?: ol.year,
                    tags = g.tags.ifEmpty { ol.tags },
                )
            } else {
                merged += ol
            }
        }
        return merged.take(limit)
    }

    private fun sameBook(a: BookSearchResult, b: BookSearchResult): Boolean {
        if (a.isbn.isNotEmpty() && a.isbn == b.isbn) return true
        return normalize(a.title) == normalize(b.title) &&
            normalize(a.authors.firstOrNull().orEmpty()) == normalize(b.authors.firstOrNull().orEmpty())
    }

    private fun normalize(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Google Books descriptions may contain simple HTML. */
    fun stripHtml(text: String): String = text
        .replace(Regex("(?i)<br\\s*/?>"), "\n")
        .replace(Regex("(?i)</p>"), "\n\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList()
    else (0 until length()).mapNotNull { optString(it).trim().takeIf(String::isNotEmpty) }

/** Searches Google Books and Open Library in parallel. Neither needs an API key. */
class BookSearchService {

    suspend fun search(query: String, language: SearchLanguage = SearchLanguage.ANY): List<BookSearchResult> = coroutineScope {
        val isbn = BookSearchParser.asIsbn(query)
        // An ISBN identifies one edition, so the language filter would only get in the way.
        val lang = if (isbn != null) SearchLanguage.ANY else language
        val google = async { runCatching { searchGoogle(query, isbn, lang) } }
        val openLibrary = async { runCatching { searchOpenLibrary(query, isbn, lang) } }
        val g = google.await()
        val ol = openLibrary.await()
        if (g.isFailure && ol.isFailure) {
            throw g.exceptionOrNull() ?: IOException("Search failed")
        }
        BookSearchParser.merge(g.getOrDefault(emptyList()), ol.getOrDefault(emptyList()))
    }

    private suspend fun searchGoogle(query: String, isbn: String?, lang: SearchLanguage): List<BookSearchResult> {
        val q = if (isbn != null) "isbn:$isbn" else query
        val langParam = if (lang.googleCode.isNotEmpty()) "&langRestrict=${lang.googleCode}" else ""
        val url = "https://www.googleapis.com/books/v1/volumes?q=${q.encode()}" +
            "&maxResults=20&printType=books$langParam" +
            "&fields=items(volumeInfo(title,subtitle,authors,publisher,publishedDate," +
            "description,pageCount,industryIdentifiers,imageLinks,categories))"
        return BookSearchParser.parseGoogleBooks(get(url))
    }

    private suspend fun searchOpenLibrary(query: String, isbn: String?, lang: SearchLanguage): List<BookSearchResult> {
        val param = if (isbn != null) "isbn=$isbn" else "q=${query.encode()}"
        val langParam = if (lang.openLibraryCode.isNotEmpty()) "&language=${lang.openLibraryCode}" else ""
        val url = "https://openlibrary.org/search.json?$param&limit=20$langParam" +
            "&fields=title,subtitle,author_name,publisher,first_publish_year," +
            "number_of_pages_median,cover_i,isbn,subject"
        return BookSearchParser.parseOpenLibrary(get(url))
    }

    /** Downloads [url] into [target]. */
    suspend fun download(url: String, target: File) = withContext(Dispatchers.IO) {
        open(url).run {
            try {
                inputStream.use { input -> target.outputStream().use { input.copyTo(it) } }
            } finally {
                disconnect()
            }
        }
        // Open Library returns a tiny 1x1 image when it has no cover.
        if (target.length() < 1_000) {
            target.delete()
            throw IOException("No cover image")
        }
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val conn = open(url)
        try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "Buchmory/1.0 (Android reading tracker)")
        conn.setRequestProperty("Accept", "application/json")
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IOException(if (code == 429) "Too many searches, try again in a minute" else "HTTP $code")
        }
        return conn
    }

    private fun String.encode(): String = URLEncoder.encode(this, "UTF-8")
}
