package com.madsonnoir.tokipona.core

/**
 * Turns every kind of space into a plain one and drops invisible joiners. Text pasted from web pages and
 * some keyboards uses no-break, thin or punctuation spaces (U+00A0, U+2008, ...) or zero-width characters
 * between words; without this, "pilin ike" with a U+2008 inside reads as the single unknown word "pilinike".
 * Line breaks are kept.
 */
fun normalizeSpaces(text: String): String {
    if (text.all { it.code < 0x80 }) return text // plain ASCII: nothing to do (the usual case)
    val sb = StringBuilder(text.length)
    for (c in text) {
        when {
            c == '\n' || c == '\r' -> sb.append(c)
            c in ZERO_WIDTH -> {}
            c.isWhitespace() || c in NO_BREAK_SPACES -> sb.append(' ')
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

/** Spaces that [Char.isWhitespace] doesn't count, because they're meant not to break a line. */
private val NO_BREAK_SPACES = setOf('\u00A0', '\u2007', '\u202F')

/** Zero-width space, word joiner, byte-order mark. */
private val ZERO_WIDTH = setOf('\u200B', '\u2060', '\uFEFF')
