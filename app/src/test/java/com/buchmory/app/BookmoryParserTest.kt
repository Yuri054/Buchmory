package com.buchmory.app

import com.buchmory.app.data.BookFormat
import com.buchmory.app.data.BookmoryParser
import com.buchmory.app.data.ProgressUnit
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.data.parseTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Records shaped like a real Bookmory export (sembast "books" store). */
class BookmoryParserTest {

    private val reading = """
    {"image":"https://example.com/cover.jpg","title":"A Voyage","author":"","authors":["Jane Doe"],
     "publisher":"Sea Press","isbn":"","description":"An adventure.",
     "tags":"#Nonfiction #History #Adventure","page_type":"PAGE","total_page":346.0,"cur_page":26.0,
     "reads":[{"nth":1,"start":1795936926231,"end":0,"star":0.0,"comment":null,"status":"READING",
       "page":26.0,"total_page":346.0,"page_type":"PAGE",
       "page_log_list":[
         {"page":10.0,"recorded_tz_offset":-21600,"recorded_tz_name":"America/Chicago","created_at":1795936937303},
         {"page":26.0,"recorded_tz_offset":-21600,"recorded_tz_name":"America/Chicago","created_at":1795987878841}],
       "read_timer_list":[]}],
     "status_list":["READING"],"book_type":"paperBook","created_at":1795936909980}
    """.trimIndent()

    private val finished = """
    {"image":"","title":"The Camp","authors":["J. R."],"tags":"#Fiction #Classics",
     "page_type":"PAGE","total_page":316.0,"cur_page":316.0,
     "reads":[{"nth":1,"start":1770962400000,"end":1772771004918,"star":5.0,"comment":"Sehr gut","status":"DONE",
       "page":316.0,"total_page":316.0,
       "page_log_list":[{"page":316.0,"recorded_tz_offset":-21600,"created_at":1772771004918}]}],
     "status_list":["DONE"],"last_read_done_star":5.0,"book_type":"paperBook","created_at":1772770960906}
    """.trimIndent()

    private val unread = """
    {"title":"Later","authors":["X"],"tags":"","page_type":"PERCENT","total_page":100.0,"cur_page":0.0,
     "reads":[],"status_list":["NOT_STARTED"],"book_type":"eBook","created_at":1760266027366}
    """.trimIndent()

    private val books = BookmoryParser.parse(
        listOf("1" to reading, "2" to finished, "3" to unread, "4" to """{"title":""}"""),
        defaultZone = ZoneOffset.UTC,
    )

    @Test
    fun readsAllBooksWithATitle() {
        assertEquals(listOf("A Voyage", "The Camp", "Later"), books.map { it.book.title })
    }

    @Test
    fun pageLogsBecomeSessionsOnTheLocalDay() {
        val s = books[0].sessions
        assertEquals(2, s.size)
        assertEquals(0 to 10, s[0].startPage to s[0].endPage)
        assertEquals(10 to 26, s[1].startPage to s[1].endPage)
        // 1795936937303 is 2026-11-29 07:22 UTC = 01:22 in Chicago.
        assertEquals(LocalDate.of(2026, 11, 29), s[0].date)
        assertEquals(1795936937303L, s[0].createdAt)
    }

    @Test
    fun mapsBookDetails() {
        val b = books[0].book
        assertEquals("Jane Doe", b.author)
        assertEquals(ReadingStatus.READING, b.status)
        assertEquals(346, b.totalPages)
        assertEquals(26, b.currentPage)
        assertEquals(listOf("Nonfiction", "History", "Adventure"), b.tags)
        assertEquals("https://example.com/cover.jpg", books[0].coverSource)
    }

    @Test
    fun finishedReadGivesRatingReviewAndDates() {
        val b = books[1].book
        assertEquals(ReadingStatus.FINISHED, b.status)
        assertEquals(5, b.rating)
        assertEquals("Sehr gut", b.review)
        assertEquals(LocalDate.of(2026, 2, 13), b.startDate)
        assertEquals(LocalDate.of(2026, 3, 6), b.finishDate)
        assertNull(books[1].coverSource)
    }

    @Test
    fun unreadEbookTrackedByPercent() {
        val b = books[2].book
        assertEquals(ReadingStatus.WANT_TO_READ, b.status)
        assertEquals(BookFormat.EBOOK, b.format)
        assertEquals(ProgressUnit.PERCENT, b.progressUnit)
        assertEquals(0, books[2].sessions.size)
    }

    @Test
    fun parsesTagStrings() {
        assertEquals(listOf("History", "Politics"), parseTags("#History #Politics #history"))
        assertEquals(listOf("Science Fiction", "Space"), parseTags("Science Fiction, Space"))
        assertEquals(emptyList<String>(), parseTags(""))
    }
}
