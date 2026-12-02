package com.buchmory.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One meaning of a word. */
data class WordSense(
    val partOfSpeech: String,
    val definition: String,
    val example: String = "",
)

/** What an online dictionary knows about a word. */
data class WordLookupResult(
    val word: String,
    /** Easy-to-read respelling like "sib-uh-RIT-ik", or the IPA if it can't be respelled. */
    val pronunciation: String,
    val senses: List<WordSense>,
    val origin: String,
) {
    val isEmpty get() = senses.isEmpty() && pronunciation.isEmpty() && origin.isEmpty()
}

/** Parses Free Dictionary and Wiktionary responses. No Android dependencies, so it's unit-tested. */
object WordLookupParser {
    private const val MAX_SENSES = 8

    data class FreeDictionaryEntry(val ipa: String, val senses: List<WordSense>, val origin: String)

    /** https://api.dictionaryapi.dev/api/v2/entries/en/{word} */
    fun parseFreeDictionary(json: String): FreeDictionaryEntry? {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return null
        var ipa = ""
        var origin = ""
        val senses = mutableListOf<WordSense>()
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            if (ipa.isEmpty()) ipa = e.optString("phonetic")
            if (ipa.isEmpty()) {
                val ph = e.optJSONArray("phonetics")
                if (ph != null) for (j in 0 until ph.length()) {
                    val t = ph.optJSONObject(j)?.optString("text").orEmpty()
                    if (t.isNotBlank()) { ipa = t; break }
                }
            }
            if (origin.isEmpty()) origin = e.optString("origin")
            val meanings = e.optJSONArray("meanings") ?: continue
            for (m in 0 until meanings.length()) {
                val meaning = meanings.optJSONObject(m) ?: continue
                val pos = meaning.optString("partOfSpeech").lowercase()
                val defs = meaning.optJSONArray("definitions") ?: continue
                for (d in 0 until minOf(defs.length(), 3)) {
                    val def = defs.optJSONObject(d) ?: continue
                    val text = def.optString("definition").trim()
                    if (text.isNotEmpty()) senses += WordSense(pos, text, def.optString("example").trim())
                }
            }
        }
        if (senses.isEmpty() && ipa.isEmpty()) return null
        return FreeDictionaryEntry(ipa.trim(), senses.take(MAX_SENSES), origin.trim())
    }

    /** https://en.wiktionary.org/api/rest_v1/page/definition/{word} (English entries only). */
    fun parseWiktionaryDefinitions(json: String): List<WordSense> {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val en = o.optJSONArray("en") ?: return emptyList()
        val senses = mutableListOf<WordSense>()
        for (i in 0 until en.length()) {
            val entry = en.optJSONObject(i) ?: continue
            val pos = entry.optString("partOfSpeech").lowercase()
            val defs = entry.optJSONArray("definitions") ?: continue
            for (d in 0 until defs.length()) {
                val def = defs.optJSONObject(d) ?: continue
                val text = stripHtml(def.optString("definition"))
                if (text.isEmpty()) continue
                val example = def.optJSONArray("examples")?.let { ex ->
                    (0 until ex.length()).map { stripHtml(ex.optString(it)) }.firstOrNull { it.isNotEmpty() }
                }.orEmpty()
                senses += WordSense(pos, text, example)
                if (senses.size >= MAX_SENSES) return senses
            }
        }
        return senses
    }

    /**
     * The English etymology from a plain-text Wiktionary extract
     * (action=query&prop=extracts&explaintext=1).
     */
    fun parseWiktionaryEtymology(json: String): String {
        val pages = runCatching { JSONObject(json).getJSONObject("query").getJSONObject("pages") }.getOrNull()
            ?: return ""
        val extract = pages.keys().asSequence()
            .mapNotNull { pages.optJSONObject(it)?.optString("extract") }
            .firstOrNull { it.isNotBlank() } ?: return ""
        return etymologyFromExtract(extract)
    }

    private val heading = Regex("""^(=+)\s*(.*?)\s*=+\s*$""")

    fun etymologyFromExtract(extract: String): String {
        var inEnglish = false
        var inEtymology = false
        val text = StringBuilder()
        for (raw in extract.lines()) {
            val m = heading.matchEntire(raw.trim())
            if (m != null) {
                val level = m.groupValues[1].length
                val title = m.groupValues[2]
                if (level == 2) {
                    if (inEnglish) break
                    inEnglish = title.equals("English", ignoreCase = true)
                    continue
                }
                if (inEtymology && text.isNotBlank()) break
                inEtymology = inEnglish && title.startsWith("Etymology", ignoreCase = true)
                continue
            }
            if (inEtymology) {
                if (raw.isBlank()) { if (text.isNotBlank()) break else continue }
                text.append(raw.trim()).append(' ')
            }
        }
        return shorten(text.toString().trim(), 400)
    }

    /** Trims to [max] characters at a sentence end where possible. */
    fun shorten(s: String, max: Int): String {
        if (s.length <= max) return s
        val cut = s.substring(0, max)
        val end = cut.lastIndexOf(". ")
        return if (end > 0) cut.substring(0, end + 1) else cut.trimEnd() + "…"
    }

    fun stripHtml(s: String): String = s
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
        .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()
}

/**
 * Turns IPA such as /ˌsɪbəˈɹɪtɪk/ into a respelling such as "sib-uh-RIT-ik",
 * in the style Word Nerd uses. Returns "" if the IPA can't be read.
 */
object Respeller {
    private enum class Kind { VOWEL, CONSONANT }
    private class Phone(val ipa: String, val kind: Kind)

    // Longest symbols first so "tʃ" wins over "t".
    private val vowels = listOf(
        "aɪə", "aʊə", "eɪ", "aɪ", "ɔɪ", "aʊ", "oʊ", "əʊ", "ɪə", "eə", "ɛə", "ʊə", "ɑː", "ɔː", "iː", "uː", "ɜː",
        "ɝ", "ɚ", "æ", "ɑ", "ɒ", "ɔ", "ə", "ɐ", "ɛ", "e", "ɪ", "ɨ", "ᵻ", "i", "ʊ", "u", "ʌ", "o", "a", "ɜ", "ɵ", "y",
    )
    private val consonants = listOf(
        "t͡ʃ", "d͡ʒ", "tʃ", "dʒ", "ʃ", "ʒ", "θ", "ð", "ŋ", "ɹ", "r", "ɾ", "j", "ʍ", "w", "ɡ", "g", "x", "ɫ",
        "p", "b", "t", "d", "k", "f", "v", "s", "z", "h", "m", "n", "l", "c",
    )
    private val consonantOut = mapOf(
        "t͡ʃ" to "ch", "d͡ʒ" to "j", "tʃ" to "ch", "dʒ" to "j", "ʃ" to "sh", "ʒ" to "zh", "θ" to "th", "ð" to "th",
        "ŋ" to "ng", "ɹ" to "r", "r" to "r", "ɾ" to "t", "j" to "y", "ʍ" to "wh", "ɡ" to "g", "x" to "kh",
        "ɫ" to "l", "c" to "k",
    )
    /** Vowels whose spelling depends on whether the syllable is closed: (open, closed). */
    private val laxVowels = mapOf(
        "ɪ" to ("ih" to "i"), "ɨ" to ("ih" to "i"), "ᵻ" to ("ih" to "i"), "ɛ" to ("eh" to "e"), "e" to ("eh" to "e"),
        "æ" to ("a" to "a"), "ɒ" to ("ah" to "o"), "ʌ" to ("uh" to "u"), "ʊ" to ("uu" to "uu"),
    )
    private val vowelOut = mapOf(
        "aɪə" to "eye-uh", "aʊə" to "ow-uh", "eɪ" to "ay", "aɪ" to "eye", "ɔɪ" to "oy", "aʊ" to "ow", "oʊ" to "oh",
        "əʊ" to "oh", "ɪə" to "eer", "eə" to "air", "ɛə" to "air", "ʊə" to "oor", "ɑː" to "ah", "ɔː" to "aw",
        "iː" to "ee", "uː" to "oo", "ɜː" to "ur", "ɝ" to "ur", "ɚ" to "er", "ɑ" to "ah", "ɔ" to "aw", "ə" to "uh",
        "ɐ" to "uh", "i" to "ee", "u" to "oo", "o" to "oh", "a" to "ah", "ɜ" to "ur", "ɵ" to "oh", "y" to "ew",
    )
    /** Vowel + r spellings. */
    private val rhotic = mapOf(
        "ɑ" to "ar", "ɑː" to "ar", "a" to "ar", "ɔ" to "or", "ɔː" to "or", "o" to "or", "oʊ" to "or", "əʊ" to "or",
        "ɛ" to "air", "e" to "air", "eə" to "air", "ɛə" to "air", "ɪ" to "eer", "i" to "eer", "iː" to "eer",
        "ɪə" to "eer", "ʊ" to "oor", "u" to "oor", "uː" to "oor", "ʊə" to "oor", "ə" to "er", "ɜ" to "ur",
        "ɜː" to "ur", "ʌ" to "ur", "aɪ" to "eyer", "aʊ" to "ower",
    )
    private val validOnsets = setOf(
        "pɹ", "bɹ", "tɹ", "dɹ", "kɹ", "ɡɹ", "gɹ", "fɹ", "θɹ", "ʃɹ", "pr", "br", "tr", "dr", "kr", "gr", "fr",
        "pl", "bl", "kl", "ɡl", "gl", "fl", "sl", "sp", "st", "sk", "sm", "sn", "sw", "tw", "dw", "kw", "ɡw", "gw",
        "pj", "bj", "kj", "fj", "vj", "mj", "hj", "nj", "lj", "spɹ", "stɹ", "skɹ", "spl", "skw", "spr", "str", "skr",
    )

    fun respell(ipa: String): String {
        val first = ipa.split(',', ';', '~').firstOrNull { it.isNotBlank() } ?: return ""
        val words = first.replace(Regex("[/\\[\\]()‿]"), "").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return ""
        val parts = words.map { respellWord(it) ?: return "" }
        return parts.joinToString(" ")
    }

    private fun respellWord(word: String): String? {
        // Tokenise into phones and stress/syllable markers ('P' primary, 'S' secondary, '.' break).
        val tokens = mutableListOf<Any>()
        var i = 0
        val s = word.replace("'", "ˈ").replace("ˑ", "")
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == 'ˈ' -> { tokens += 'P'; i++; continue }
                ch == 'ˌ' -> { tokens += 'S'; i++; continue }
                ch == '.' || ch == '-' -> { tokens += '.'; i++; continue }
            }
            val v = vowels.firstOrNull { s.startsWith(it, i) }
            val c = if (v == null) consonants.firstOrNull { s.startsWith(it, i) } else null
            when {
                v != null -> { tokens += Phone(v, Kind.VOWEL); i += v.length }
                c != null -> {
                    i += c.length
                    // A syllabic consonant (l̩, n̩) gets an "uh" before it.
                    if (i < s.length && s[i] == '̩') { tokens += Phone("ə", Kind.VOWEL); i++ }
                    tokens += Phone(c, Kind.CONSONANT)
                }
                ch == 'ː' || Character.getType(ch) == Character.NON_SPACING_MARK.toInt() ||
                    ch == 'ʰ' || ch == 'ʔ' -> i++
                else -> return null // a symbol we don't know
            }
        }
        val vowelIdx = tokens.indices.filter { (tokens[it] as? Phone)?.kind == Kind.VOWEL }
        if (vowelIdx.isEmpty()) return null

        // Split into syllables: each gets (onset, nucleus, coda, primary stress).
        class Syl(val onset: MutableList<Phone>, val nucleus: Phone, val coda: MutableList<Phone>, val primary: Boolean, val stressed: Boolean)
        val syllables = mutableListOf<Syl>()
        val firstOnset = tokens.subList(0, vowelIdx[0])
        syllables += Syl(
            firstOnset.filterIsInstance<Phone>().toMutableList(),
            tokens[vowelIdx[0]] as Phone, mutableListOf(), 'P' in firstOnset, 'P' in firstOnset || 'S' in firstOnset,
        )
        for (n in 1 until vowelIdx.size) {
            val between = tokens.subList(vowelIdx[n - 1] + 1, vowelIdx[n])
            val cluster = between.filterIsInstance<Phone>()
            val markerPos = between.indexOfFirst { it is Char }
            val split = if (markerPos >= 0) {
                between.subList(0, markerPos).count { it is Phone }
            } else {
                // A stressed short vowel keeps a consonant: "RIT-ik", not "RIH-tik".
                val prevLax = syllables.last().nucleus.ipa in laxVowels && syllables.last().stressed
                var onset = 0
                for (len in minOf(3, cluster.size) downTo 1) {
                    val cand = cluster.takeLast(len).joinToString("") { it.ipa }
                    if (len == 1 || cand in validOnsets) { onset = len; break }
                }
                if (prevLax && onset == cluster.size && cluster.isNotEmpty()) onset--
                // A lone "ɹ" stays with a following vowel rather than making "er".
                if (onset == 0 && cluster.size == 1 && cluster[0].ipa in setOf("ɹ", "r")) onset = 1
                cluster.size - onset
            }
            var codaPart = cluster.take(split)
            var onsetPart = cluster.drop(split)
            // An "r" before a vowel starts the next syllable: "seh-ruhn", not "sair-uhn".
            if (onsetPart.isEmpty() && codaPart.lastOrNull()?.ipa in setOf("ɹ", "r")) {
                onsetPart = listOf(codaPart.last())
                codaPart = codaPart.dropLast(1)
            }
            syllables.last().coda += codaPart
            syllables += Syl(
                onsetPart.toMutableList(), tokens[vowelIdx[n]] as Phone, mutableListOf(),
                'P' in between, 'P' in between || 'S' in between,
            )
        }
        syllables.last().coda += tokens.subList(vowelIdx.last() + 1, tokens.size).filterIsInstance<Phone>()

        val out = syllables.map { syl ->
            val onset = syl.onset.joinToString("") { consonantOut[it.ipa] ?: it.ipa }
            var coda = syl.coda
            val r = coda.firstOrNull()?.ipa in setOf("ɹ", "r")
            val nucleus = when {
                r && syl.nucleus.ipa in rhotic -> { coda = coda.drop(1).toMutableList(); rhotic.getValue(syl.nucleus.ipa) }
                syl.nucleus.ipa in laxVowels -> laxVowels.getValue(syl.nucleus.ipa).let { (open, closed) ->
                    if (coda.isEmpty()) open else closed
                }
                syl.nucleus.ipa == "aɪ" && onset.isNotEmpty() -> "y"
                else -> vowelOut[syl.nucleus.ipa] ?: syl.nucleus.ipa
            }
            val text = onset + nucleus + coda.joinToString("") { consonantOut[it.ipa] ?: it.ipa }
            if (syl.primary && syllables.size > 1) text.uppercase() else text
        }
        return out.joinToString("-")
    }
}

/** Looks words up in the Free Dictionary API and Wiktionary. */
class WordLookupService {
    suspend fun lookup(word: String): WordLookupResult = coroutineScope {
        val w = word.trim()
        val free = async { fetch(FREE_DICTIONARY + path(w.lowercase()))?.let(WordLookupParser::parseFreeDictionary) }
        val wiki = async {
            fetch(WIKTIONARY_DEFINITION + path(w))?.let(WordLookupParser::parseWiktionaryDefinitions)
                ?.takeIf { it.isNotEmpty() }
                ?: if (w != w.lowercase()) {
                    fetch(WIKTIONARY_DEFINITION + path(w.lowercase()))?.let(WordLookupParser::parseWiktionaryDefinitions)
                } else null
        }
        val etymology = async {
            fetch(WIKTIONARY_EXTRACT + URLEncoder.encode(w.lowercase(), "UTF-8"))
                ?.let(WordLookupParser::parseWiktionaryEtymology).orEmpty()
        }
        val f = free.await()
        val senses = f?.senses?.takeIf { it.isNotEmpty() } ?: wiki.await().orEmpty()
        val ipa = f?.ipa.orEmpty()
        val origin = etymology.await().ifEmpty { f?.origin.orEmpty() }
        WordLookupResult(
            word = w,
            pronunciation = Respeller.respell(ipa).ifEmpty { ipa.trim('/', ' ') },
            senses = senses,
            origin = origin,
        )
    }

    private fun path(word: String) = URLEncoder.encode(word.replace(' ', '_'), "UTF-8").replace("+", "%20")

    /** Returns the body, or null for "not found". Throws on network errors. */
    private suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "Buchmory/1.0 (Android reading tracker)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode == 404) return@withContext null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: FileNotFoundException) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val FREE_DICTIONARY = "https://api.dictionaryapi.dev/api/v2/entries/en/"
        const val WIKTIONARY_DEFINITION = "https://en.wiktionary.org/api/rest_v1/page/definition/"
        const val WIKTIONARY_EXTRACT =
            "https://en.wiktionary.org/w/api.php?action=query&prop=extracts&explaintext=1&redirects=1&format=json&titles="
    }
}
