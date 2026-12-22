package com.madsonnoir.tokipona.core

/** Stage 1 of [EnglishToTokiPona]: expands contractions and normalizes spelling before tagging. */
internal object EnglishNormalizer {
    /**
     * Expands contractions ("I'm" -> "I am"), joins phrases that act as one word ("ice cream", "next week") and splits off possessive 's.
     */
    internal fun expandContractions(text: String): String {
        var result = text.replace('’', '\'').replace(ICE_CREAM_RE, "icecream")
            .replace(TIME_PHRASE_RE) {
                (it.groupValues[1] + it.groupValues[2]).lowercase()
            }
        val rules = listOf(
            "won't" to "will not", "can't" to "can not", "cannot" to "can not", "n't" to " not",
            "'m" to " am", "'re" to " are", "'ll" to " will", "'ve" to " have", "'d" to " would",
            "let's" to "let us", "it's" to "it is", "that's" to "that is", "what's" to "what is",
            "where's" to "where is", "who's" to "who is", "how's" to "how is", "he's" to "he is",
            "she's" to "she is", "there's" to "there is", "y'all" to "yall", "gonna" to "going to",
            "wanna" to "want to", "gotta" to "have to",
        )
        for ((contraction, expansion) in rules) result = result.replace(contraction, expansion, ignoreCase = true)
        return result.replace(POSSESSIVE_RE) { "${it.groupValues[1]} 's" } // possessive marker
    }

    // ------------------------------------------------------------------ tagging
}
