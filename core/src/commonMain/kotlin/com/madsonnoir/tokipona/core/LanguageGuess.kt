package com.madsonnoir.tokipona.core

/**
 * Guesses whether text is toki pona or English, so a message typed in the "wrong" direction
 * still translates. toki pona has a tiny, fixed vocabulary, which makes this reliable.
 */
object LanguageGuess {
    /** The words of [text], split on anything that isn't a letter. */
    private fun words(text: String) =
        text.split(NON_LETTERS_RE).filter { it.isNotEmpty() }

    /** Share (0..1) of words that are toki pona dictionary words; capitalized names are ignored. */
    fun tokiPonaShare(text: String): Double {
        val wordList = words(text).filterNot { it.first().isUpperCase() && !Lexicon.isWord(it.lowercase()) }
        if (wordList.isEmpty()) return 0.0
        return wordList.count { Lexicon.isWord(it.lowercase()) }.toDouble() / wordList.size
    }

    /** True when the text is clearly toki pona (every word is toki pona). */
    fun looksLikeTokiPona(text: String) = words(text).isNotEmpty() && tokiPonaShare(text) >= 0.999

    /** True when the text is clearly not toki pona (fewer than half its words are). */
    fun looksLikeEnglish(text: String) = words(text).isNotEmpty() && tokiPonaShare(text) < 0.5
}

// Patterns compiled once, not on every call.
/** Anything that isn't a letter. */
private val NON_LETTERS_RE = Regex("[^A-Za-z]+")
