package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishVocabulary.adjectives
import com.madsonnoir.tokipona.core.EnglishVocabulary.auxiliaries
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
import com.madsonnoir.tokipona.core.EnglishVocabulary.prepositions
import com.madsonnoir.tokipona.core.EnglishVocabulary.pronouns
import com.madsonnoir.tokipona.core.EnglishVocabulary.sentenceIdioms
import com.madsonnoir.tokipona.core.EnglishVocabulary.stems
import com.madsonnoir.tokipona.core.EnglishVocabulary.timeWords
import com.madsonnoir.tokipona.core.EnglishVocabulary.verbs
import com.madsonnoir.tokipona.core.EnglishVocabulary.vocatives
import com.madsonnoir.tokipona.core.EnglishVocabulary.questionWords

/** Stage 3 of [EnglishToTokiPona]: tags each English word with its part of speech and toki pona word; makes names. */
internal class EnglishTagger(private val customNames: Map<String, String>) {
    /**
     * The toki pona way to address someone named by [text] ("honey" -> "jan olin", "Sarah" -> "jan Sala"), or null if [text] isn't a pet name or a name.
     */
    internal fun vocativeOf(text: String): String? {
        val word = text.lowercase().removePrefix("my ").trim()
        if (word in vocatives) return "jan olin"
        // a capitalized single word is a name, unless it's an ordinary word ("Hi", "Thanks", "You")
        val isKnownWord = word in greetings || word in sentenceIdioms || word in pronouns || lookupContent(word) != null ||
            word in questionWords || word in timeWords || word in dropWords
        if (text.split(" ").size == 1 && text.first().isUpperCase() && !isKnownWord) return "jan ${tokiponize(text)}"
        return null
    }

    /** Tags every word of the normalized sentence [sentence]; words it can't place are added to [unknown]. */
    internal fun tag(sentence: String, unknown: MutableList<String>): List<Item> {
        val rawTokens = TOKEN_RE.findAll(sentence).map { it.value }.toList()
        val items = mutableListOf<Item>()
        var i = 0
        while (i < rawTokens.size) {
            val token = rawTokens[i]
            // multi-word phrases, longest first
            var matched = false
            for (length in 3 downTo 2) {
                if (i + length > rawTokens.size) continue
                val phrase = rawTokens.subList(i, i + length).joinToString(" ").lowercase()
                if (phrase == "going to" && !nextIsVerb(rawTokens.getOrNull(i + 2))) continue
                val hit = phrases.firstOrNull { it.first == phrase }?.second
                    ?: feelingAdjectives[phrase]?.let { Item(phrase, it, K.ADJ) }
                if (hit != null) { items += hit; i += length; matched = true; break }
            }
            if (matched) continue
            items += tagWord(token, i == 0, items.lastOrNull(), unknown, rawTokens.getOrNull(i + 1))
            i++
        }
        return items
    }

    /**
     * Tags one word, using its neighbors ([previous], and the raw [next] token) and position to tell apart words like
     * "her" and "like", or a name from a rare noun at the start of a sentence.
     */
    internal fun tagWord(token: String, sentenceStart: Boolean, previous: Item?, unknown: MutableList<String>, next: String? = null): Item {
        if (token == ",") return Item(token, "", K.COMMA)
        if (token == "'s") return Item(token, "", K.POSS) // resolved later
        val word = token.lowercase()

        customNames[word]?.let { return Item(token, it, K.NAME) }
        if (token.all { it.isDigit() }) return Item(token, number(token.toInt()), K.NUM)
        numberWords[word]?.let { return Item(token, number(it), K.NUM) }

        when (word) {
            "not", "no", "never" -> return Item(word, "ala", K.NEG)
            "and" -> return Item(word, "en", K.AND)
            "or" -> return Item(word, "anu", K.OR)
            "but", "however" -> return Item(word, "taso", K.BUT)
            "of" -> return Item(word, "pi", K.OF)
            "like", "likes", "liked" -> return if (previous == null || previous.kind in setOf(K.PRON, K.NAME, K.NOUN, K.NEG, K.AUX, K.MODAL, K.TIME, K.ADV, K.PREVERB))
                Item(word, "pona tawa", K.LIKE) else Item(word, "sama", K.PREP)
            "very", "really", "so", "too" -> if (previous?.kind == K.ADJ || previous?.kind == K.VERB) return Item(word, if (word == "too") "kin" else "mute", K.INTENS)
        }
        if (word in vocatives && (sentenceStart || previous?.kind == K.COMMA)) return Item(token, "jan olin", K.VOC)
        if (word in dropWords) return Item(word, "", K.DROP)
        if (word in copulas) return Item(word, "", K.COP)
        if (word in auxiliaries) return Item(word, "", K.AUX)
        modals[word]?.let { return Item(word, it, K.MODAL) }
        questionWords[word]?.let { return Item(word, it, K.WH) }
        timeWords[word]?.let { return Item(word, it, K.TIME) }
        possessives[word]?.let {
            // "her" is a possessive before a noun/adjective, an object pronoun otherwise (resolved later)
            return Item(word, it, K.POSS)
        }
        pronouns[word]?.let { return Item(word, it, K.PRON) }
        prepositions[word]?.let { return if (it.isEmpty()) Item(word, "", K.DROP) else Item(word, it, K.PREP) }

        // Capitalized non-initial word, or an unknown capitalized initial word -> name
        val looksLikeName = token.first().isUpperCase() && word != "i"
        if (looksLikeName && !sentenceStart && lookupContent(word) == null) {
            return Item(token, tokiponize(token), K.NAME)
        }

        // A capitalized first word that only the big frequency list knows, followed straight away by a verb
        // ("Mark is...", "Mark loves..."), is far more likely a name than a rare noun: jan Ma, not "sitelen".
        if (looksLikeName && sentenceStart && startsClause(next) &&
            lookupCurated(word) == null && stems(word).none { lookupCurated(it) != null }
        ) {
            return Item(token, tokiponize(token), K.NAME)
        }

        lookupContent(word)?.let { return it }
        for (stem in stems(word)) lookupContent(stem)?.let { return it.copy(english = word) }

        if (looksLikeName) return Item(token, tokiponize(token), K.NAME)
        if (word !in unknown) unknown += word
        return Item(word, "[$word]", K.UNKNOWN)
    }

    /** Whether [token] begins a predicate: a copula ("is"), an auxiliary or modal ("has", "will"), or a verb. */
    private fun startsClause(token: String?): Boolean {
        val word = token?.lowercase() ?: return false
        return word in copulas || word in auxiliaries || modals.containsKey(word) || nextIsVerb(word)
    }

    /** Whether [token] is (a form of) a known verb. */
    internal fun nextIsVerb(token: String?): Boolean {
        val word = token?.lowercase() ?: return false
        return verbs.containsKey(word) || stems(word).any { verbs.containsKey(it) }
    }

    /**
     * The tag for a content word: a feeling, verb, noun or adjective, in that order of preference; null if unknown.
     */
    internal fun lookupContent(word: String): Item? {
        lookupCurated(word)?.let { return it }
        // last resort: the tokipona.org frequency lists ("bank" -> "tomo mani", "pizza" -> "mulapisu")
        TokiPonaOrg.ENGLISH[word]?.let { return Item(word, it, K.NOUN) }
        return null
    }

    /** [lookupContent] without the frequency-list fallback: only the app's own word tables and toki pona words. */
    internal fun lookupCurated(word: String): Item? {
        feelingAdjectives[word]?.let { return Item(word, it, K.ADJ) }
        verbs[word]?.let { return Item(word, it, K.VERB) }
        nouns[word]?.let { return Item(word, it, K.NOUN) }
        adjectives[word]?.let { return if (it.isEmpty()) Item(word, "", K.DROP) else Item(word, it, K.ADJ) }
        if (word in Lexicon.CORE && word !in Lexicon.PARTICLES) return Item(word, word, K.NOUN) // already toki pona
        return null
    }

    /** Turns an English name into a toki pona-shaped name: "Sarah" -> "Sala", "James" -> "Jemesi"-ish. */
    internal fun tokiponize(name: String): String {
        customNames[name.lowercase()]?.let { return it }
        var spelling = name.lowercase().filter { it.isLetter() }
        val digraphs = listOf(
            "th" to "t", "ph" to "p", "sh" to "s", "ch" to "s", "ck" to "k", "qu" to "kw", "ee" to "i",
            "ea" to "i", "oo" to "u", "ou" to "u", "ay" to "e", "ey" to "e", "ai" to "e", "ie" to "i",
            "ce" to "se", "ci" to "si", "ge" to "je", "gi" to "ji",
        )
        for ((digraph, replacement) in digraphs) spelling = spelling.replace(digraph, replacement)
        val builder = StringBuilder()
        for ((index, letter) in spelling.withIndex()) {
            val next = spelling.getOrNull(index + 1)
            builder.append(
                when (letter) {
                    'b' -> 'p'; 'd' -> 't'; 'g' -> 'k'; 'c' -> 'k'; 'f' -> 'p'; 'v' -> 'w'; 'r' -> 'l'
                    'z' -> 's'; 'q' -> 'k'; 'x' -> 's'; 'h' -> ' '
                    'y' -> if (next == null || next !in "aeiou") 'i' else 'j'
                    else -> letter
                }
            )
        }
        spelling = builder.toString().replace(" ", "")
        // collapse doubled letters
        spelling = spelling.fold(StringBuilder()) { accumulated, letter -> if (accumulated.isNotEmpty() && accumulated.last() == letter) accumulated else accumulated.append(letter) }.toString()

        val vowels = "aeiou"
        val out = StringBuilder()
        for ((index, letter) in spelling.withIndex()) {
            val next = spelling.getOrNull(index + 1)
            if (letter in vowels) {
                // two vowels in a row: toki pona wants a consonant between them, drop the second
                if (out.isNotEmpty() && out.last() in vowels && index > 0) continue
                out.append(letter)
            } else {
                val coda = next == null || next !in vowels
                when {
                    coda && (letter == 'n' || letter == 'm') && out.isNotEmpty() && out.last() in vowels -> out.append('n')
                    coda -> { /* consonant cluster or final consonant: drop it */ }
                    else -> out.append(letter)
                }
            }
        }
        var result = out.toString()
            .replace("ti", "si").replace("ji", "si").replace("wo", "o").replace("wu", "u")
            .replace("nn", "n").replace("nm", "m")
        if (result.isEmpty()) result = "a"
        return result.replaceFirstChar { it.uppercaseChar() }
    }

    // ------------------------------------------------------------------ clause level
}
