package com.buchmory.app

import com.buchmory.app.data.Respeller
import com.buchmory.app.data.WordLookupParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordLookupTest {
    @Test
    fun respellsIpaInWordNerdStyle() {
        assertEquals("sib-uh-RIT-ik", Respeller.respell("/ˌsɪbəˈɹɪtɪk/"))
        assertEquals("PET-rih-kor", Respeller.respell("/ˈpɛtɹɪkɔː(ɹ)/"))
        assertEquals("huh-LOH", Respeller.respell("/həˈloʊ/"))
        assertEquals("ih-FUL-juhnt", Respeller.respell("/ɪˈfʌldʒənt/"))
        assertEquals("KWID-ih-tee", Respeller.respell("/ˈkwɪdɪti/"))
        assertEquals("", Respeller.respell(""))
        assertEquals("", Respeller.respell("/☃/"))
    }

    @Test
    fun parsesFreeDictionary() {
        val json = """
            [{"word":"sybaritic","phonetic":"/ˌsɪbəˈɹɪtɪk/","phonetics":[{"text":"/ˌsɪbəˈɹɪtɪk/","audio":""}],
              "origin":"From Sybaris.",
              "meanings":[{"partOfSpeech":"adjective","definitions":[
                 {"definition":"Fond of luxury and pleasure.","example":"a sybaritic life","synonyms":[]},
                 {"definition":"Of Sybaris.","synonyms":[]}]}]}]
        """
        val e = WordLookupParser.parseFreeDictionary(json)!!
        assertEquals("/ˌsɪbəˈɹɪtɪk/", e.ipa)
        assertEquals("From Sybaris.", e.origin)
        assertEquals(2, e.senses.size)
        assertEquals("adjective", e.senses[0].partOfSpeech)
        assertEquals("a sybaritic life", e.senses[0].example)
        assertNull(WordLookupParser.parseFreeDictionary("""{"title":"No Definitions Found"}"""))
    }

    @Test
    fun parsesWiktionaryDefinitionsAndStripsHtml() {
        val json = """
            {"en":[{"partOfSpeech":"Noun","language":"English","definitions":[
                {"definition":"The <a href=\"/wiki/essence\">essence</a> of a thing.","examples":["<i>its quiddity</i>"]},
                {"definition":""}]}],
             "fr":[{"partOfSpeech":"Noun","language":"French","definitions":[{"definition":"quiddité"}]}]}
        """
        val senses = WordLookupParser.parseWiktionaryDefinitions(json)
        assertEquals(1, senses.size)
        assertEquals("noun", senses[0].partOfSpeech)
        assertEquals("The essence of a thing.", senses[0].definition)
        assertEquals("its quiddity", senses[0].example)
    }

    @Test
    fun findsEnglishEtymology() {
        val extract = "== English ==\n\n=== Etymology ===\nFrom Latin quidditas, from quid (\"what\").\n\n" +
            "=== Pronunciation ===\nIPA\n\n=== Noun ===\nquiddity\n\n== French ==\n\n=== Etymology ===\nNope."
        val json = """{"query":{"pages":{"1":{"title":"quiddity","extract":${org.json.JSONObject.quote(extract)}}}}}"""
        assertEquals("From Latin quidditas, from quid (\"what\").", WordLookupParser.parseWiktionaryEtymology(json))

        val numbered = "== English ==\n=== Etymology 1 ===\nFrom Old English.\n=== Noun ===\nx"
        assertEquals("From Old English.", WordLookupParser.etymologyFromExtract(numbered))
        assertEquals("", WordLookupParser.etymologyFromExtract("== French ==\n=== Etymology ===\nNon."))
    }

    @Test
    fun shortensLongTextAtASentence() {
        val long = "First sentence here. " + "x".repeat(500)
        assertEquals("First sentence here.", WordLookupParser.shorten(long, 100))
        assertTrue(WordLookupParser.shorten("y".repeat(500), 100).endsWith("…"))
    }
}
