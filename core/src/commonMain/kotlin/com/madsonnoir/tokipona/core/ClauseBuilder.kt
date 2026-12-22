package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishVocabulary.placeHints

/** Stage 4 of [EnglishToTokiPona]: builds toki pona clauses and noun phrases from tagged words. */
internal object ClauseBuilder {
    /**
     * Builds one toki pona clause from tagged words: vocative and time words first, then subject, li, verb, e objects and prepositions. [question] turns it into "X ala X" or a seme question.
     */
    internal fun clause(input: List<Item>, question: Boolean): String {
        var items = input.filter { it.kind != K.DROP }.toMutableList()

        // vocative: "Honey, ..." / "Sarah, ..." / "..., babe"
        var vocative: String? = null
        if (items.size >= 2 && items[0].kind in setOf(K.VOC, K.NAME) && items[1].kind == K.COMMA) {
            vocative = voc(items[0]); items = items.drop(2).toMutableList()
        } else if (items.size >= 2 && items.last().kind in setOf(K.VOC, K.NAME) && items[items.size - 2].kind == K.COMMA) {
            vocative = voc(items.last()); items = items.dropLast(2).toMutableList()
        }
        items = items.filter { it.kind != K.COMMA }.toMutableList()
        if (items.isNotEmpty() && items[0].kind == K.VOC && items.size == 1) return "${voc(items[0])} o"

        // time words go to the front as "X la"
        val times = items.filter { it.kind == K.TIME }.map { it.tokiPona }
        items = items.filter { it.kind != K.TIME }.toMutableList()

        // fix "her": possessive only when followed by a noun/adjective
        items = items.mapIndexed { index, it ->
            if (it.kind == K.POSS && it.english == "her") {
                val next = items.getOrNull(index + 1)
                if (next == null || next.kind !in setOf(K.NOUN, K.ADJ, K.NAME, K.UNKNOWN, K.NUM)) Item("her", "ona", K.PRON) else it
            } else it
        }.toMutableList()

        // leading wh-word
        var questionWordItem: Item? = null
        if (items.isNotEmpty() && items[0].kind == K.WH) { questionWordItem = items.removeAt(0) }

        // yes/no inversion: "Are you ...", "Do you ...", "Can you ..."
        var yesNo = false
        var copula = false
        var modal: String? = null
        if (items.isNotEmpty() && items[0].kind in setOf(K.COP, K.AUX, K.MODAL) && (question || questionWordItem != null)) {
            yesNo = questionWordItem == null
            val first = items.removeAt(0)
            if (first.kind == K.COP) copula = true
            if (first.kind == K.MODAL) modal = first.tokiPona
        }

        // imperative: starts with a verb (or "let us")
        val letUs = input.any { it.english == "let us" }
        val imperative = letUs || (!question && questionWordItem == null && items.isNotEmpty() &&
            (items[0].kind == K.VERB || items[0].kind == K.PREVERB || (items[0].kind == K.AUX && items.getOrNull(1)?.kind == K.NEG)))
        if (items.isNotEmpty() && items[0].kind == K.AUX && imperative) items.removeAt(0) // "don't ..."

        // subject
        var index = 0
        val subjectItems = mutableListOf<Item>()
        val nounPhraseKinds = setOf(K.PRON, K.NOUN, K.ADJ, K.POSS, K.NAME, K.NUM, K.UNKNOWN, K.OF, K.AND, K.OR, K.VOC)
        if (!imperative) {
            // "who loves you": wh-word is the subject
            when (questionWordItem?.english) {
                "who" if items.firstOrNull()?.kind in setOf(K.VERB, K.LIKE, K.PREVERB, K.MODAL) -> {
                    subjectItems += Item("who", "jan seme", K.NOUN); questionWordItem = null
                }
                "what" if items.firstOrNull()?.kind in setOf(K.VERB) -> {
                    subjectItems += Item("what", "seme", K.NOUN); questionWordItem = null
                }
                else -> {
                    while (index < items.size && items[index].kind in nounPhraseKinds) {
                        // stop an "adjective" run that is really the complement: "you are happy" handled by COP split
                        subjectItems += items[index]; index++
                    }
                }
            }
        }
        val rest = items.drop(index).toMutableList()

        // inverted question: "are you happy" -> subject already consumed, copula flag set
        // statement copula: "I am happy"
        var negated = false
        val preverbs = mutableListOf<String>()
        if (modal != null) preverbs += modal
        loop@ while (rest.isNotEmpty()) {
            when (rest[0].kind) {
                K.COP -> { copula = true; rest.removeAt(0) }
                K.AUX -> rest.removeAt(0)
                K.NEG -> { negated = true; rest.removeAt(0) }
                K.MODAL -> { preverbs += rest[0].tokiPona; rest.removeAt(0) }
                K.PREVERB -> { preverbs += rest[0].tokiPona; rest.removeAt(0) }
                K.ADV -> break@loop
                else -> break@loop
            }
        }
        // "keep going", "stop eating": verb used as preverb before another verb
        if (rest.size >= 2 && rest[0].kind == K.VERB && rest[1].kind == K.VERB && rest[0].tokiPona in setOf("awen", "pini", "open", "lukin", "wile")) {
            preverbs += rest.removeAt(0).tokiPona
        }

        val subjectTokiPona = if (subjectItems.isEmpty()) "" else np(subjectItems)

        // "I like X" -> "X li pona tawa mi"
        if (rest.firstOrNull()?.kind == K.LIKE) {
            rest.removeAt(0)
            val objectTokiPona = if (rest.isEmpty()) (if (questionWordItem?.english == "what") "seme" else "ni") else np(rest.filter { it.kind in nounPhraseKinds })
            val pred = (if (negated) "pona ala tawa" else if (yesNo) "pona ala pona tawa" else "pona tawa")
            val who = subjectTokiPona.ifEmpty { "sina" }
            return prefix(times, vocative) + "${liJoin(objectTokiPona)} $pred $who"
        }

        val predicate = StringBuilder()
        val verbItem = rest.firstOrNull()?.takeIf { it.kind == K.VERB }
        if (verbItem != null) rest.removeAt(0)

        // split remaining into: adverbs, objects, prepositional phrases
        val objects = mutableListOf<MutableList<Item>>()
        val prepositionPhrases = mutableListOf<Pair<String, MutableList<Item>>>()
        val advs = mutableListOf<String>()
        var currentObject: MutableList<Item>? = null
        var currentPreposition: MutableList<Item>? = null
        for (it in rest) {
            when (it.kind) {
                K.PREP -> { val prepositionObject = mutableListOf<Item>(); currentPreposition = prepositionObject; prepositionPhrases += it.tokiPona to prepositionObject; currentObject = null }
                K.INTENS, K.ADV -> advs += it.tokiPona
                K.NEG -> negated = true
                K.AUX, K.COP -> {}
                K.AND -> {
                    if (currentPreposition != null) currentPreposition.add(it) else currentObject = null
                }
                K.WH -> {
                    if (currentPreposition != null) currentPreposition.add(Item(it.english, "seme", K.NOUN))
                    else { currentObject = mutableListOf(Item(it.english, it.tokiPona, K.NOUN)); objects += currentObject }
                }
                K.VERB -> { // second verb ("I want to go eat"): treat as part of the verb chain
                    if (currentPreposition != null) currentPreposition.add(Item(it.english, it.tokiPona, K.NOUN))
                    else { currentObject = mutableListOf(Item(it.english, it.tokiPona, K.NOUN)); objects += currentObject }
                }
                else -> {
                    if (currentPreposition != null) currentPreposition.add(it)
                    else {
                        var target = currentObject
                        if (target == null) { target = mutableListOf(); objects += target; currentObject = target }
                        target.add(it)
                    }
                }
            }
        }

        val head: String
        val headRest: String
        if (verbItem != null) {
            val parts = verbItem.tokiPona.split(" ")
            head = parts.first()
            headRest = parts.drop(1).joinToString(" ")
        } else if (copula || objects.isNotEmpty() || prepositionPhrases.isNotEmpty() || preverbs.isNotEmpty()) {
            // copula: the first "object" chunk is really the complement
            val complement = objects.firstOrNull()
            if (complement != null) {
                objects.removeAt(0)
                val complementTokiPona = np(complement)
                head = complementTokiPona.substringBefore(' ')
                headRest = complementTokiPona.substringAfter(' ', "")
            } else if (prepositionPhrases.isNotEmpty()) {
                val (preposition, nounPhraseItems) = prepositionPhrases.removeAt(0)
                head = preposition
                headRest = np(nounPhraseItems)
            } else {
                head = "lon"; headRest = ""
            }
        } else {
            // no verb at all: a bare noun phrase ("my beautiful wife")
            val nounPhrase = np(input.filter { it.kind in nounPhraseKinds })
            return prefix(times, vocative) + nounPhrase.ifEmpty { input.joinToString(" ") { it.tokiPona }.trim() }
        }

        // wh-questions placed where toki pona wants them
        var questionPrefix = ""
        when (questionWordItem?.english) {
            "what", "which" -> {
                if (verbItem != null && objects.isEmpty()) objects += mutableListOf(Item("what", "seme", K.NOUN))
            }
            "who" -> {
                if (verbItem != null && objects.isEmpty()) objects += mutableListOf(Item("who", "jan seme", K.NOUN))
            }
            "where" -> if (!(head == "lon" && headRest.isEmpty())) prepositionPhrases += "lon" to mutableListOf(Item("where", "seme", K.NOUN))
            "why" -> questionPrefix = "tan seme la "
            "when" -> questionPrefix = "tenpo seme la "
            "how" -> prepositionPhrases += "kepeken" to mutableListOf(Item("how", "nasin seme", K.NOUN))
        }

        var headRest2 = headRest
        if (questionWordItem?.english == "where" && head == "lon" && headRest.isEmpty()) headRest2 = "seme"

        // motion verbs take their destination directly: "go home" -> "tawa tomo", not "tawa e tomo"
        var motionTarget = ""
        if (head == "tawa" && headRest.isEmpty()) {
            if (objects.isNotEmpty()) { motionTarget = np(objects.removeAt(0)) }
            else if (prepositionPhrases.firstOrNull()?.first == "tawa") { motionTarget = np(prepositionPhrases.removeAt(0).second) }
        } else if (head == "kama" && headRest.isEmpty() && objects.isNotEmpty()) {
            motionTarget = "tawa " + np(objects.removeAt(0))
        }

        // assemble predicate: preverbs, head (ala / X ala X), rest of head, adverbs, objects, prepositions
        val chain = preverbs + head
        val first = chain.first()
        // copula complements negate at the end: "ona li pilin pona ala", not "pilin ala pona"
        val negateWhole = verbItem == null && preverbs.isEmpty() && headRest2.isNotBlank() && !yesNo
        predicate.append(first)
        if (yesNo) predicate.append(" ala $first") else if (negated && !negateWhole) predicate.append(" ala")
        if (chain.size > 1) predicate.append(" " + chain.drop(1).joinToString(" "))
        if (headRest2.isNotBlank()) predicate.append(" $headRest2")
        if (negateWhole && negated) predicate.append(" ala")
        if (motionTarget.isNotBlank()) predicate.append(" $motionTarget")
        if (advs.isNotEmpty()) predicate.append(" " + advs.joinToString(" "))
        for (objectItems in objects) if (objectItems.isNotEmpty()) {
            val objectText = if (objectItems.size == 1 && objectItems[0].tokiPona == "seme") "seme" else np(objectItems)
            // a verb that ends in a preposition ("toki tawa" = talk to) takes its object directly: no "e"
            val endsInPreposition = predicate.split(' ').lastOrNull() in Lexicon.PREPOSITIONS && advs.isEmpty()
            predicate.append(if (endsInPreposition) " $objectText" else " e $objectText")
        }
        for ((preposition, nounPhraseItems) in prepositionPhrases) predicate.append(" $preposition ${np(nounPhraseItems)}")

        // "what is this?" -> "ni li seme?", "who are you?" -> "sina jan seme?"
        if (verbItem == null && questionWordItem != null && questionWordItem.english in setOf("what", "who", "which") && copula) {
            val questionWord = if (questionWordItem.english == "who") "jan seme" else "seme"
            val subject = subjectTokiPona.ifEmpty { np(objects.flatten()) }
            return prefix(times, vocative) + questionPrefix + "${liJoin(subject.ifEmpty { "ni" })} $questionWord"
        }

        val body = when {
            imperative && letUs -> "mi mute o $predicate"
            imperative -> "o $predicate"
            subjectTokiPona.isEmpty() -> predicate.toString()
            else -> "${liJoin(subjectTokiPona)} $predicate"
        }
        return prefix(times, vocative) + questionPrefix + body
    }

    /** How to address [item]: a name gets "jan", a pet name is used as is. */
    internal fun voc(item: Item): String = if (item.kind == K.NAME) "jan ${item.tokiPona}" else item.tokiPona

    /** The opening of a clause: "NAME o," then each time phrase with "la". */
    internal fun prefix(times: List<String>, vocative: String?): String {
        val builder = StringBuilder()
        if (vocative != null) builder.append("$vocative o, ")
        for (time in times) builder.append("$time la ")
        return builder.toString()
    }

    /** "mi" and "sina" alone take no "li"; every other subject does. */
    internal fun liJoin(subject: String): String = if (subject == "mi" || subject == "sina") subject else "$subject li"

    // ------------------------------------------------------------------ noun phrases

    /** A toki pona noun phrase: the head, then modifiers, possessives last, and "pi" before a multi-word modifier. */
    internal fun np(items: List<Item>): String {
        val clean = items.filter { it.kind !in setOf(K.DROP, K.COMMA, K.NEG, K.AUX, K.COP) }
        if (clean.isEmpty()) return ""

        // coordination
        val andIndex = clean.indexOfFirst { it.kind == K.AND }
        if (andIndex > 0) return np(clean.subList(0, andIndex)) + " en " + np(clean.subList(andIndex + 1, clean.size))
        val orIndex = clean.indexOfFirst { it.kind == K.OR }
        if (orIndex > 0) return np(clean.subList(0, orIndex)) + " anu " + np(clean.subList(orIndex + 1, clean.size))

        // "X of Y" -> "X pi Y"
        val ofIndex = clean.indexOfFirst { it.kind == K.OF }
        if (ofIndex > 0) {
            val headTokiPona = np(clean.subList(0, ofIndex))
            val modifierText = np(clean.subList(ofIndex + 1, clean.size))
            if (modifierText.isEmpty()) return headTokiPona
            // "a lot of food" -> "moku mute"
            if (clean.subList(0, ofIndex).all { it.kind == K.ADJ }) return "$modifierText $headTokiPona"
            return if (' ' in modifierText) "$headTokiPona pi $modifierText" else "$headTokiPona $modifierText"
        }

        // "Sarah 's car" -> "tomo tawa pi jan Sala"
        val possessiveIndex = clean.indexOfFirst { it.kind == K.POSS && it.english == "'s" }
        if (possessiveIndex > 0) {
            val owner = np(clean.subList(0, possessiveIndex))
            val owned = np(clean.subList(possessiveIndex + 1, clean.size))
            if (owned.isEmpty()) return owner
            return if (' ' in owner) "$owned pi $owner" else "$owned $owner"
        }

        val possessives = clean.filter { it.kind == K.POSS }.map { it.tokiPona }
        val numbers = clean.filter { it.kind == K.NUM }.map { it.tokiPona }
        val names = clean.filter { it.kind == K.NAME }
        val contentWords = clean.filter { it.kind in setOf(K.NOUN, K.PRON, K.UNKNOWN, K.VOC) }
        val adjectives = clean.filter { it.kind == K.ADJ || it.kind == K.INTENS }.map { it.tokiPona }

        if (contentWords.isEmpty() && names.isNotEmpty()) {
            val name = names.joinToString(" ") { it.tokiPona }
            val headNoun = if (names.first().english.lowercase() in placeHints) "ma" else "jan"
            return listOf("$headNoun $name").plus(adjectives).joinToString(" ")
        }
        if (contentWords.isEmpty()) {
            // only adjectives: "happy", "very good"
            return (adjectives + numbers + possessives).joinToString(" ")
        }

        // English puts the head noun last: "coffee cup" -> head "cup", modifier "coffee"
        val headItem = contentWords.last()
        val nounModifiers = contentWords.dropLast(1).map { it.tokiPona }
        val head = headItem.tokiPona

        val single = mutableListOf<String>()
        val multi = mutableListOf<String>()
        for (modifier in (nounModifiers + adjectives).reversed()) if (' ' in modifier && modifier != "nanpa wan" && modifier != "nanpa tu") multi += modifier else single += modifier
        // "good friend": "friend" is already "jan pona", so "good" adds nothing (not "jan pona pona").
        // Only for a two-word head of different words, so "luka luka" (ten) and "sitelen sitelen" are kept.
        val headWords = head.split(' ')
        if (headWords.size == 2 && headWords[0] != headWords[1]) single.removeAll { it == headWords[1] }
        val parts = mutableListOf(head)
        parts += single
        parts += numbers
        if (names.isNotEmpty()) parts += names.joinToString(" ") { it.tokiPona }
        parts += possessives.map { if (' ' in it && multi.isEmpty()) it else it }
        for (modifier in multi) parts += "pi $modifier"
        return parts.joinToString(" ").replace(WHITESPACE_RE, " ").trim()
    }
}
