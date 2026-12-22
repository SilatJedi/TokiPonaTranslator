package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishNormalizer.expandContractions

/** Data for [EnglishToTokiPona]: English word tables (from [Dictionary]'s english-words.txt), set phrases and word-form helpers. */
internal object EnglishVocabulary {
    /** Whole sentences with a set translation ("good morning", "I'm sorry"). */
    internal val sentenceIdioms: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "sentence-idioms") }

    /** Multi-word English phrases tagged as one word, longest first ("want to" -> wile, "a lot" -> mute). */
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

    /** Personal pronouns -> toki pona (I -> mi, she -> ona). */
    internal val pronouns: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "pronouns") }

    /** Possessive words -> the pronoun that follows the noun (my -> mi: "tomo mi"). */
    internal val possessives: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "possessives") }

    /** Question words -> toki pona (what -> seme, who -> jan seme). */
    internal val questionWords: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "wh") }

    /** Time words and phrases -> toki pona time phrases (tomorrow -> tenpo suno kama), plus this/next/last + unit. */
    internal val timeWords: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "time-words") + timePhrases() }

    /** "this/next/last week" etc., joined into one word ("thisweek") by [expandContractions]. */
    internal fun timePhrases(): Map<String, String> {
        val units = mapOf(
            "morning" to "tenpo suno open", "afternoon" to "tenpo suno monsi", "evening" to "tenpo pimeja open",
            "night" to "tenpo pimeja", "weekend" to "tenpo pi pali ala", "week" to "tenpo esun",
            "month" to "tenpo mun", "year" to "tenpo sike", "time" to "tenpo",
        )
        val which = mapOf("this" to "ni", "next" to "kama", "last" to "pini")
        return buildMap { for ((whichWord, whichTokiPona) in which) for ((unit, unitTokiPona) in units) put("$whichWord$unit", "$unitTokiPona $whichTokiPona") }
    }

    /** Verbs (base form) -> toki pona. */
    internal val verbs: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "verbs") }

    /** Predicate adjectives that toki pona says with a verb phrase. */
    internal val feelingAdjectives: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "feeling-adjectives") }

    /** Adjectives -> toki pona modifiers; an empty value means the word is dropped. */
    internal val adjectives: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "adjectives") }

    /** Nouns -> toki pona. */
    internal val nouns: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "nouns") }

    /** Pet names and terms of address (honey, babe) that become "jan olin o". */
    internal val vocatives: Set<String> by lazy { Dictionary.words("english-words.txt", "vocatives") }

    /** Words toki pona leaves out (the, a, just, please). */
    internal val dropWords: Set<String> by lazy { Dictionary.words("english-words.txt", "drop-words") }

    /** Auxiliary verbs with no toki pona word (do, will, been). */
    internal val auxiliaries: Set<String> by lazy { Dictionary.words("english-words.txt", "auxiliaries") }

    /** Forms of "to be". */
    internal val copulas: Set<String> by lazy { Dictionary.words("english-words.txt", "copulas") }

    /** Modal verbs -> toki pona preverbs (can -> ken, must -> wile). */
    internal val modals: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "modals") }

    /** Prepositions -> toki pona (in -> lon, to -> tawa). */
    internal val prepositions: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "prepositions") }

    // ------------------------------------------------------------------ public

    /** Greetings that can start a longer message. */
    internal val greetings: Map<String, String> by lazy { Dictionary.pairs("english-words.txt", "greetings") }

    /**
     * Possible base forms of an inflected English word ("eating" -> eat, "loved" -> love, "dogs" -> dog), most likely first.
     */
    internal fun stems(word: String): List<String> {
        val out = mutableListOf<String>()
        if (word.endsWith("ies")) out += word.dropLast(3) + "y"
        if (word.endsWith("es")) out += word.dropLast(2)
        if (word.endsWith("s")) out += word.dropLast(1)
        if (word.endsWith("ied")) out += word.dropLast(3) + "y"
        if (word.endsWith("ed")) { out += word.dropLast(2); out += word.dropLast(1); out += word.dropLast(3) }
        if (word.endsWith("ing")) { out += word.dropLast(3); out += word.dropLast(3) + "e"; out += word.dropLast(4) }
        if (word.endsWith("ly")) out += word.dropLast(2)
        if (word.endsWith("er")) { out += word.dropLast(2); out += word.dropLast(1) }
        if (word.endsWith("est")) out += word.dropLast(3)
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
        irregular[word]?.let { out.add(0, it) }
        return out
    }

    /** Number words -> values, for [number]. */
    internal val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "twenty" to 20, "hundred" to 100,
    )

    /** nasin nanpa pona: ale=100, mute=20, luka=5, tu=2, wan=1. */
    internal fun number(value: Int): String {
        if (value <= 0) return "ala"
        var remaining = value
        val parts = mutableListOf<String>()
        for ((amount, word) in listOf(100 to "ale", 20 to "mute", 5 to "luka", 2 to "tu", 1 to "wan")) {
            while (remaining >= amount) { parts += word; remaining -= amount }
        }
        return parts.joinToString(" ")
    }

    /** Names of places, which get "ma" instead of "jan" (Canada -> ma Kanata). */
    internal val placeHints: Set<String> by lazy { Dictionary.words("english-words.txt", "place-hints") }
}

// ---------------------------------------------------------------- shared by the stages

/** Part of speech of an English word, as [EnglishTagger] sees it. */
internal enum class K {
    /** Pronoun: I, you, she... */
    PRON,
    /** Noun. */
    NOUN,
    /** Adjective. */
    ADJ,
    /** Verb. */
    VERB,
    /** Helper verb that becomes a toki pona preverb: want to, can, start to... */
    PREVERB,
    /** Preposition: in, to, from, with... */
    PREP,
    /** Possessive: my, your, 's... */
    POSS,
    /** Question word: what, who, where... */
    WH,
    /** Time word or phrase, moved to the front with "la": today, tomorrow, next week... */
    TIME,
    /** Negation: not, never... */
    NEG,
    /** Auxiliary verb with no toki pona word: do, will, been... */
    AUX,
    /** Form of "to be". */
    COP,
    /** Modal verb: can, must... */
    MODAL,
    /** Intensifier: very, so, really... */
    INTENS,
    /** Adverb. */
    ADV,
    /** "and". */
    AND,
    /** "or". */
    OR,
    /** "but". */
    BUT,
    /** A name, made into a toki pona name. */
    NAME,
    /** A number. */
    NUM,
    /** "of". */
    OF,
    /** A comma (marks vocatives and clause breaks). */
    COMMA,
    /** A word toki pona leaves out: the, a, just, please... */
    DROP,
    /** A word the dictionary doesn't know; kept in [brackets]. */
    UNKNOWN,
    /** "like" as a verb, which toki pona says with "pona tawa". */
    LIKE,
    /** A pet name or term of address: honey, babe... */
    VOC,
}

/** One tagged English word and its toki pona. */
internal data class Item(val english: String, val tokiPona: String, val kind: K)

    // ------------------------------------------------------------------ vocabulary

// Patterns compiled once, not on every call.
/** "S looks/seems X", rewritten as "S is X". */
internal val LOOK_SEEM_RE = Regex("^(.+?)\\s+(look|looks|looked|seem|seems|seemed)\\s+(.+)$", RegexOption.IGNORE_CASE)
/** "S smells/tastes/sounds (X)", which toki pona says with a noun. */
internal val SENSE_VERB_RE = Regex("^(.+?)\\s+(smell|smells|smelled|smelt|stink|stinks|stank|taste|tastes|tasted|sound|sounds|sounded)(?:\\s+(.*))?$", RegexOption.IGNORE_CASE)
/** Anything but letters, digits, apostrophes and spaces (for matching set phrases). */
internal val NON_WORD_RE = Regex("[^a-z0-9' ]")
/** A run of whitespace. */
internal val WHITESPACE_RE = Regex("\\s+")
/** "ice cream", joined into one word before tagging. */
internal val ICE_CREAM_RE = Regex("(?i)\\bice cream\\b")
/** "this/next/last" + a time unit, joined into one word ("nextweek") before tagging. */
internal val TIME_PHRASE_RE = Regex("(?i)\\b(this|next|last)\\s+(morning|afternoon|evening|night|weekend|week|month|year|time)\\b")
/** A possessive 's, split off as its own token. */
internal val POSSESSIVE_RE = Regex("(\\w)'s\\b")
/** One token: a word (with apostrophes) or a comma. */
internal val TOKEN_RE = Regex("[A-Za-z0-9']+|,")
