package com.buchmory.app.data

/** A line of text found in a photo, with where it is in the image. */
data class TextLine(
    val text: String,
    /** Which paragraph (text block) the line belongs to. */
    val block: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/** Recognised text of a page photo. */
data class PageText(val width: Int, val height: Int, val lines: List<TextLine>)

object PageTextJoiner {
    /**
     * Joins selected lines into running text: lines of a paragraph become one
     * line, words split with a hyphen at a line end are rejoined, and
     * paragraphs are separated by a line break.
     */
    fun join(lines: List<TextLine>): String {
        val out = StringBuilder()
        var previous: TextLine? = null
        for (line in lines) {
            val text = line.text.trim()
            if (text.isEmpty()) continue
            val prev = previous
            when {
                prev == null -> out.append(text)
                prev.block != line.block -> out.append('\n').append(text)
                out.endsWith("-") && text.first().isLowerCase() && out.length > 1 && out[out.length - 2].isLetter() -> {
                    out.setLength(out.length - 1)
                    out.append(text)
                }
                else -> out.append(' ').append(text)
            }
            previous = line
        }
        return out.toString()
    }
}
