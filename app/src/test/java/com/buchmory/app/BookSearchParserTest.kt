package com.buchmory.app

import com.buchmory.app.data.BookSearchParser
import com.buchmory.app.data.BookSearchResult
import com.buchmory.app.data.SearchSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookSearchParserTest {

    private val googleJson = """
        {"items":[
          {"volumeInfo":{
            "title":"Dune","authors":["Frank Herbert"],"publisher":"Ace",
            "publishedDate":"1990-09-01","pageCount":535,
            "description":"<p>Set on the desert planet <b>Arrakis</b>&#39;s sands.</p><p>Second.</p>",
            "industryIdentifiers":[{"type":"ISBN_10","identifier":"0441172717"},
                                   {"type":"ISBN_13","identifier":"9780441172719"}],
            "imageLinks":{"thumbnail":"http://books.google.com/books/content?id=x&printsec=frontcover&img=1&zoom=1&edge=curl"}
          }},
          {"volumeInfo":{"title":"Dune Messiah","authors":["Frank Herbert"]}},
          {"volumeInfo":{"authors":["No title"]}}
        ]}
    """.trimIndent()

    private val openLibraryJson = """
        {"docs":[
          {"title":"Dune","author_name":["Frank Herbert"],"first_publish_year":1965,
           "number_of_pages_median":604,"cover_i":11481354,"publisher":["Chilton Books","Ace"],
           "isbn":["0441172717","9780441172719"]},
          {"title":"Children of Dune","author_name":["Frank Herbert"],"first_publish_year":1976,
           "number_of_pages_median":444,"isbn":["0441104029"]}
        ]}
    """.trimIndent()

    @Test
    fun parsesGoogleBooks() {
        val results = BookSearchParser.parseGoogleBooks(googleJson)
        assertEquals(2, results.size)
        val dune = results[0]
        assertEquals("Dune", dune.title)
        assertEquals(listOf("Frank Herbert"), dune.authors)
        assertEquals(1990, dune.year)
        assertEquals(535, dune.pageCount)
        assertEquals("9780441172719", dune.isbn)
        assertEquals(
            "https://books.google.com/books/content?id=x&printsec=frontcover&img=1&zoom=1",
            dune.coverUrl,
        )
        assertEquals("Set on the desert planet Arrakis's sands.\n\nSecond.", dune.description)
        assertNull(results[1].coverUrl)
    }

    @Test
    fun parsesOpenLibrary() {
        val results = BookSearchParser.parseOpenLibrary(openLibraryJson)
        assertEquals(2, results.size)
        assertEquals("https://covers.openlibrary.org/b/id/11481354-L.jpg", results[0].coverUrl)
        assertEquals("Chilton Books", results[0].publisher)
        assertEquals("9780441172719", results[0].isbn)
        assertEquals(1965, results[0].year)
        assertEquals("0441104029", results[1].isbn)
        assertNull(results[1].coverUrl)
    }

    @Test
    fun mergeKeepsGoogleOrderAndAddsMissingBooks() {
        val merged = BookSearchParser.merge(
            BookSearchParser.parseGoogleBooks(googleJson),
            BookSearchParser.parseOpenLibrary(openLibraryJson),
        )
        assertEquals(listOf("Dune", "Dune Messiah", "Children of Dune"), merged.map { it.title })
        // Duplicate merged: keeps Google's data, takes the larger Open Library cover.
        assertEquals(535, merged[0].pageCount)
        assertEquals(SearchSource.GOOGLE_BOOKS, merged[0].source)
        assertEquals("https://covers.openlibrary.org/b/id/11481354-L.jpg", merged[0].coverUrl)
    }

    @Test
    fun mergeMatchesByTitleAndAuthorWithoutIsbn() {
        val g = BookSearchResult(title = "The Hobbit", authors = listOf("J.R.R. Tolkien"), source = SearchSource.GOOGLE_BOOKS)
        val ol = BookSearchResult(title = "The hobbit", authors = listOf("J. R. R. Tolkien"), pageCount = 310, source = SearchSource.OPEN_LIBRARY)
        val merged = BookSearchParser.merge(listOf(g), listOf(ol))
        assertEquals(1, merged.size)
        assertEquals(310, merged[0].pageCount)
    }

    @Test
    fun recognisesIsbnQueries() {
        assertEquals("9780441172719", BookSearchParser.asIsbn("978-0-441-17271-9"))
        assertEquals("080442957X", BookSearchParser.asIsbn("0-8044-2957-x"))
        assertNull(BookSearchParser.asIsbn("dune 1965"))
        assertNull(BookSearchParser.asIsbn("12345"))
    }

    @Test
    fun resultSurvivesJsonRoundTrip() {
        val original = BookSearchParser.parseGoogleBooks(googleJson)[0]
        assertEquals(original, BookSearchResult.fromJson(original.toJson()))
        val noCover = BookSearchResult(title = "X", source = SearchSource.OPEN_LIBRARY)
        assertEquals(noCover, BookSearchResult.fromJson(noCover.toJson()))
    }
}
