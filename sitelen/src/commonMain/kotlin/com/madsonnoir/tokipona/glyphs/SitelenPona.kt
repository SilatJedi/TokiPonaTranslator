package com.madsonnoir.tokipona.glyphs

import com.madsonnoir.tokipona.core.Lexicon

/**
 * Converts between Latin toki pona and sitelen pona encoded in the UCSUR private-use block
 * (U+F1900…). Any UCSUR sitelen pona font (nasin nanpa, linja sike, Fairfax HD...) renders it.
 *
 * Because the glyphs are real text, a message can be pasted into any chat app and pasted back
 * into this app, which decodes it to Latin and translates it. The recipient doesn't need the
 * font installed system-wide; the app carries its own.
 *
 * Names are written in a cartouche, one glyph per syllable ("jan Sala" -> jan [sama la]).
 */
object SitelenPona {
    /** First code point of the pu words, in [Lexicon.PU_ORDER]. */
    private const val BASE = 0xF1900
    /** First code point of the ku suli words, in [Lexicon.KU_SULI_ORDER]. */
    private const val KU_BASE = 0xF1978
    /** Opens a name cartouche. */
    const val CARTOUCHE_START = 0xF1990
    /** Closes a name cartouche. */
    const val CARTOUCHE_END = 0xF1991
    /** The middle dot that separates words. */
    private const val MIDDLE_DOT = 0xF199C
    /** The colon glyph. */
    private const val COLON = 0xF199D

    /** Word -> its glyph's code point ("ali" shares "ale"'s glyph). */
    private val toCode: Map<String, Int> = buildMap {
        Lexicon.PU_ORDER.forEachIndexed { i, word -> put(word, BASE + i) }
        Lexicon.KU_SULI_ORDER.forEachIndexed { i, word -> put(word, KU_BASE + i) }
        put("ali", BASE + Lexicon.PU_ORDER.indexOf("ale"))
    }
    /** Code point -> word, for decoding. */
    private val fromCode: Map<Int, String> = buildMap {
        Lexicon.PU_ORDER.forEachIndexed { i, word -> put(BASE + i, word) }
        Lexicon.KU_SULI_ORDER.forEachIndexed { i, word -> put(KU_BASE + i, word) }
    }

    /** First syllable of a word: "sama" -> "sa", "olin" -> "o". */
    private fun firstSyllable(word: String): String =
        if (word.first() in "aeiou") word.take(1) else word.take(2)

    /**
     * Glyph for each syllable inside a name cartouche: the shortest word that starts with that
     * syllable ("sa" -> sama, "la" -> la). Decoding reads the syllables back, so names round-trip.
     */
    private val syllableGlyph: Map<String, String> = buildMap {
        (Lexicon.PU_ORDER + Lexicon.KU_SULI_ORDER).filter { it.length > 1 }.sortedBy { it.length }
            .forEach { word -> val syllable = firstSyllable(word); if (syllable !in this) put(syllable, word) }
    }

    /** Whether code point [codePoint] is in the UCSUR sitelen pona block. */
    fun isUcsur(codePoint: Int) = codePoint in 0xF1900..0xF19FF

    /** Whether [text] has any sitelen pona glyphs, e.g. a glyph message pasted back into the app. */
    fun containsGlyphs(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val codePoint = codePointAt(text, i)
            if (isUcsur(codePoint)) return true
            i += charCount(codePoint)
        }
        return false
    }

    /** Latin toki pona -> UCSUR glyph string. Unknown words pass through as Latin. */
    fun encode(latin: String): String {
        val builder = StringBuilder()
        val tokens = LETTER_RUN_RE.findAll(latin).map { it.value }
        for (token in tokens) {
            if (!token.first().isLetter()) {
                // keep whitespace/newlines; sentence punctuation becomes the middle dot / colon glyphs
                for (character in token) when (character) {
                    '.', '!' -> appendCp(builder, MIDDLE_DOT)
                    ':' -> appendCp(builder, COLON)
                    ' ' -> builder.append(' ')
                    else -> builder.append(character)
                }
                continue
            }
            val lower = token.lowercase()
            val code = toCode[lower]
            when {
                code != null && !token.first().isUpperCase() -> appendCp(builder, code)
                code != null && token.first().isUpperCase() && Lexicon.isWord(lower) -> appendCp(builder, code)
                else -> builder.append(cartouche(token))
            }
        }
        return builder.toString()
    }

    /** A name in a cartouche, one glyph per syllable, "n" glyph for a syllable-final n. */
    fun cartouche(name: String): String {
        val builder = StringBuilder()
        appendCp(builder, CARTOUCHE_START)
        for (syllable in syllables(name.lowercase())) {
            val core = syllable.removeSuffix("n").ifEmpty { syllable }
            val glyphWord = syllableGlyph[core] ?: syllableGlyph[core.take(1)] ?: continue
            appendCp(builder, toCode.getValue(glyphWord))
            if (syllable.length > core.length) appendCp(builder, toCode.getValue("n"))
        }
        appendCp(builder, CARTOUCHE_END)
        return builder.toString()
    }

    /**
     * The syllables of a name: an optional consonant, a vowel, and a final "n" not followed by a vowel ("Sala" -> sa, la).
     */
    private fun syllables(text: String): List<String> =
        SYLLABLE_RE.findAll(text).map { it.value }.toList()
            .ifEmpty { listOf(text) }

    /**
     * UCSUR glyph string -> Latin toki pona. Cartouches decode syllable by syllable, so names
     * written by [cartouche] round-trip ("Sala" -> [sama la] -> "Sala").
     */
    fun decode(glyphs: String): String {
        val out = StringBuilder()
        var i = 0
        var inCartouche = false
        val name = StringBuilder()
        var lastWasWord = false
        while (i < glyphs.length) {
            val codePoint = codePointAt(glyphs, i)
            i += charCount(codePoint)
            when {
                codePoint == CARTOUCHE_START -> { inCartouche = true; name.clear() }
                codePoint == CARTOUCHE_END -> {
                    inCartouche = false
                    if (lastWasWord) out.append(' ')
                    out.append(name.toString().replaceFirstChar { it.uppercaseChar() })
                    lastWasWord = true
                }
                codePoint == MIDDLE_DOT -> { out.append('.'); lastWasWord = false }
                codePoint == COLON -> { out.append(':'); lastWasWord = false }
                isUcsur(codePoint) -> {
                    val word = fromCode[codePoint]
                    if (inCartouche) { if (word != null) name.append(if (word == "n") "n" else firstSyllable(word)) }
                    else if (word != null) {
                        if (lastWasWord) out.append(' ')
                        out.append(word); lastWasWord = true
                    }
                }
                else -> {
                    val glyphText = cpToString(codePoint)
                    if (glyphText.isNotBlank() && lastWasWord && glyphText.first().isLetter()) out.append(' ')
                    if (glyphText == " " || glyphText == "\n") lastWasWord = false
                    else if (glyphText.first().isLetter()) lastWasWord = true
                    if (glyphText != " " || (out.isNotEmpty() && out.last() != ' ')) out.append(glyphText)
                }
            }
        }
        return out.toString().replace(SPACES_RE, " ").replace(" .", ".").trim()
    }

    // --- code point helpers (common code has no String.codePointAt) ---
    /** The code point starting at [i], joining a surrogate pair. */
    private fun codePointAt(text: String, i: Int): Int {
        val character = text[i]
        if (character.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
            return 0x10000 + ((character.code - 0xD800) shl 10) + (text[i + 1].code - 0xDC00)
        }
        return character.code
    }

    /** How many chars code point [codePoint] takes in a string (2 above the Basic Multilingual Plane). */
    private fun charCount(codePoint: Int) = if (codePoint >= 0x10000) 2 else 1

    /** Appends code point [codePoint]. */
    private fun appendCp(builder: StringBuilder, codePoint: Int) { builder.append(cpToString(codePoint)) }

    /** Code point [codePoint] as a string (a surrogate pair above U+FFFF). */
    private fun cpToString(codePoint: Int): String {
        if (codePoint < 0x10000) return codePoint.toChar().toString()
        val supplementaryOffset = codePoint - 0x10000
        return charArrayOf(((supplementaryOffset shr 10) + 0xD800).toChar(), ((supplementaryOffset and 0x3FF) + 0xDC00).toChar()).concatToString()
    }
}

// Patterns compiled once, not on every call.
/** Alternating runs of letters and non-letters, so words are encoded and everything else kept. */
private val LETTER_RUN_RE = Regex("[A-Za-z]+|[^A-Za-z]+")
/** One toki pona syllable (see syllables). */
private val SYLLABLE_RE = Regex("[^aeiou]?[aeiou](n(?![aeiou]))?")
/** A run of spaces. */
private val SPACES_RE = Regex(" +")
