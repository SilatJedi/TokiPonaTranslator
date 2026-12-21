package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishVocabulary.adjectives
import com.madsonnoir.tokipona.core.EnglishVocabulary.aux
import com.madsonnoir.tokipona.core.EnglishVocabulary.copulas
import com.madsonnoir.tokipona.core.EnglishVocabulary.dropWords
import com.madsonnoir.tokipona.core.EnglishVocabulary.feelingAdjectives
import com.madsonnoir.tokipona.core.EnglishVocabulary.greetings
import com.madsonnoir.tokipona.core.EnglishVocabulary.modals
import com.madsonnoir.tokipona.core.EnglishVocabulary.nouns
import com.madsonnoir.tokipona.core.EnglishVocabulary.number
import com.madsonnoir.tokipona.core.EnglishVocabulary.numberWords
import com.madsonnoir.tokipona.core.EnglishVocabulary.phrases
import com.madsonnoir.tokipona.core.EnglishVocabulary.possessives
import com.madsonnoir.tokipona.core.EnglishVocabulary.preps
import com.madsonnoir.tokipona.core.EnglishVocabulary.pronouns
import com.madsonnoir.tokipona.core.EnglishVocabulary.sentenceIdioms
import com.madsonnoir.tokipona.core.EnglishVocabulary.stems
import com.madsonnoir.tokipona.core.EnglishVocabulary.timeWords
import com.madsonnoir.tokipona.core.EnglishVocabulary.verbs
import com.madsonnoir.tokipona.core.EnglishVocabulary.vocatives
import com.madsonnoir.tokipona.core.EnglishVocabulary.wh

/** Stage 3 of [EnglishToTokiPona]: tags each English word with its part of speech and toki pona word; makes names. */
internal class EnglishTagger(private val customNames: Map<String, String>) {
    /**
     * The toki pona way to address someone named by [s] ("honey" -> "jan olin", "Sarah" -> "jan Sala"), or null if [s] isn't a pet name or a name.
     */
    internal fun vocativeOf(s: String): String? {
        val w = s.lowercase().removePrefix("my ").trim()
        if (w in vocatives) return "jan olin"
        // a capitalized single word is a name, unless it's an ordinary word ("Hi", "Thanks", "You")
        val isKnownWord = w in greetings || w in sentenceIdioms || w in pronouns || lookupContent(w) != null ||
            w in wh || w in timeWords || w in dropWords
        if (s.split(" ").size == 1 && s.first().isUpperCase() && !isKnownWord) return "jan ${tokiponize(s)}"
        return null
    }

    /** Tags every word of the normalized sentence [s]; words it can't place are added to [unknown]. */
    internal fun tag(s: String, unknown: MutableList<String>): List<Item> {
        val rawTokens = TOKEN_RE.findAll(s).map { it.value }.toList()
        val items = mutableListOf<Item>()
        var i = 0
        while (i < rawTokens.size) {
            val t = rawTokens[i]
            // multi-word phrases, longest first
            var matched = false
            for (len in 3 downTo 2) {
                if (i + len > rawTokens.size) continue
                val p = rawTokens.subList(i, i + len).joinToString(" ").lowercase()
                if (p == "going to" && !nextIsVerb(rawTokens.getOrNull(i + 2))) continue
                val hit = phrases.firstOrNull { it.first == p }?.second
                    ?: feelingAdjectives[p]?.let { Item(p, it, K.ADJ) }
                if (hit != null) { items += hit; i += len; matched = true; break }
            }
            if (matched) continue
            items += tagWord(t, i == 0, items.lastOrNull(), unknown, rawTokens.getOrNull(i + 1))
            i++
        }
        return items
    }

    /**
     * Tags one word, using its neighbours ([prev], and the raw [next] token) and position to tell apart words like
     * "her" and "like", or a name from a rare noun at the start of a sentence.
     */
    internal fun tagWord(t: String, sentenceStart: Boolean, prev: Item?, unknown: MutableList<String>, next: String? = null): Item {
        if (t == ",") return Item(t, "", K.COMMA)
        if (t == "'s") return Item(t, "", K.POSS) // resolved later
        val w = t.lowercase()

        customNames[w]?.let { return Item(t, it, K.NAME) }
        if (t.all { it.isDigit() }) return Item(t, number(t.toInt()), K.NUM)
        numberWords[w]?.let { return Item(t, number(it), K.NUM) }

        when (w) {
            "not", "no", "never" -> return Item(w, "ala", K.NEG)
            "and" -> return Item(w, "en", K.AND)
            "or" -> return Item(w, "anu", K.OR)
            "but", "however" -> return Item(w, "taso", K.BUT)
            "of" -> return Item(w, "pi", K.OF)
            "like", "likes", "liked" -> return if (prev == null || prev.k in setOf(K.PRON, K.NAME, K.NOUN, K.NEG, K.AUX, K.MODAL, K.TIME, K.ADV, K.PREVERB))
                Item(w, "pona tawa", K.LIKE) else Item(w, "sama", K.PREP)
            "very", "really", "so", "too" -> if (prev?.k == K.ADJ || prev?.k == K.VERB) return Item(w, if (w == "too") "kin" else "mute", K.INTENS)
        }
        if (w in vocatives && (sentenceStart || prev?.k == K.COMMA)) return Item(t, "jan olin", K.VOC)
        if (w in dropWords) return Item(w, "", K.DROP)
        if (w in copulas) return Item(w, "", K.COP)
        if (w in aux) return Item(w, "", K.AUX)
        modals[w]?.let { return Item(w, it, K.MODAL) }
        wh[w]?.let { return Item(w, it, K.WH) }
        timeWords[w]?.let { return Item(w, it, K.TIME) }
        possessives[w]?.let {
            // "her" is a possessive before a noun/adjective, an object pronoun otherwise (resolved later)
            return Item(w, it, K.POSS)
        }
        pronouns[w]?.let { return Item(w, it, K.PRON) }
        preps[w]?.let { return if (it.isEmpty()) Item(w, "", K.DROP) else Item(w, it, K.PREP) }

        // Capitalized non-initial word, or an unknown capitalized initial word -> name
        val looksLikeName = t.first().isUpperCase() && w != "i"
        if (looksLikeName && !sentenceStart && lookupContent(w) == null) {
            return Item(t, tokiponize(t), K.NAME)
        }

        // A capitalized first word that only the big frequency list knows, followed straight away by a verb
        // ("Mark is...", "Mark loves..."), is far more likely a name than a rare noun: jan Ma, not "sitelen".
        if (looksLikeName && sentenceStart && startsClause(next) &&
            lookupCurated(w) == null && stems(w).none { lookupCurated(it) != null }
        ) {
            return Item(t, tokiponize(t), K.NAME)
        }

        lookupContent(w)?.let { return it }
        for (stem in stems(w)) lookupContent(stem)?.let { return it.copy(en = w) }

        if (looksLikeName) return Item(t, tokiponize(t), K.NAME)
        if (w !in unknown) unknown += w
        return Item(w, "[$w]", K.UNKNOWN)
    }

    /** Whether [t] begins a predicate: a copula ("is"), an auxiliary or modal ("has", "will"), or a verb. */
    private fun startsClause(t: String?): Boolean {
        val w = t?.lowercase() ?: return false
        return w in copulas || w in aux || modals.containsKey(w) || nextIsVerb(w)
    }

    /** Whether [t] is (a form of) a known verb. */
    internal fun nextIsVerb(t: String?): Boolean {
        val w = t?.lowercase() ?: return false
        return verbs.containsKey(w) || stems(w).any { verbs.containsKey(it) }
    }

    /**
     * The tag for a content word: a feeling, verb, noun or adjective, in that order of preference; null if unknown.
     */
    internal fun lookupContent(w: String): Item? {
        lookupCurated(w)?.let { return it }
        // last resort: the tokipona.org frequency lists ("bank" -> "tomo mani", "pizza" -> "mulapisu")
        TokiPonaOrg.ENGLISH[w]?.let { return Item(w, it, K.NOUN) }
        return null
    }

    /** [lookupContent] without the frequency-list fallback: only the app's own word tables and toki pona words. */
    internal fun lookupCurated(w: String): Item? {
        feelingAdjectives[w]?.let { return Item(w, it, K.ADJ) }
        verbs[w]?.let { return Item(w, it, K.VERB) }
        nouns[w]?.let { return Item(w, it, K.NOUN) }
        adjectives[w]?.let { return if (it.isEmpty()) Item(w, "", K.DROP) else Item(w, it, K.ADJ) }
        if (w in Lexicon.CORE && w !in Lexicon.PARTICLES) return Item(w, w, K.NOUN) // already toki pona
        return null
    }

    /** Turns an English name into a toki pona-shaped name: "Sarah" -> "Sala", "James" -> "Jemesi"-ish. */
    internal fun tokiponize(name: String): String {
        customNames[name.lowercase()]?.let { return it }
        var s = name.lowercase().filter { it.isLetter() }
        val digraphs = listOf(
            "th" to "t", "ph" to "p", "sh" to "s", "ch" to "s", "ck" to "k", "qu" to "kw", "ee" to "i",
            "ea" to "i", "oo" to "u", "ou" to "u", "ay" to "e", "ey" to "e", "ai" to "e", "ie" to "i",
            "ce" to "se", "ci" to "si", "ge" to "je", "gi" to "ji",
        )
        for ((a, b) in digraphs) s = s.replace(a, b)
        val sb = StringBuilder()
        for ((idx, c) in s.withIndex()) {
            val next = s.getOrNull(idx + 1)
            sb.append(
                when (c) {
                    'b' -> 'p'; 'd' -> 't'; 'g' -> 'k'; 'c' -> 'k'; 'f' -> 'p'; 'v' -> 'w'; 'r' -> 'l'
                    'z' -> 's'; 'q' -> 'k'; 'x' -> 's'; 'h' -> ' '
                    'y' -> if (next == null || next !in "aeiou") 'i' else 'j'
                    else -> c
                }
            )
        }
        s = sb.toString().replace(" ", "")
        // collapse doubled letters
        s = s.fold(StringBuilder()) { acc, c -> if (acc.isNotEmpty() && acc.last() == c) acc else acc.append(c) }.toString()

        val vowels = "aeiou"
        val out = StringBuilder()
        for ((idx, c) in s.withIndex()) {
            val next = s.getOrNull(idx + 1)
            if (c in vowels) {
                // two vowels in a row: toki pona wants a consonant between them, drop the second
                if (out.isNotEmpty() && out.last() in vowels && idx > 0) continue
                out.append(c)
            } else {
                val coda = next == null || next !in vowels
                when {
                    coda && (c == 'n' || c == 'm') && out.isNotEmpty() && out.last() in vowels -> out.append('n')
                    coda -> { /* consonant cluster or final consonant: drop it */ }
                    else -> out.append(c)
                }
            }
        }
        var r = out.toString()
            .replace("ti", "si").replace("ji", "si").replace("wo", "o").replace("wu", "u")
            .replace("nn", "n").replace("nm", "m")
        if (r.isEmpty()) r = "a"
        return r.replaceFirstChar { it.uppercaseChar() }
    }

    // ------------------------------------------------------------------ clause level
}
