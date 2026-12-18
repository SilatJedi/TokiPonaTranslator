package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishNormalizer.expandContractions

/** Data for [EnglishToTokiPona]: English word tables (from [Dictionary]'s english-words.txt), set phrases and word-form helpers. */
internal object EnglishVocabulary {
    internal val sentenceIdioms: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "sentence-idioms") }

    internal val phrases: List<Pair<String, Item>> = listOf(
        "going to" to Item("going to", "", K.AUX),
        "want to" to Item("want to", "wile", K.PREVERB),
        "wanna" to Item("wanna", "wile", K.PREVERB),
        "need to" to Item("need to", "wile", K.PREVERB),
        "have to" to Item("have to", "wile", K.PREVERB),
        "has to" to Item("has to", "wile", K.PREVERB),
        "able to" to Item("able to", "ken", K.PREVERB),
        "try to" to Item("try to", "lukin", K.PREVERB),
        "start to" to Item("start to", "open", K.PREVERB),
        "begin to" to Item("begin to", "open", K.PREVERB),
        "know how to" to Item("know how to", "sona", K.PREVERB),
        "a lot of" to Item("a lot of", "mute", K.ADJ),
        "lots of" to Item("lots of", "mute", K.ADJ),
        "a lot" to Item("a lot", "mute", K.INTENS),
        "so much" to Item("so much", "mute", K.INTENS),
        "very much" to Item("very much", "mute", K.INTENS),
        "my love" to Item("my love", "jan olin", K.VOC),
        "my dear" to Item("my dear", "jan olin", K.VOC),
        "my darling" to Item("my darling", "jan olin", K.VOC),
        "my sweetheart" to Item("my sweetheart", "jan olin", K.VOC),
        "my wife" to Item("my wife", "meli olin mi", K.NOUN),
        "my husband" to Item("my husband", "mije olin mi", K.NOUN),
        "a little" to Item("a little", "lili", K.INTENS),
        "next to" to Item("next to", "poka", K.PREP),
        "because of" to Item("because of", "tan", K.PREP),
        "right now" to Item("right now", "tenpo ni", K.TIME),
        "this morning" to Item("this morning", "tenpo suno ni", K.TIME),
        "in the morning" to Item("in the morning", "tenpo suno open", K.TIME),
        "at night" to Item("at night", "tenpo pimeja", K.TIME),
        "every day" to Item("every day", "tenpo suno ale", K.TIME),
        "each other" to Item("each other", "ona", K.PRON),
        "of course" to Item("of course", "lon a", K.ADV),
        "ice cream" to Item("ice cream", "moku lete", K.NOUN),
        "video game" to Item("video game", "musi", K.NOUN),
        "living room" to Item("living room", "tomo", K.NOUN),
        "let us" to Item("let us", "mi mute o", K.DROP),
    )

    internal val pronouns: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "pronouns") }

    internal val possessives: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "possessives") }

    internal val wh: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "wh") }

    internal val timeWords: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "time-words") + timePhrases() }

    /** "this/next/last week" etc., joined into one word ("thisweek") by [expandContractions]. */
    internal fun timePhrases(): Map<String, String> {
        val units = mapOf(
            "morning" to "tenpo suno open", "afternoon" to "tenpo suno monsi", "evening" to "tenpo pimeja open",
            "night" to "tenpo pimeja", "weekend" to "tenpo pi pali ala", "week" to "tenpo esun",
            "month" to "tenpo mun", "year" to "tenpo sike", "time" to "tenpo",
        )
        val which = mapOf("this" to "ni", "next" to "kama", "last" to "pini")
        return buildMap { for ((w, tw) in which) for ((u, tu) in units) put("$w$u", "$tu $tw") }
    }

    internal val verbs: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "verbs") }

    /** Predicate adjectives that toki pona says with a verb phrase. */
    internal val feelingAdjectives: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "feeling-adjectives") }

    internal val adjectives: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "adjectives") }

    internal val nouns: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "nouns") }

    internal val vocatives: Set<String> by lazy { Dictionary.words("english-words.txt", "vocatives") }

    internal val dropWords: Set<String> by lazy { Dictionary.words("english-words.txt", "drop-words") }

    internal val aux: Set<String> by lazy { Dictionary.words("english-words.txt", "auxiliaries") }

    internal val copulas: Set<String> by lazy { Dictionary.words("english-words.txt", "copulas") }

    internal val modals: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "modals") }

    internal val preps: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "prepositions") }

    // ------------------------------------------------------------------ public

    /** Greetings that can start a longer message. */
    internal val greetings: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "greetings") }

    internal fun stems(w: String): List<String> {
        val out = mutableListOf<String>()
        if (w.endsWith("ies")) out += w.dropLast(3) + "y"
        if (w.endsWith("es")) out += w.dropLast(2)
        if (w.endsWith("s")) out += w.dropLast(1)
        if (w.endsWith("ied")) out += w.dropLast(3) + "y"
        if (w.endsWith("ed")) { out += w.dropLast(2); out += w.dropLast(1); out += w.dropLast(3) }
        if (w.endsWith("ing")) { out += w.dropLast(3); out += w.dropLast(3) + "e"; out += w.dropLast(4) }
        if (w.endsWith("ly")) out += w.dropLast(2)
        if (w.endsWith("er")) { out += w.dropLast(2); out += w.dropLast(1) }
        if (w.endsWith("est")) out += w.dropLast(3)
        val irregular = mapOf(
            "went" to "go", "gone" to "go", "ate" to "eat", "eaten" to "eat", "saw" to "see", "seen" to "see",
            "had" to "have", "has" to "have", "made" to "make", "said" to "say", "told" to "tell",
            "gave" to "give", "given" to "give", "came" to "come", "knew" to "know", "known" to "know",
            "thought" to "think", "felt" to "feel", "slept" to "sleep", "wrote" to "write", "heard" to "hear",
            "bought" to "buy", "sold" to "sell", "took" to "take", "got" to "get", "found" to "find",
            "left" to "leave", "drank" to "drink", "sang" to "sing", "ran" to "run", "brought" to "bring",
            "kept" to "keep", "met" to "meet", "taught" to "teach", "children" to "child", "men" to "man",
            "women" to "woman", "feet" to "foot", "better" to "good", "worse" to "bad", "loving" to "love",
        )
        irregular[w]?.let { out.add(0, it) }
        return out
    }

    internal val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "twenty" to 20, "hundred" to 100,
    )

    /** nasin nanpa pona: ale=100, mute=20, luka=5, tu=2, wan=1. */
    internal fun number(n: Int): String {
        if (n <= 0) return "ala"
        var r = n
        val parts = mutableListOf<String>()
        for ((v, word) in listOf(100 to "ale", 20 to "mute", 5 to "luka", 2 to "tu", 1 to "wan")) {
            while (r >= v) { parts += word; r -= v }
        }
        return parts.joinToString(" ")
    }

    internal val placeHints: Set<String> by lazy { Dictionary.words("english-words.txt", "place-hints") }
}

// ---------------------------------------------------------------- shared by the stages

/** Part of speech of an English word, as [EnglishTagger] sees it. */
internal enum class K { PRON, NOUN, ADJ, VERB, PREVERB, PREP, POSS, WH, TIME, NEG, AUX, COP, MODAL,
    INTENS, ADV, AND, OR, BUT, NAME, NUM, OF, COMMA, DROP, UNKNOWN, LIKE, VOC }

/** One tagged English word and its toki pona. */
internal data class Item(val en: String, val tp: String, val k: K)

    // ------------------------------------------------------------------ vocabulary

// Patterns compiled once, not on every call.
internal val LOOK_SEEM_RE = Regex("^(.+?)\\s+(look|looks|looked|seem|seems|seemed)\\s+(.+)$", RegexOption.IGNORE_CASE)
internal val SENSE_VERB_RE = Regex("^(.+?)\\s+(smell|smells|smelled|smelt|stink|stinks|stank|taste|tastes|tasted|sound|sounds|sounded)(?:\\s+(.*))?$", RegexOption.IGNORE_CASE)
internal val NON_WORD_RE = Regex("[^a-z0-9' ]")
internal val WHITESPACE_RE = Regex("\\s+")
internal val ICE_CREAM_RE = Regex("(?i)\\bice cream\\b")
internal val TIME_PHRASE_RE = Regex("(?i)\\b(this|next|last)\\s+(morning|afternoon|evening|night|weekend|week|month|year|time)\\b")
internal val POSSESSIVE_RE = Regex("(\\w)'s\\b")
internal val TOKEN_RE = Regex("[A-Za-z0-9']+|,")
