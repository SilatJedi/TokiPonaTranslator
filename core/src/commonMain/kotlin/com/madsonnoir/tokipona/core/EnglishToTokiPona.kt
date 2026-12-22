package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.ClauseBuilder.clause
import com.madsonnoir.tokipona.core.EnglishNormalizer.expandContractions
import com.madsonnoir.tokipona.core.EnglishVocabulary.greetings
import com.madsonnoir.tokipona.core.EnglishVocabulary.sentenceIdioms
import com.madsonnoir.tokipona.core.SentenceRewrites.clauseAndIndex
import com.madsonnoir.tokipona.core.SentenceRewrites.senseRewrite

/**
 * Rule-based English -> toki pona.
 *
 * Handles simple sentences well (subject, verb, objects, prepositions, adjectives, possessives,
 * negation, yes/no and wh- questions, imperatives, time words, names) and falls back to
 * bracketed English for words it can't place. Over-literal output is expected for complex
 * English; that's the nature of toki pona's 120-ish word vocabulary.
 *
 * Edge cases handled:
 *  - "I like X"        -> "X li pona tawa mi"   (toki pona has no verb "like")
 *  - "I'm sorry"       -> "mi pakala"           (the idiomatic apology)
 *  - "I miss you"      -> "mi wile lukin e sina"
 *  - "I'm happy/sad/tired/hungry" -> "mi pilin pona", "mi pilin ike", "mi wile lape", "mi wile moku"
 *  - "mi"/"sina" subjects drop "li", everything else uses it ("mi mute li ...")
 *  - time words move to the front as "... la"  ("I'll see you tomorrow" -> "tenpo suno kama la mi lukin e sina")
 *  - names become toki pona names with a head noun ("Sarah" -> "jan Sala", "in Canada" -> "lon ma Kanata")
 *  - "Do you X?"       -> "sina X ala X?"
 *  - numbers           -> nasin nanpa pona (20 = mute, 5 = luka, 2 = tu, 1 = wan, 100 = ale)
 *  - contractions, plural/tense endings ("eating", "loved", "dogs") are stripped before lookup
 *
 * The work runs in stages: [EnglishNormalizer] -> [SentenceRewrites] -> [EnglishTagger] -> [ClauseBuilder],
 * with the word lists in [EnglishVocabulary]. Every stage is stateless, so one instance can be shared.
 */
class EnglishToTokiPona(customNames: Map<String, String> = emptyMap()) {
    /** Stage 3 needs the custom names, so it is the one stage held per translator. */
    private val tagger = EnglishTagger(customNames)

    /** Line breaks are kept: each line is translated on its own (they become column breaks in sitelen sitelen). */
    fun translate(text: String): Translation {
        @Suppress("NAME_SHADOWING") val text = normalizeSpaces(text)
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return translateLine(text)
        val parts = lines.map { translateLine(it) }
        return Translation(parts.joinToString("\n") { it.output }, "", parts.flatMap { it.unknown }, parts.flatMap { it.sources })
    }

    /**
     * Translates one line of text: each sentence through the four stages, keeping which English sentence produced which toki pona.
     */
    private fun translateLine(text: String): Translation {
        val unknown = mutableListOf<String>()
        val out = mutableListOf<String>()
        val sources = mutableListOf<Pair<String, String>>()
        SENTENCE_RE.findAll(text).forEach { match ->
            val chunk = match.value.trim()
            if (chunk.isEmpty()) return@forEach
            val question = chunk.endsWith("?")
            val exclaim = chunk.endsWith("!")
            val tokiPona = translateSentence(chunk.trimEnd('.', '!', '?'), question, exclaim, unknown)
            out += tokiPona
            sources += tokiPona to chunk
        }
        return Translation(out.joinToString(" "), "", unknown, sources)
    }

    // ------------------------------------------------------------------ sentence level

    /** [rewritten]: this sentence already came out of [senseRewrite], so don't rewrite it again. */
    private fun translateSentence(
        raw: String,
        question: Boolean,
        exclaim: Boolean,
        unknown: MutableList<String>,
        rewritten: Boolean = false,
    ): String {
        val expanded = expandContractions(raw)
        val key = expanded.lowercase().replace(NON_WORD_RE, " ").replace(WHITESPACE_RE, " ").trim()
        sentenceIdioms[key]?.let { return it }

        // "you smell bad" -> "your smell is bad" -> "kon sina li ike" (toki pona says it with a noun)
        if (!rewritten) senseRewrite(expanded.trim())?.let { rewrite ->
            val out = translateSentence(rewrite.text, question, exclaim, unknown, rewritten = true)
            // "looks" = "is ... to the eye": put lukin after the description, before the end mark
            val body = out.trimEnd('.', '!', '?')
            return if (!rewrite.looking || body.endsWith(" lukin")) out else "$body lukin" + out.substring(body.length)
        }

        // "hello honey", "hi, how are you?", "good morning my love": greeting + pet name or + sentence
        for (englishGreeting in greetings.keys.sortedByDescending { it.length }) {
            if (!key.startsWith("$englishGreeting ")) continue
            val greeting = greetings.getValue(englishGreeting)
            val rest = expanded.trim().split(WHITESPACE_RE).drop(greeting.split(" ").size).joinToString(" ").trimStart(',', ' ')
            if (rest.isBlank()) return greeting
            tagger.vocativeOf(rest.trimEnd('.', '!', '?', ','))?.let { return "$it o, $greeting" }
            return greeting + " " + translateSentence(rest.trimEnd('.', '!', '?'), question, exclaim, unknown)
        }
        // "Good morning, my love" / "Sarah, I love you": idiom plus vocative
        val commaParts = expanded.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (commaParts.size == 2) {
            for ((first, second) in listOf(commaParts[0] to commaParts[1], commaParts[1] to commaParts[0])) {
                val idiom = sentenceIdioms[first.lowercase().replace(NON_WORD_RE, " ").replace(WHITESPACE_RE, " ").trim()] ?: continue
                val vocative = tagger.vocativeOf(second) ?: continue
                return "$vocative o, $idiom"
            }
        }
        sentenceIdioms[key.removeSuffix(" too").removeSuffix(" so much")]?.let { if (key.endsWith(" too")) return it.replace("mi ", "mi kin ") }

        val items = tagger.tag(expanded, unknown)
        // "but" splits sentences: "X but Y" -> "X. taso Y"
        val butIndex = items.indexOfFirst { it.kind == K.BUT }
        if (butIndex > 0) {
            val before = clause(items.subList(0, butIndex), false)
            val after = clause(items.subList(butIndex + 1, items.size), question)
            return "$before. taso $after" + if (question) "?" else "."
        }
        val andSplit = clauseAndIndex(items)
        if (andSplit > 0) {
            val before = clause(items.subList(0, andSplit), false)
            val after = clause(items.subList(andSplit + 1, items.size), question)
            return "$before. $after" + if (question) "?" else if (exclaim) "!" else "."
        }
        val end = when { question -> "?"; exclaim -> "!"; else -> "." }
        return clause(items, question) + end
    }
}

/** One sentence: text up to and including its end marks. */
private val SENTENCE_RE = Regex("[^.!?\\n]+[.!?]*")
