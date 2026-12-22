package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.English.Person

/** The result of translating a text, in either direction. */
data class Translation(
    /** Best natural-ish rendering. */
    val output: String,
    /** Word-by-word gloss, so the reader can see where the meaning came from. */
    val gloss: String = "",
    /** Words the dictionary didn't know (shown in square brackets in the output). */
    val unknown: List<String> = emptyList(),
    /** For English -> toki pona: each toki pona sentence produced, paired with the English it came from. */
    val sources: List<Pair<String, String>> = emptyList(),
)

/**
 * Rule-based toki pona -> English.
 *
 * Grammar handled:
 *  - "mi"/"sina" subjects without "li", other subjects with "li", several "li" predicates
 *  - "e" objects (several), prepositions lon/tawa/tan/kepeken/sama/poka
 *  - "la" context clauses ("tenpo pini la" -> "In the past,"), "o" vocatives and imperatives
 *  - "pi" regrouping, "en"/"anu" in noun phrases, pronoun possessives ("tomo mi" -> "my house")
 *  - preverbs (wile, ken, kama, awen, sona, alasa, lukin, open, pini)
 *  - negation with "ala", yes/no questions "X ala X", "seme" questions
 *  - compounds ("jan pona" -> "friend"), names ("jan Ana" -> "Ana"), trailing "a" emphasis
 *  - whole-sentence idioms ("toki!", "mi olin e sina", "lape pona")
 */
class TokiPonaToEnglish {

    /** Whether a noun phrase is a subject (I, they) or an object (me, them). */
    private enum class Role { SUBJECT, OBJECT }

    /** A translated predicate, before it is joined to its subject and conjugated. */
    private data class VP(
        /** True for "is/are" + [complement] ("ona li pona" -> "they are good"); false for a verb. */
        val copula: Boolean,
        /** The verb in base form, possibly several words ("want to eat"); unused when [copula]. */
        val verb: String,
        /** What follows the verb: objects, an adjective, prepositional phrases. */
        val complement: String,
        /** Whether the predicate had "ala". */
        val negated: Boolean,
        /** Whether it is an "X ala X" yes/no question. */
        val yesNo: Boolean,
    )

    // lazy: the dictionary loads after the translator is created
    /** Whole sentences with a set translation: the tokipona.org list plus hand-picked ones, which win. */
    private val sentenceIdioms: Map<String, String> by lazy {
        TokiPonaOrg.SENTENCES + mapOf(
        "toki" to "Hello!", "toki a" to "Hello!", "mi olin e sina" to "I love you.",
        "mi olin mute e sina" to "I love you so much.", "mi olin e sina mute" to "I love you all.",
        "sina pilin seme" to "How are you feeling?", "sina pona ala pona" to "Are you okay?",
        "tawa pona" to "Goodbye! (to someone leaving)", "awen pona" to "Goodbye! (to someone staying)",
        "lape pona" to "Good night!", "suno pona" to "Good morning!", "pona" to "Good! / Thanks!",
        "sina pona" to "Thank you! (literally: you are good)", "mi pilin pona" to "I'm happy.",
        "mi pilin ike" to "I'm sad.", "pona tawa sina" to "Best wishes to you!",
        "pona ala pona" to "Okay?", "ni li tan seme" to "Why?",
        "mi kama" to "I'm coming.", "mi kama sin" to "I'll be back.", "ale li pona" to "Everything is fine.",
        "mi sona ala" to "I don't know.", "seme" to "What?", "n" to "Hmm.", "a a a" to "Ha ha ha!",
        "kama pona" to "Welcome!", "moku pona" to "Enjoy your meal!", "mi wile lukin e sina" to "I miss you.",
        "omekapo" to "Goodbye!", "kulijo" to "Cool!", "nja" to "Meow!", "mi wekama" to "Be right back.",
        "mi tawa" to "I'm leaving.", "mi lape" to "I'm going to sleep.", "pakala" to "Damn!", "mi pakala" to "I'm sorry. (literally: I messed up)",
    )
    }

    // lazy: the dictionary loads after the translator is created
    /** Set translations for the context before "la" ("tenpo pini la" -> "In the past,"). */
    private val laIdioms: Map<String, String> by lazy {
        TokiPonaOrg.LA_PHRASES + mapOf(
        "tenpo pini" to "In the past", "tenpo ni" to "Now", "tenpo kama" to "In the future",
        "tenpo suno ni" to "Today", "tenpo pimeja ni" to "Tonight", "tenpo suno kama" to "Tomorrow",
        "tenpo suno pini" to "Yesterday", "tenpo pimeja" to "At night", "tenpo suno" to "During the day",
        "tenpo ale" to "Always", "tenpo seme" to "When", "tan seme" to "Why", "tan ni" to "Because of this",
        "taso" to "But", "kin" to "Also", "mi" to "For me", "sina" to "For you",
        "tenpo kama lili" to "Soon", "tenpo lili" to "Soon", "ni" to "So", "tenpo mute" to "Often",
        "seme" to "Why", "kama" to "Later", "tenpo wan" to "Once", "tenpo suli" to "For a long time", "tenpo sama" to "At the same time",
        "tenpo open" to "In the beginning", "tenpo poka" to "Recently",
    )
    }

    /** Words that read as adjectives when they are the whole predicate ("ona li pona"). */
    private val adjectiveFirst = setOf(
        "pona", "ike", "suli", "lili", "wawa", "suwi", "nasa", "sin", "lete", "seli", "jelo", "laso",
        "loje", "walo", "pimeja", "kule", "mute", "ale", "ali", "sama", "ante", "pakala", "jaki",
        "majuna", "powe", "kapesi", "unu", "kiki", "oke", "teje", "soto", "usawi", "kese", "apeja",
        "mijomi", "melome", "puwa", "owe", "jami", "kulijo", "pika", "penpo",
        "epiku", "namako", "monsuta", "taso", "lon", "kiwen", "ko", "linja", "sike", "leko", "nena",
        "insa", "weka", "poka", "pini", "open", "musi", "moli", "suno", "sewi", "anpa",
    )

    /** How a modifier reads after a verb ("moku mute" -> "eat a lot"). */
    private val adverbs = mapOf(
        "mute" to "a lot", "pona" to "well", "ike" to "badly", "lili" to "a little", "kin" to "too",
        "taso" to "only", "wawa" to "hard", "sin" to "again", "suli" to "greatly", "nasa" to "strangely",
        "mi" to "myself", "sina" to "yourself", "ni" to "like this", "ale" to "completely",
    )

    /** Words that put a name after them ("jan Sala", "ma Kanata"); the English keeps just the name. */
    private val nameHeads = setOf("jan", "ma", "meli", "mije", "soweli", "kulupu", "tomo", "toki", "nasin", "ilo", "waso")

    /**
     * Translates [text], sentence by sentence; line breaks are kept. Unusual spaces from pasted text are treated as plain spaces.
     */
    fun translate(text: String): Translation {
        @Suppress("NAME_SHADOWING") val text = normalizeSpaces(text)
        val unknown = mutableListOf<String>()
        val outSentences = mutableListOf<String>()
        val glossSentences = mutableListOf<String>()

        SENTENCE_RE.findAll(text).forEach { match ->
            val chunk = match.value
            val punctuation = chunk.takeLastWhile { it in ".!?:;" }
            val words = tokenize(chunk.dropLast(punctuation.length))
            if (words.isEmpty()) return@forEach
            val names = words.filter { isName(it) }.toSet()
            words.filter { !isName(it) && !Lexicon.isWord(it) }.forEach { if (it !in unknown) unknown += it }
            var sentence = translateSentence(words, names)
            if ('?' in punctuation && !sentence.endsWith("?")) sentence = sentence.trimEnd('.', '!') + "?"
            if ('!' in punctuation && sentence.endsWith(".")) sentence = sentence.dropLast(1) + "!"
            outSentences += sentence
            glossSentences += words.joinToString(" ") { glossOf(it) }
        }
        return Translation(outSentences.joinToString(" "), glossSentences.joinToString(" / "), unknown)
    }

    // ---------------------------------------------------------------- tokenizing

    /**
     * Words, lowercased except names. A capital letter marks a name anywhere but the first word, even when
     * the name is also a dictionary word ("waso Su", "soweli Ku"); a capitalized first word is a name only
     * if it isn't a dictionary word ("Mi olin e sina" is sentence case).
     */
    private fun tokenize(text: String): List<String> =
        text.split(WORD_SPLIT_RE)
            .map { token -> token.filter { it.isLetter() || it == '-' } }
            .filter { it.isNotEmpty() }
            .mapIndexed { i, token ->
                val name = token.first().isUpperCase() && (i > 0 || !Lexicon.isWord(token.lowercase()))
                if (name) token else token.lowercase()
            }

    /** A proper name: [tokenize] keeps names capitalized and lowercases everything else. */
    private fun isName(word: String) = word.first().isUpperCase()

    /** One word's gloss, for the word-by-word line under a translation. */
    private fun glossOf(word: String): String {
        if (isName(word)) return word
        if (word in Lexicon.PARTICLES && word != "a" && word != "en" && word != "anu") return "[$word]"
        val entry = Lexicon.get(word) ?: return "[$word?]"
        if (word in adjectiveFirst || word == "ala") return entry.modifier.ifBlank { entry.noun }
        return entry.noun.ifBlank { entry.modifier }.ifBlank { entry.verb }.ifBlank { word }
    }

    // ---------------------------------------------------------------- sentences

    /** [names]: names in this sentence, so they keep their capital letter mid-sentence. */
    private fun translateSentence(input: List<String>, names: Set<String>): String {
        var words = input
        var exclaim = false
        while (words.size > 1 && words.last() == "a") { words = words.dropLast(1); exclaim = true }
        while (words.size > 1 && words.first() == "a") { words = words.drop(1); exclaim = true }

        sentenceIdioms[words.joinToString(" ")]?.let { return it }

        // "taso" opening a sentence is "But": "taso mi wile e sina" -> "But I want you."
        if (words.size > 1 && words.first() == "taso" && words[1] != "la") {
            return "But " + lowerFirst(translateSentence(words.drop(1), names), names)
        }

        smellSentence(words)?.let { return it + if (exclaim) "!" else "." }

        val laIndex = words.indexOf("la")
        val result = if (laIndex > 0 && laIndex < words.size - 1) {
            val context = words.subList(0, laIndex)
            val main = words.subList(laIndex + 1, words.size)
            val contextKey = context.joinToString(" ")
            val contextEnglish = laIdioms[contextKey] ?: when {
                "li" in context || (context.first() in setOf("mi", "sina") && context.size > 1) ->
                    "If " + lowerFirst(clause(context, names), names)
                context.first() == "tenpo" -> "At the time of " + np(context, Role.OBJECT)
                else -> "As for " + np(context, Role.OBJECT)
            }
            // nested "la": recurse so "A la B la C" still works
            val mainEnglish = translateSentence(main, names).trimEnd('.', '!', '?')
            "$contextEnglish, ${lowerFirst(mainEnglish, names)}"
        } else {
            clause(words, names)
        }
        val trimmed = result.trimEnd('.', '!', '?')
        val endsAsQuestion = result.endsWith("?") || "seme" in words
        val end = when {
            endsAsQuestion -> "?"
            exclaim || result.endsWith("!") -> "!"
            else -> "."
        }
        return English.capitalize(trimmed) + end
    }

    /**
     * "kon X li ike" -> "X smells bad". kon is also spirit/air, so only predicates that describe a smell
     * count (bad, gross, sweet, strange, strong); "kon sina li pona" stays "your spirit is good".
     */
    private val smellWords = mapOf("ike" to "bad", "jaki" to "gross", "suwi" to "sweet", "nasa" to "strange", "wawa" to "strong")

    /** "kon X li ADJ" (X smells ADJ), said the English way; null if the sentence isn't one. */
    private fun smellSentence(words: List<String>): String? {
        if (words.size < 4 || words[0] != "kon") return null
        val li = words.indexOf("li")
        if (li < 2) return null
        val predicate = words.drop(li + 1).filter { it != "a" }
        val owner = words.subList(1, li)
        if (predicate.isEmpty() || predicate.any { it !in smellWords && it != "mute" && it != "ala" }) return null
        if (predicate.first() !in smellWords || "e" in owner || "pi" in owner) return null
        val subject = np(owner, Role.SUBJECT)
        val plural = subject in setOf("I", "you", "we", "they", "you all") || subject.endsWith("s") && !subject.endsWith("ss")
        val negated = "ala" in predicate
        val very = if ("mute" in predicate) "really " else ""
        val adjective = smellWords.getValue(predicate.first())
        val verb = when { negated -> if (plural) "don't smell" else "doesn't smell"; plural -> "smell"; else -> "smells" }
        return English.capitalize("$subject $verb $very$adjective")
    }

    /** Lower-cases the first letter, except for "I" and the sentence's [names]. */
    private fun lowerFirst(text: String, names: Set<String>): String {
        val first = text.substringBefore(' ').trimEnd(',', '.', '!', '?')
        return if (first == "I" || text.startsWith("I'") || first in names) text
        else text.replaceFirstChar { it.lowercaseChar() }
    }

    /**
     * Translates one clause (no "la"): handles "o" for addressing and commands, finds the subject and each "li" predicate. [names] keep their capital letter.
     */
    private fun clause(words: List<String>, names: Set<String> = emptySet()): String {
        if (words.isEmpty()) return ""

        // Vocative / imperative with "o"
        val oIndex = words.indexOf("o")
        if (oIndex > 0) {
            val addressee = np(words.subList(0, oIndex), Role.SUBJECT)
            val rest = words.subList(oIndex + 1, words.size)
            if (rest.isEmpty()) return "Hey $addressee!"
            // the speaker's own set phrase after the name ("jan Sala o, mi pakala" -> "Sala, I'm sorry");
            // others stay literal ("jan Ana o, sina pona" -> "Ana, you are good")
            if (rest.size > 1 && rest[0] == "mi") sentenceIdioms[rest.joinToString(" ")]?.let { return "$addressee, ${lowerFirst(it, names)}" }
            val isStatement = "li" in rest || (rest.first() in setOf("mi", "sina") && rest.size > 1)
            val body = if (isStatement) clause(rest, names).trimEnd('.') else imperative(rest)
            return "$addressee, ${lowerFirst(body, names)}"
        }
        if (oIndex == 0) return imperative(words.drop(1))

        val liIndex = words.indexOf("li")
        val subject: List<String>
        val predicates: List<List<String>>
        when {
            liIndex > 0 -> {
                subject = words.subList(0, liIndex)
                predicates = splitOn(words.subList(liIndex + 1, words.size), "li")
            }
            words.first() in setOf("mi", "sina") && words.size > 1 -> {
                subject = listOf(words.first())
                predicates = splitOn(words.drop(1), "li")
            }
            else -> return English.capitalize(np(words, Role.SUBJECT)) // a fragment, e.g. "jan pona mi"
        }

        // "X li pona tawa Y" is how toki pona says "Y likes X": "sina pona tawa mi" -> "I like you"
        predicates.singleOrNull()?.let { predicateWords ->
            val negated = predicateWords.getOrNull(1) == "ala"
            val rest = if (negated) listOf(predicateWords[0]) + predicateWords.drop(2) else predicateWords
            if (rest.size >= 3 && rest[0] == "pona" && rest[1] == "tawa" && "e" !in rest && "la" !in rest) {
                val liker = rest.drop(2)
                val likerPerson = personOf(liker)
                val like = if (negated) "${English.doAux(likerPerson)}n't like" else English.conjugate("like", likerPerson)
                return English.capitalize("${np(liker, Role.SUBJECT)} $like ${np(subject, Role.OBJECT)}")
            }
        }

        val person = personOf(subject)
        val subjectEnglish = np(subject, Role.SUBJECT)
        val verbPhrases = predicates.filter { it.isNotEmpty() }.map { predicate(it) }
        if (verbPhrases.isEmpty()) return English.capitalize(subjectEnglish)

        val first = verbPhrases.first()
        if (first.copula && first.complement.startsWith("\u0000")) {
            val questionWord = first.complement.drop(1)
            return "${English.capitalize(questionWord)} ${English.copula(person)} ${if (subjectEnglish == "I") "I" else subjectEnglish.replaceFirstChar { character -> if (isName(subjectEnglish.substringBefore(' '))) character else character.lowercaseChar() }}?"
        }
        val firstText = if (first.yesNo) question(subjectEnglish, first, person) else statement(subjectEnglish, first, person)
        val more = verbPhrases.drop(1).joinToString("") { " and " + vpText(it, person) }
        return English.capitalize(firstText + more) + if (first.yesNo) "?" else ""
    }

    /** A command: "o moku" -> "Eat!", "o moku ala" -> "Don't eat!". */
    private fun imperative(words: List<String>): String {
        if (words.isEmpty()) return ""
        val verbPhrase = predicate(words)
        var body = if (verbPhrase.copula) "be ${verbPhrase.complement}" else "${verbPhrase.verb} ${verbPhrase.complement}"
        if (words.takeLast(2) == listOf("e", "sina")) body = body.replace(YOU_AT_END_RE, "yourself") // "o awen e sina"
        return English.capitalize((if (verbPhrase.negated) "don't " else "") + body.trim()) + "!"
    }

    /** Splits [words] at every [separator], keeping empty parts. */
    private fun splitOn(words: List<String>, separator: String): List<List<String>> {
        val out = mutableListOf(mutableListOf<String>())
        for (word in words) if (word == separator) out += mutableListOf<String>() else out.last() += word
        return out
    }

    /** The grammatical person of [subject], for verb agreement. */
    private fun personOf(subject: List<String>): Person = when {
        subject == listOf("mi") -> Person.FIRST_SG
        subject.firstOrNull() == "sina" -> Person.SECOND
        subject.firstOrNull() in setOf("mi", "ona") -> Person.PLURAL // "mi mute", "ona" read as they
        "en" in subject || "mute" in subject || "ale" in subject || "tu" in subject -> Person.PLURAL
        else -> Person.THIRD_SG
    }

    // ---------------------------------------------------------------- verb phrases

    /** A plain statement: subject then verb phrase. */
    private fun statement(subject: String, verbPhrase: VP, person: Person) = "$subject ${vpText(verbPhrase, person)}"

    /** The verb phrase conjugated for [person], with "not" or "do not" when negated. */
    private fun vpText(verbPhrase: VP, person: Person): String {
        val comp = if (verbPhrase.complement.isBlank()) "" else " ${verbPhrase.complement}"
        return when {
            verbPhrase.copula -> English.copula(person) + (if (verbPhrase.negated) " not" else "") + comp
            verbPhrase.verb.startsWith("can ") -> (if (verbPhrase.negated) "cannot" else "can") + verbPhrase.verb.removePrefix("can") + comp
            verbPhrase.negated -> "${English.doAux(person)} not ${verbPhrase.verb}$comp"
            else -> English.conjugate(verbPhrase.verb, person) + comp
        }
    }

    /** A yes/no question: "do/does", "can" or "is/are" moved in front of the subject. */
    private fun question(subject: String, verbPhrase: VP, person: Person): String {
        val comp = if (verbPhrase.complement.isBlank()) "" else " ${verbPhrase.complement}"
        val subjectText = if (subject == "I" || subject.first().isUpperCase() && isName(subject.substringBefore(' '))) subject else subject.replaceFirstChar { it.lowercaseChar() }
        return when {
            verbPhrase.copula -> "${English.copula(person)} $subjectText$comp"
            verbPhrase.verb.startsWith("can ") -> "can $subjectText${verbPhrase.verb.removePrefix("can")}$comp"
            else -> "${English.doAux(person)} $subjectText ${verbPhrase.verb}$comp"
        }
    }

    /**
     * Translates the words after "li" (or after mi/sina): preverbs, verb and objects, prepositions, or a description with "is".
     */
    private fun predicate(input: List<String>): VP {
        val words = input.toMutableList()
        var yesNo = false
        var negated = false

        if (words.size >= 3 && words[1] == "ala" && words[2] == words[0]) { yesNo = true; words.removeAt(2); words.removeAt(1) }
        if (words.size >= 2 && words[1] == "ala") { negated = true; words.removeAt(1) }
        // "ala" closing the predicate negates all of it: "ona li pilin pona ala" -> "they don't feel good"
        if (!negated && words.size >= 3 && words.last() == "ala" && "e" !in words && words.none { it in Lexicon.PREPOSITIONS }) {
            negated = true; words.removeAt(words.size - 1)
        }

        // "kama" + a noun phrase = become: "ona li kama soweli Kisa" -> "they become Kisa",
        // also after a preverb: "ona li ken kama kulupu suli" -> "they can become a big group"
        val preverbSkip = if (words.getOrNull(0) in Lexicon.PREVERBS && words.getOrNull(1) == "kama") 1 else 0
        if (words.size >= preverbSkip + 2 && words[preverbSkip] == "kama" && "e" !in words && words.drop(preverbSkip + 1).none { it in Lexicon.PREPOSITIONS } &&
            (words.drop(preverbSkip + 1).any { isName(it) } || words[preverbSkip + 1] in BECOME_NOUNS)
        ) {
            val rest = words.drop(preverbSkip + 1)
            val phrase = np(rest, Role.OBJECT)
            // a named thing is definite: "becomes the reptile Jesa"; a bare name needs nothing: "becomes Kisa"
            val objectText = when {
                rest.none { isName(it) } -> English.article(phrase)
                isName(phrase.substringBefore(' ')) -> phrase
                else -> "the $phrase"
            }
            val verb = if (preverbSkip == 1) "${Lexicon.PREVERBS[words[0]]} become" else "become"
            return VP(false, verb, objectText, negated, yesNo)
        }

        // "tawa" + only manner words is moving, not a place: "li tawa wawa" -> "moves fast", "tawa taso" -> "just goes"
        if (words.size >= 2 && words[0] == "tawa" && words.drop(1).all { it in MANNER_WORDS }) {
            val how = words.drop(1).joinToString(" ") { if (it == "wawa") "fast" else adverbs[it] ?: "" }.trim()
            return VP(false, "move", how, negated, yesNo)
        }

        // preverb + preposition: "mi wile tawa ma Kanata" -> "I want to go to Kanata", "sina ken sama mi" -> "you can be like me"
        // ("alasa lon" is hunting somewhere, so only these preverbs)
        if (words.size >= 3 && (words[0] == "wile" || words[0] == "ken" || (words[0] == "awen" && words[1] == "lon")) &&
            words[1] in Lexicon.PREPOSITIONS && "e" !in words
        ) {
            val preverb = Lexicon.PREVERBS.getValue(words[0])
            // "lon poka sina": the second preposition belongs to the first ("next to you")
            val (target, more) = if (words[1] != "tawa" && words[2] in Lexicon.PREPOSITIONS) words.drop(2) to "" else targetAndPreps(words.drop(2))
            if (words[1] == "tawa" && target.isEmpty()) return VP(false, "$preverb go", more, negated, yesNo) // "ken tawa lon kon": move in the air
            val objectText = np(target, Role.OBJECT)
            val tail = if (more.isEmpty()) "" else " $more"
            return when {
                words[0] == "awen" -> VP(false, "stay", prepPhrase("lon", target) + tail, negated, yesNo)
                words[1] == "tawa" -> VP(false, "$preverb go", (if (objectText == "house") "home" else "to ${theIfBare(objectText)}") + tail, negated, yesNo)
                words[1] == "kepeken" -> VP(false, "$preverb use", objectText + tail, negated, yesNo)
                else -> VP(false, "$preverb be", prepPhrase(words[1], target) + tail, negated, yesNo)
            }
        }

        // "awen" + a description is staying that way: "sina awen pona" -> "you stay good"
        if (words.size >= 2 && words[0] == "awen" && words[1] in adjectiveFirst && "e" !in words && words.none { it in Lexicon.PREPOSITIONS }) {
            return VP(false, "stay", adjectivePhrase(words.drop(1)), negated, yesNo)
        }
        // starting or stopping to move: "ona li open tawa" -> "they start to move"
        if (words.size >= 2 && (words[0] == "open" || words[0] == "pini") && words[1] == "tawa" && words.drop(2).all { it in MANNER_WORDS }) {
            val how = words.drop(2).joinToString(" ") { if (it == "wawa") "fast" else adverbs[it] ?: "" }.trim()
            return VP(false, if (words[0] == "open") "start to move" else "stop moving", how, negated, yesNo)
        }

        // preverb + verb ("wile moku" -> "want to eat")
        var preverb: String? = null
        if (words.size >= 2 && words[0] in Lexicon.PREVERBS && words[1] !in Lexicon.PARTICLES &&
            words[1] !in Lexicon.PREPOSITIONS && !isCompound(words[0], words[1])
        ) {
            val next = Lexicon.get(words[1])
            if (next != null && (next.verb.isNotBlank() || next.intrans.isNotBlank())) {
                preverb = Lexicon.PREVERBS[words[0]]
                words.removeAt(0)
                if (words.size >= 3 && words[1] == "ala" && words[2] == words[0]) { yesNo = true; words.removeAt(2); words.removeAt(1) }
                if (words.size >= 2 && words[1] == "ala") { negated = true; words.removeAt(1) }
            }
        }

        // split into head / objects / prepositional phrases
        val head = mutableListOf<String>()
        val objects = mutableListOf<MutableList<String>>()
        val prepositionPhrases = mutableListOf<Pair<String, MutableList<String>>>()
        var current: MutableList<String> = head
        for (i in words.indices) {
            val word = words[i]
            val previousWord = words.getOrNull(i - 1)
            when (word) {
                "e" -> { current = mutableListOf(); objects += current }
                in Lexicon.PREPOSITIONS if current.isNotEmpty() && i + 1 < words.size &&
                        !(previousWord != null && isCompound(previousWord, word)) && words[i + 1] != "e" -> {
                    current = mutableListOf(); prepositionPhrases += word to current
                }

                else -> current += word
            }
        }
        val prepositionText = prepositionPhrases.joinToString("") { (preposition, nounPhrase) -> " " + prepPhrase(preposition, nounPhrase) }

        // The head itself is a preposition: "ona li lon tomo", "mi tawa ma"
        if (head.size > 1 && head[0] in Lexicon.PREPOSITIONS && objects.isEmpty() && preverb == null &&
            head.drop(1).any { it !in MANNER_WORDS }
        ) {
            val rest = np(head.drop(1), Role.OBJECT)
            return when (head[0]) {
                "tawa" -> VP(false, "go", (if (rest == "house") "home" else "to ${theIfBare(rest)}") + prepositionText, negated, yesNo)
                "kepeken" -> VP(false, "use", "$rest$prepositionText", negated, yesNo)
                else -> VP(true, "", prepPhrase(head[0], head.drop(1)) + prepositionText, negated, yesNo)
            }
        }

        val headWord = head.firstOrNull() ?: return VP(true, "", prepositionText.trim(), negated, yesNo)
        val entry = Lexicon.get(headWord)
        val modifiers = head.drop(1)
        // "pilin ike" is listed as a noun ("sadness"), but as a predicate it's a feeling: "mi pilin ike tawa sina"
        val headIsCompound = modifiers.isNotEmpty() && isCompound(headWord, modifiers[0]) && headWord != "pilin"

        fun withPreverb(verb: String) = if (preverb != null) "$preverb $verb" else verb

        if (objects.isNotEmpty()) {
            val verb = entry?.verb?.ifBlank { null }
                ?: entry?.intrans?.ifBlank { null }
                ?: "treat as ${entry?.noun ?: "[$headWord]"}"
            val objectsText = objects.filter { it.isNotEmpty() }.joinToString(" and ") { np(it, Role.OBJECT) }
            val adverbText = modifiers.joinToString("") { " " + (adverbs[it] ?: Lexicon.get(it)?.modifier ?: "[$it]") }
            return VP(false, withPreverb(verb), (objectsText + adverbText + prepositionText).trim(), negated, yesNo)
        }

        if (entry != null && entry.intrans.isNotBlank() && !headIsCompound &&
            (headWord !in adjectiveFirst || preverb != null)
        ) {
            val adverbText = if (headWord in setOf("pilin", "lukin", "kute")) {
                modifiers.joinToString("") { " " + (Lexicon.get(it)?.modifier ?: "[$it]") } // "feel good", "look nice"
            } else {
                modifiers.joinToString("") { " " + (adverbs[it] ?: Lexicon.get(it)?.modifier ?: "[$it]") }
            }
            val towards = if (headWord == "pilin") prepositionText.replaceFirst(" to ", " toward ") else prepositionText // feel bad toward you
            return VP(false, withPreverb(entry.intrans), (adverbText + towards).trim(), negated, yesNo)
        }

        // "ni li seme?" -> "What is this?"
        if (head == listOf("seme") || head == listOf("jan", "seme")) {
            val questionWord = if (head.size == 2) "who" else "what"
            return VP(true, "", "\u0000$questionWord", negated, yesNo) // marker handled in clause()
        }

        // copula
        val complement = when (headWord) {
            in adjectiveFirst if headIsCompound -> np(head, Role.OBJECT)
            in adjectiveFirst -> adjectivePhrase(head)
            else -> English.article(np(head, Role.OBJECT))
        }
        return if (preverb != null) VP(false, "$preverb be", (complement + prepositionText).trim(), negated, yesNo)
        else VP(true, "", (complement + prepositionText).trim(), negated, yesNo)
    }

    /**
     * Splits what follows a verb into its target and any further prepositional phrases:
     * "ma Kanata lon tenpo kama" -> ("ma Kanata", "in the future"); "lon kon sama waso" -> ("", "in the air like the bird").
     */
    private fun targetAndPreps(words: List<String>): Pair<List<String>, String> {
        val cuts = words.indices.filter { i ->
            words[i] in Lexicon.PREPOSITIONS && i < words.size - 1 &&
                (i == 0 || (words[i - 1] !in Lexicon.PREPOSITIONS && !isCompound(words[i - 1], words[i]))) // "lon poka sina" stays whole
        }
        if (cuts.isEmpty()) return words to ""
        val target = words.take(cuts.first())
        val prepositionPhrases = cuts.mapIndexed { position, i -> prepPhrase(words[i], words.subList(i + 1, cuts.getOrElse(position + 1) { words.size })) }
        return target to prepositionPhrases.joinToString(" ")
    }

    /**
     * An English prepositional phrase: "lon tomo" -> "in the house" ("at home" for one's own house; "lon poka" -> "next to").
     */
    private fun prepPhrase(preposition: String, words: List<String>): String {
        // "lon poka sina" -> "next to you", not "in your side"
        if (preposition == "lon" && words.size > 1 && words[0] == "poka") {
            val of = words.drop(if (words[1] == "pi" && words.size > 2) 2 else 1) // "lon poka pi kulupu ante"
            return "next to ${theIfBare(np(of, Role.OBJECT))}"
        }
        val objectText = np(words, Role.OBJECT)
        return when (preposition) {
            "lon" -> if (objectText == "house" || objectText == "my house") "at home" else "in ${theIfBare(objectText)}"
            "tawa" -> "to ${theIfBare(objectText)}"
            "tan" -> "from ${theIfBare(objectText)}"
            "kepeken" -> "with ${theIfBare(objectText)}"
            "sama" -> "like ${theIfBare(objectText)}"
            "poka" -> "with ${theIfBare(objectText)}"
            else -> "$preposition $objectText"
        }
    }

    /** Adds "the" before [nounPhrase] unless it is a pronoun, a name, possessive or otherwise already definite. */
    private fun theIfBare(nounPhrase: String): String {
        val pronouns = setOf("me", "you", "them", "us", "it", "this", "everything", "nothing", "everyone", "who", "what")
        val first = nounPhrase.substringBefore(' ')
        return if (nounPhrase in pronouns || first in setOf("my", "your", "their", "our", "this", "all", "many", "no", "which") ||
            first.firstOrNull()?.isUpperCase() == true || first.startsWith("[")) nounPhrase else "the $nounPhrase"
    }

    /** An adjective with its intensifiers ("pona mute" -> "very good"). */
    private fun adjectivePhrase(words: List<String>): String {
        val head = Lexicon.get(words[0])?.modifier?.ifBlank { null } ?: "[${words[0]}]"
        val parts = mutableListOf<String>()
        var intensifier = ""
        for (word in words.drop(1)) when (word) {
            "mute" -> intensifier = "very "
            "lili" -> intensifier = "a little "
            "kin" -> parts += "too"
            else -> parts += (adverbs[word] ?: Lexicon.get(word)?.modifier ?: "[$word]")
        }
        return (intensifier + head + parts.joinToString("") { " $it" }).trim()
    }

    /** Whether "[first] [second]" starts a dictionary compound ("jan pona", "tomo tawa"), which must not be split. */
    private fun isCompound(first: String, second: String) = "$first $second" in Lexicon.COMPOUNDS

    // ---------------------------------------------------------------- noun phrases

    /**
     * Translates a noun phrase: "en"/"anu" lists, "pi" groups, a place inside the phrase ("jan lon tomo"), then [baseNp].
     */
    private fun np(words: List<String>, role: Role): String {
        if (words.isEmpty()) return ""
        // "ijo" as the whole phrase is "something": "mi wile e ijo" -> "I want something" ("ijo pi ..." stays "thing")
        if (words == listOf("ijo")) return "something"
        // a place or origin inside the phrase: "jan mute lon tomo sona" -> "people in the school",
        // "jan tan ma Kanata" -> "someone from Kanata" (not when it starts a compound, like "tomo tawa")
        val at = words.indexOfFirst { it == "lon" || it == "tan" }
        if (at > 0 && at < words.size - 1 && !isCompound(words[at - 1], words[at]) && "pi" !in words.take(at)) {
            return np(words.take(at), role) + " " + prepPhrase(words[at], words.drop(at + 1))
        }
        if ("en" in words) return splitOn(words, "en").filter { it.isNotEmpty() }.joinToString(" and ") { np(it, role) }
        if ("anu" in words) return splitOn(words, "anu").filter { it.isNotEmpty() }.joinToString(" or ") { np(it, role) }
        val piParts = splitOn(words, "pi").filter { it.isNotEmpty() }
        if (piParts.size > 1) {
            // a whole "pi" compound, optionally followed by modifiers: "jan pi kama sona (mi)" -> "(my) learner"
            val piIndex = words.indexOf("pi")
            for (end in words.size downTo piIndex + 2) {
                val gloss = Lexicon.COMPOUNDS[words.take(end).joinToString(" ")] ?: continue
                val rest = words.drop(end)
                // translate the modifiers around a stand-in head ("ijo" = "thing"), then swap the gloss in
                return if (rest.isEmpty()) gloss else baseNp(listOf("ijo") + rest, role).replaceFirst(THING_RE, gloss)
            }
            return baseNp(piParts.first(), role) + piParts.drop(1).joinToString("") { " of " + theIfBare(baseNp(it, Role.OBJECT)) }
        }
        return baseNp(words, role)
    }

    /**
     * Translates a simple noun phrase (no en/anu/pi): names, pronouns, compounds, the head noun and its modifiers.
     */
    private fun baseNp(segment: List<String>, role: Role): String {
        if (segment.isEmpty()) return ""

        // names: "jan Ana", "ma Kanata", or a bare name
        if (isName(segment[0])) return segment.joinToString(" ")
        if (segment.size >= 2 && segment[0] in nameHeads && isName(segment[1])) {
            val names = segment.drop(1).takeWhile { isName(it) }
            val rest = segment.drop(1 + names.size)
            val name = names.joinToString(" ")
            return if (rest.isEmpty()) name else "$name (${baseNp(listOf(segment[0]) + rest, role)})"
        }

        // pronoun heads
        if (segment[0] in setOf("mi", "sina", "ona")) {
            val plural = segment.getOrNull(1) == "mute"
            val pronoun = when (segment[0]) {
                "mi" -> if (plural) (if (role == Role.SUBJECT) "we" else "us") else (if (role == Role.SUBJECT) "I" else "me")
                "sina" -> if (plural) "you all" else "you"
                else -> if (role == Role.SUBJECT) "they" else "them"
            }
            val rest = segment.drop(if (plural) 2 else 1)
            return if (rest.isEmpty()) pronoun else "$pronoun (${rest.joinToString(" ") { Lexicon.get(it)?.modifier ?: "[$it]" }})"
        }

        // compound head, longest first
        var head: String? = null
        var consumed = 1
        for (length in minOf(4, segment.size) downTo 2) {
            Lexicon.COMPOUNDS[segment.take(length).joinToString(" ")]?.let { head = it; consumed = length }
            if (head != null) break
        }
        val headWord = head ?: (Lexicon.get(segment[0])?.noun?.ifBlank { null } ?: Lexicon.get(segment[0])?.modifier?.ifBlank { null } ?: "[${segment[0]}]")

        val dets = mutableListOf<String>()
        val adjectives = mutableListOf<String>()
        val names = mutableListOf<String>()
        var plural = false
        val modifiers = segment.drop(consumed)
        var i = 0
        while (i < modifiers.size) {
            val word = modifiers[i]
            val pair = modifiers.getOrNull(i + 1)?.let { "$word $it" }
            when {
                pair != null && pair in Lexicon.COMPOUNDS && word !in setOf("mi", "sina", "ona") -> {
                    adjectives += Lexicon.COMPOUNDS.getValue(pair); i++
                }
                word == "mi" && modifiers.getOrNull(i + 1) == "mute" -> { dets += "our"; i++ }
                word == "sina" && modifiers.getOrNull(i + 1) == "mute" -> { dets += "your"; i++ }
                word == "mi" -> dets += "my"
                word == "sina" -> dets += "your"
                word == "ona" -> dets += "their"
                word == "ni" -> dets.add(0, "this")
                word == "ale" || word == "ali" -> { dets.add(0, "all"); plural = true }
                word == "mute" -> plural = true
                word == "ala" -> dets.add(0, "no")
                word == "seme" -> dets.add(0, "which")
                word == "tu" -> { dets += "two"; plural = true }
                word == "wan" -> dets += "one"
                isName(word) -> names += word
                else -> adjectives += (Lexicon.get(word)?.modifier?.ifBlank { null } ?: Lexicon.get(word)?.noun ?: "[$word]")
            }
            i++
        }
        if ("this" in dets && plural) { dets.remove("this"); dets.add(0, "these") }
        var noun = headWord
        if (plural && " " !in noun && !noun.startsWith("[")) noun = English.pluralize(noun)
        else if (plural && "all" !in dets) dets += "many"
        // grammar words with no gloss (a stray e, la, pi...) add nothing rather than an empty word
        val pieces = (dets + adjectives.reversed() + noun + names).filter { it.isNotBlank() }
        return pieces.joinToString(" ")
    }
}

// Patterns compiled once, not on every call.
/** One sentence: text up to and including its end marks. */
private val SENTENCE_RE = Regex("[^.!?:;\\n]+[.!?:;]*")
/** Spaces and punctuation between words. */
private val WORD_SPLIT_RE = Regex("[\\s,\"“”()]+")
/** "thing"/"things", the stand-in head that np swaps for a compound's gloss. */
private val THING_RE = Regex("\\bthings?\\b")

/** After "li tawa"/"li lon", these describe the action ("tawa taso" = just go), not a place. */
private val MANNER_WORDS = setOf("taso", "kin", "wawa", "mute", "lili", "sin")

/** After "kama", these head a noun phrase, so "kama" means become ("kama kulupu suli" = become a big group). */
private val BECOME_NOUNS = setOf(
    "ijo", "jan", "soweli", "waso", "akesi", "kala", "pipi", "kulupu", "nimi", "kili", "mama", "monsuta",
    "meli", "mije", "tomo", "ma",
)

/** "you" at the end of a phrase (for "o awen e sina" -> "Keep yourself!"). */
private val YOU_AT_END_RE = Regex("\\byou$")
