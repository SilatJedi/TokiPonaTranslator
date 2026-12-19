package com.madsonnoir.tokipona.glyphs

import com.madsonnoir.tokipona.core.Lexicon

/**
 * Converts between Latin toki pona and sitelen pona encoded in the UCSUR private-use block
 * (U+F1900..). Any UCSUR sitelen pona font (nasin nanpa, linja sike, Fairfax HD...) renders it.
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
        Lexicon.PU_ORDER.forEachIndexed { i, w -> put(w, BASE + i) }
        Lexicon.KU_SULI_ORDER.forEachIndexed { i, w -> put(w, KU_BASE + i) }
        put("ali", BASE + Lexicon.PU_ORDER.indexOf("ale"))
    }
    /** Code point -> word, for decoding. */
    private val fromCode: Map<Int, String> = buildMap {
        Lexicon.PU_ORDER.forEachIndexed { i, w -> put(BASE + i, w) }
        Lexicon.KU_SULI_ORDER.forEachIndexed { i, w -> put(KU_BASE + i, w) }
    }

    /** First syllable of a word: "sama" -> "sa", "olin" -> "o". */
    private fun firstSyllable(w: String): String =
        if (w.first() in "aeiou") w.take(1) else w.take(2)

    /**
     * Glyph for each syllable inside a name cartouche: the shortest word that starts with that
     * syllable ("sa" -> sama, "la" -> la). Decoding reads the syllables back, so names round-trip.
     */
    private val syllableGlyph: Map<String, String> = buildMap {
        (Lexicon.PU_ORDER + Lexicon.KU_SULI_ORDER).filter { it.length > 1 }.sortedBy { it.length }
            .forEach { w -> val syl = firstSyllable(w); if (syl !in this) put(syl, w) }
    }

    /** Whether code point [cp] is in the UCSUR sitelen pona block. */
    fun isUcsur(cp: Int) = cp in 0xF1900..0xF19FF

    /** Whether [text] has any sitelen pona glyphs, e.g. a glyph message pasted back into the app. */
    fun containsGlyphs(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val cp = codePointAt(text, i)
            if (isUcsur(cp)) return true
            i += charCount(cp)
        }
        return false
    }

    /** Latin toki pona -> UCSUR glyph string. Unknown words pass through as Latin. */
    fun encode(latin: String): String {
        val sb = StringBuilder()
        val tokens = LETTER_RUN_RE.findAll(latin).map { it.value }
        for (tok in tokens) {
            if (!tok.first().isLetter()) {
                // keep whitespace/newlines; sentence punctuation becomes the middle dot / colon glyphs
                for (c in tok) when (c) {
                    '.', '!' -> appendCp(sb, MIDDLE_DOT)
                    ':' -> appendCp(sb, COLON)
                    ' ' -> sb.append(' ')
                    else -> sb.append(c)
                }
                continue
            }
            val lower = tok.lowercase()
            val code = toCode[lower]
            when {
                code != null && !tok.first().isUpperCase() -> appendCp(sb, code)
                code != null && tok.first().isUpperCase() && Lexicon.isWord(lower) -> appendCp(sb, code)
                else -> sb.append(cartouche(tok))
            }
        }
        return sb.toString()
    }

    /** A name in a cartouche, one glyph per syllable, "n" glyph for a syllable-final n. */
    fun cartouche(name: String): String {
        val sb = StringBuilder()
        appendCp(sb, CARTOUCHE_START)
        for (syl in syllables(name.lowercase())) {
            val core = syl.removeSuffix("n").ifEmpty { syl }
            val w = syllableGlyph[core] ?: syllableGlyph[core.take(1)] ?: continue
            appendCp(sb, toCode.getValue(w))
            if (syl.length > core.length) appendCp(sb, toCode.getValue("n"))
        }
        appendCp(sb, CARTOUCHE_END)
        return sb.toString()
    }

    /**
     * The syllables of a name: an optional consonant, a vowel, and a final "n" not followed by a vowel ("Sala" -> sa, la).
     */
    private fun syllables(s: String): List<String> =
        SYLLABLE_RE.findAll(s).map { it.value }.toList()
            .ifEmpty { listOf(s) }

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
            val cp = codePointAt(glyphs, i)
            i += charCount(cp)
            when {
                cp == CARTOUCHE_START -> { inCartouche = true; name.clear() }
                cp == CARTOUCHE_END -> {
                    inCartouche = false
                    if (lastWasWord) out.append(' ')
                    out.append(name.toString().replaceFirstChar { it.uppercaseChar() })
                    lastWasWord = true
                }
                cp == MIDDLE_DOT -> { out.append('.'); lastWasWord = false }
                cp == COLON -> { out.append(':'); lastWasWord = false }
                isUcsur(cp) -> {
                    val w = fromCode[cp]
                    if (inCartouche) { if (w != null) name.append(if (w == "n") "n" else firstSyllable(w)) }
                    else if (w != null) {
                        if (lastWasWord) out.append(' ')
                        out.append(w); lastWasWord = true
                    }
                }
                else -> {
                    val ch = cpToString(cp)
                    if (ch.isNotBlank() && lastWasWord && ch.first().isLetter()) out.append(' ')
                    if (ch == " " || ch == "\n") lastWasWord = false
                    else if (ch.first().isLetter()) lastWasWord = true
                    if (ch != " " || (out.isNotEmpty() && out.last() != ' ')) out.append(ch)
                }
            }
        }
        return out.toString().replace(SPACES_RE, " ").replace(" .", ".").trim()
    }

    // --- code point helpers (common code has no String.codePointAt) ---
    /** The code point starting at [i], joining a surrogate pair. */
    private fun codePointAt(s: String, i: Int): Int {
        val c = s[i]
        if (c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) {
            return 0x10000 + ((c.code - 0xD800) shl 10) + (s[i + 1].code - 0xDC00)
        }
        return c.code
    }

    /** How many chars code point [cp] takes in a string (2 above the Basic Multilingual Plane). */
    private fun charCount(cp: Int) = if (cp >= 0x10000) 2 else 1

    /** Appends code point [cp]. */
    private fun appendCp(sb: StringBuilder, cp: Int) { sb.append(cpToString(cp)) }

    /** Code point [cp] as a string (a surrogate pair above U+FFFF). */
    private fun cpToString(cp: Int): String {
        if (cp < 0x10000) return cp.toChar().toString()
        val v = cp - 0x10000
        return charArrayOf(((v shr 10) + 0xD800).toChar(), ((v and 0x3FF) + 0xDC00).toChar()).concatToString()
    }
}

// Patterns compiled once, not on every call.
/** Alternating runs of letters and non-letters, so words are encoded and everything else kept. */
private val LETTER_RUN_RE = Regex("[A-Za-z]+|[^A-Za-z]+")
/** One toki pona syllable (see [syllables]). */
private val SYLLABLE_RE = Regex("[^aeiou]?[aeiou](n(?![aeiou]))?")
/** A run of spaces. */
private val SPACES_RE = Regex(" +")
