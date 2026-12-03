package com.buchmory.app

import com.buchmory.app.data.PageTextJoiner
import com.buchmory.app.data.TextLine
import org.junit.Assert.assertEquals
import org.junit.Test

class PageTextJoinerTest {
    private fun line(text: String, block: Int = 0) = TextLine(text, block, 0, 0, 10, 10)

    @Test
    fun joinsLinesOfAParagraph() {
        assertEquals(
            "It was the best of times, it was the worst of times.",
            PageTextJoiner.join(listOf(line("It was the best of times,"), line("it was the worst of times."))),
        )
    }

    @Test
    fun rejoinsHyphenatedWords() {
        assertEquals(
            "a remarkable afternoon",
            PageTextJoiner.join(listOf(line("a remark-"), line("able afternoon"))),
        )
        // A dash before a capital is kept, as it's likely real punctuation.
        assertEquals("well- Known", PageTextJoiner.join(listOf(line("well-"), line("Known"))))
    }

    @Test
    fun separatesParagraphsAndSkipsBlanks() {
        assertEquals(
            "First.\nSecond one.",
            PageTextJoiner.join(listOf(line("First.", 0), line("  ", 0), line("Second", 1), line("one.", 1))),
        )
        assertEquals("", PageTextJoiner.join(emptyList()))
    }
}
