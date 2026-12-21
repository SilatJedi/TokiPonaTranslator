package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishVocabulary.placeHints

/** Stage 4 of [EnglishToTokiPona]: builds toki pona clauses and noun phrases from tagged words. */
internal object ClauseBuilder {
    /**
     * Builds one toki pona clause from tagged words: vocative and time words first, then subject, li, verb, e objects and prepositions. [question] turns it into "X ala X" or a seme question.
     */
    internal fun clause(input: List<Item>, question: Boolean): String {
        var items = input.filter { it.k != K.DROP }.toMutableList()

        // vocative: "Honey, ..." / "Sarah, ..." / "..., babe"
        var vocative: String? = null
        if (items.size >= 2 && items[0].k in setOf(K.VOC, K.NAME) && items[1].k == K.COMMA) {
            vocative = voc(items[0]); items = items.drop(2).toMutableList()
        } else if (items.size >= 2 && items.last().k in setOf(K.VOC, K.NAME) && items[items.size - 2].k == K.COMMA) {
            vocative = voc(items.last()); items = items.dropLast(2).toMutableList()
        }
        items = items.filter { it.k != K.COMMA }.toMutableList()
        if (items.isNotEmpty() && items[0].k == K.VOC && items.size == 1) return "${voc(items[0])} o"

        // time words go to the front as "X la"
        val times = items.filter { it.k == K.TIME }.map { it.tp }
        items = items.filter { it.k != K.TIME }.toMutableList()

        // fix "her": possessive only when followed by a noun/adjective
        items = items.mapIndexed { idx, it ->
            if (it.k == K.POSS && it.en == "her") {
                val n = items.getOrNull(idx + 1)
                if (n == null || n.k !in setOf(K.NOUN, K.ADJ, K.NAME, K.UNKNOWN, K.NUM)) Item("her", "ona", K.PRON) else it
            } else it
        }.toMutableList()

        // leading wh-word
        var whItem: Item? = null
        if (items.isNotEmpty() && items[0].k == K.WH) { whItem = items.removeAt(0) }

        // yes/no inversion: "Are you ...", "Do you ...", "Can you ..."
        var yesNo = false
        var copula = false
        var modal: String? = null
        if (items.isNotEmpty() && items[0].k in setOf(K.COP, K.AUX, K.MODAL) && (question || whItem != null)) {
            yesNo = whItem == null
            val first = items.removeAt(0)
            if (first.k == K.COP) copula = true
            if (first.k == K.MODAL) modal = first.tp
        }

        // imperative: starts with a verb (or "let us")
        val letUs = input.any { it.en == "let us" }
        val imperative = letUs || (!question && whItem == null && items.isNotEmpty() &&
            (items[0].k == K.VERB || items[0].k == K.PREVERB || (items[0].k == K.AUX && items.getOrNull(1)?.k == K.NEG)))
        if (items.isNotEmpty() && items[0].k == K.AUX && imperative) items.removeAt(0) // "don't ..."

        // subject
        var idx = 0
        val subjItems = mutableListOf<Item>()
        val npKinds = setOf(K.PRON, K.NOUN, K.ADJ, K.POSS, K.NAME, K.NUM, K.UNKNOWN, K.OF, K.AND, K.OR, K.VOC)
        if (!imperative) {
            // "who loves you": wh-word is the subject
            if (whItem?.en == "who" && items.firstOrNull()?.k in setOf(K.VERB, K.LIKE, K.PREVERB, K.MODAL)) {
                subjItems += Item("who", "jan seme", K.NOUN); whItem = null
            } else if (whItem?.en == "what" && items.firstOrNull()?.k in setOf(K.VERB)) {
                subjItems += Item("what", "seme", K.NOUN); whItem = null
            } else {
                while (idx < items.size && items[idx].k in npKinds) {
                    // stop an "adjective" run that is really the complement: "you are happy" handled by COP split
                    subjItems += items[idx]; idx++
                }
            }
        }
        val rest = items.drop(idx).toMutableList()

        // inverted question: "are you happy" -> subject already consumed, copula flag set
        // statement copula: "I am happy"
        var negated = false
        val preverbs = mutableListOf<String>()
        if (modal != null) preverbs += modal
        loop@ while (rest.isNotEmpty()) {
            when (rest[0].k) {
                K.COP -> { copula = true; rest.removeAt(0) }
                K.AUX -> rest.removeAt(0)
                K.NEG -> { negated = true; rest.removeAt(0) }
                K.MODAL -> { preverbs += rest[0].tp; rest.removeAt(0) }
                K.PREVERB -> { preverbs += rest[0].tp; rest.removeAt(0) }
                K.ADV -> break@loop
                else -> break@loop
            }
        }
        // "keep going", "stop eating": verb used as preverb before another verb
        if (rest.size >= 2 && rest[0].k == K.VERB && rest[1].k == K.VERB && rest[0].tp in setOf("awen", "pini", "open", "lukin", "wile")) {
            preverbs += rest.removeAt(0).tp
        }

        val subjTp = if (subjItems.isEmpty()) "" else np(subjItems)

        // "I like X" -> "X li pona tawa mi"
        if (rest.firstOrNull()?.k == K.LIKE) {
            rest.removeAt(0)
            val objTp = if (rest.isEmpty()) (if (whItem?.en == "what") "seme" else "ni") else np(rest.filter { it.k in npKinds })
            val pred = (if (negated) "pona ala tawa" else if (yesNo) "pona ala pona tawa" else "pona tawa")
            val who = subjTp.ifEmpty { "sina" }
            return prefix(times, vocative) + "${liJoin(objTp)} $pred $who"
        }

        val predicate = StringBuilder()
        val verbItem = rest.firstOrNull()?.takeIf { it.k == K.VERB }
        if (verbItem != null) rest.removeAt(0)

        // split remaining into: adverbs, objects, prepositional phrases
        val objects = mutableListOf<MutableList<Item>>()
        val prepPhrases = mutableListOf<Pair<String, MutableList<Item>>>()
        val advs = mutableListOf<String>()
        var curObj: MutableList<Item>? = null
        var curPrep: MutableList<Item>? = null
        for (it in rest) {
            when (it.k) {
                K.PREP -> { val n = mutableListOf<Item>(); curPrep = n; prepPhrases += it.tp to n; curObj = null }
                K.INTENS, K.ADV -> advs += it.tp
                K.NEG -> negated = true
                K.AUX, K.COP -> {}
                K.AND -> {
                    if (curPrep != null) curPrep.add(it) else curObj = null
                }
                K.WH -> {
                    if (curPrep != null) curPrep.add(Item(it.en, "seme", K.NOUN))
                    else { curObj = mutableListOf(Item(it.en, it.tp, K.NOUN)); objects += curObj }
                }
                K.VERB -> { // second verb ("I want to go eat"): treat as part of the verb chain
                    if (curPrep != null) curPrep.add(Item(it.en, it.tp, K.NOUN))
                    else { curObj = mutableListOf(Item(it.en, it.tp, K.NOUN)); objects += curObj }
                }
                else -> {
                    if (curPrep != null) curPrep.add(it)
                    else {
                        var target = curObj
                        if (target == null) { target = mutableListOf(); objects += target; curObj = target }
                        target.add(it)
                    }
                }
            }
        }

        val head: String
        val headRest: String
        if (verbItem != null) {
            val parts = verbItem.tp.split(" ")
            head = parts.first()
            headRest = parts.drop(1).joinToString(" ")
        } else if (copula || objects.isNotEmpty() || prepPhrases.isNotEmpty() || preverbs.isNotEmpty()) {
            // copula: the first "object" chunk is really the complement
            val complement = objects.firstOrNull()
            if (complement != null) {
                objects.removeAt(0)
                val compTp = np(complement)
                head = compTp.substringBefore(' ')
                headRest = compTp.substringAfter(' ', "")
            } else if (prepPhrases.isNotEmpty()) {
                val (p, np0) = prepPhrases.removeAt(0)
                head = p
                headRest = np(np0)
            } else {
                head = "lon"; headRest = ""
            }
        } else {
            // no verb at all: a bare noun phrase ("my beautiful wife")
            val np0 = np(input.filter { it.k in npKinds })
            return prefix(times, vocative) + np0.ifEmpty { input.joinToString(" ") { it.tp }.trim() }
        }

        // wh-questions placed where toki pona wants them
        var whPrefix = ""
        when (whItem?.en) {
            "what", "which" -> {
                if (verbItem != null && objects.isEmpty()) objects += mutableListOf(Item("what", "seme", K.NOUN))
            }
            "who" -> {
                if (verbItem != null && objects.isEmpty()) objects += mutableListOf(Item("who", "jan seme", K.NOUN))
            }
            "where" -> if (!(head == "lon" && headRest.isEmpty())) prepPhrases += "lon" to mutableListOf(Item("where", "seme", K.NOUN))
            "why" -> whPrefix = "tan seme la "
            "when" -> whPrefix = "tenpo seme la "
            "how" -> prepPhrases += "kepeken" to mutableListOf(Item("how", "nasin seme", K.NOUN))
        }

        var headRest2 = headRest
        if (whItem?.en == "where" && head == "lon" && headRest.isEmpty()) headRest2 = "seme"

        // motion verbs take their destination directly: "go home" -> "tawa tomo", not "tawa e tomo"
        var motionTarget = ""
        if (head == "tawa" && headRest.isEmpty()) {
            if (objects.isNotEmpty()) { motionTarget = np(objects.removeAt(0)) }
            else if (prepPhrases.firstOrNull()?.first == "tawa") { motionTarget = np(prepPhrases.removeAt(0).second) }
        } else if (head == "kama" && headRest.isEmpty() && objects.isNotEmpty()) {
            motionTarget = "tawa " + np(objects.removeAt(0))
        }

        // assemble predicate: preverbs, head (ala / X ala X), rest of head, adverbs, objects, preps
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
        for (o in objects) if (o.isNotEmpty()) {
            val oTp = if (o.size == 1 && o[0].tp == "seme") "seme" else np(o)
            // a verb that ends in a preposition ("toki tawa" = talk to) takes its object directly: no "e"
            val endsInPrep = predicate.split(' ').lastOrNull() in Lexicon.PREPOSITIONS && advs.isEmpty()
            predicate.append(if (endsInPrep) " $oTp" else " e $oTp")
        }
        for ((p, np0) in prepPhrases) predicate.append(" $p ${np(np0)}")

        // "what is this?" -> "ni li seme?", "who are you?" -> "sina jan seme?"
        if (verbItem == null && whItem != null && whItem.en in setOf("what", "who", "which") && copula) {
            val q = if (whItem.en == "who") "jan seme" else "seme"
            val subj = if (subjTp.isEmpty()) np(objects.flatten()) else subjTp
            return prefix(times, vocative) + whPrefix + "${liJoin(subj.ifEmpty { "ni" })} $q"
        }

        val body = when {
            imperative && letUs -> "mi mute o $predicate"
            imperative -> "o $predicate"
            subjTp.isEmpty() -> predicate.toString()
            else -> "${liJoin(subjTp)} $predicate"
        }
        return prefix(times, vocative) + whPrefix + body
    }

    /** How to address [item]: a name gets "jan", a pet name is used as is. */
    internal fun voc(item: Item): String = if (item.k == K.NAME) "jan ${item.tp}" else item.tp

    /** The opening of a clause: "NAME o," then each time phrase with "la". */
    internal fun prefix(times: List<String>, vocative: String?): String {
        val sb = StringBuilder()
        if (vocative != null) sb.append("$vocative o, ")
        for (t in times) sb.append("$t la ")
        return sb.toString()
    }

    /** "mi" and "sina" alone take no "li"; every other subject does. */
    internal fun liJoin(subj: String): String = if (subj == "mi" || subj == "sina") subj else "$subj li"

    // ------------------------------------------------------------------ noun phrases

    /** A toki pona noun phrase: the head, then modifiers, possessives last, and "pi" before a multi-word modifier. */
    internal fun np(items: List<Item>): String {
        val clean = items.filter { it.k !in setOf(K.DROP, K.COMMA, K.NEG, K.AUX, K.COP) }
        if (clean.isEmpty()) return ""

        // coordination
        val andIdx = clean.indexOfFirst { it.k == K.AND }
        if (andIdx > 0) return np(clean.subList(0, andIdx)) + " en " + np(clean.subList(andIdx + 1, clean.size))
        val orIdx = clean.indexOfFirst { it.k == K.OR }
        if (orIdx > 0) return np(clean.subList(0, orIdx)) + " anu " + np(clean.subList(orIdx + 1, clean.size))

        // "X of Y" -> "X pi Y"
        val ofIdx = clean.indexOfFirst { it.k == K.OF }
        if (ofIdx > 0) {
            val headTp = np(clean.subList(0, ofIdx))
            val modTp = np(clean.subList(ofIdx + 1, clean.size))
            if (modTp.isEmpty()) return headTp
            // "a lot of food" -> "moku mute"
            if (clean.subList(0, ofIdx).all { it.k == K.ADJ }) return "$modTp $headTp"
            return if (' ' in modTp) "$headTp pi $modTp" else "$headTp $modTp"
        }

        // "Sarah 's car" -> "tomo tawa pi jan Sala"
        val possIdx = clean.indexOfFirst { it.k == K.POSS && it.en == "'s" }
        if (possIdx > 0) {
            val owner = np(clean.subList(0, possIdx))
            val owned = np(clean.subList(possIdx + 1, clean.size))
            if (owned.isEmpty()) return owner
            return if (' ' in owner) "$owned pi $owner" else "$owned $owner"
        }

        val poss = clean.filter { it.k == K.POSS }.map { it.tp }
        val nums = clean.filter { it.k == K.NUM }.map { it.tp }
        val names = clean.filter { it.k == K.NAME }
        val contentWords = clean.filter { it.k in setOf(K.NOUN, K.PRON, K.UNKNOWN, K.VOC) }
        val adjs = clean.filter { it.k == K.ADJ || it.k == K.INTENS }.map { it.tp }

        if (contentWords.isEmpty() && names.isNotEmpty()) {
            val name = names.joinToString(" ") { it.tp }
            val headNoun = if (names.first().en.lowercase() in placeHints) "ma" else "jan"
            return listOf("$headNoun $name").plus(adjs).joinToString(" ")
        }
        if (contentWords.isEmpty()) {
            // only adjectives: "happy", "very good"
            return (adjs + nums + poss).joinToString(" ")
        }

        // English puts the head noun last: "coffee cup" -> head "cup", modifier "coffee"
        val headItem = contentWords.last()
        val nounMods = contentWords.dropLast(1).map { it.tp }
        val head = headItem.tp

        val single = mutableListOf<String>()
        val multi = mutableListOf<String>()
        for (m in (nounMods + adjs).reversed()) if (' ' in m && m != "nanpa wan" && m != "nanpa tu") multi += m else single += m
        // "good friend": "friend" is already "jan pona", so "good" adds nothing (not "jan pona pona").
        // Only for a two-word head of different words, so "luka luka" (ten) and "sitelen sitelen" are kept.
        val headWords = head.split(' ')
        if (headWords.size == 2 && headWords[0] != headWords[1]) single.removeAll { it == headWords[1] }
        val parts = mutableListOf(head)
        parts += single
        parts += nums
        if (names.isNotEmpty()) parts += names.joinToString(" ") { it.tp }
        parts += poss.map { if (' ' in it && multi.isEmpty()) it else it }
        for (m in multi) parts += "pi $m"
        return parts.joinToString(" ").replace(WHITESPACE_RE, " ").trim()
    }
}
