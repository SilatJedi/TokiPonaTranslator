package com.madsonnoir.tokipona.glyphs.sitelensitelen

/*
 * Kotlin port of the parser in sitelen-sitelen-renderer by Olaf Janssen (MIT License).
 * https://github.com/olafjanssen/sitelen-sitelen-renderer
 */

/**
 * The grammatical role of a [SentencePart]: subject, a li/e phrase, a preposition, the person addressed with o, an interjection, or punctuation.
 */
enum class PartKind { SUBJECT, OBJECT_MARKER, PREP_PHRASE, ADDRESS, INTERJECTION, PUNCTUATION }

/** Marks a word with no glyph; it becomes syllables in a "cloud" container. */
internal const val CLOUD_MARK = "~"

/** Something the parser changed or couldn't draw as written, for the UI to report. */
sealed class ParseNote {
    /** [word] has no glyph, so it's spelled out in syllables inside a cloud. */
    data class SpelledOut(val word: String) : ParseNote()
    /** A name or spelled word used a syllable toki pona doesn't allow (ti, ji, wo, wu); [to] replaced it. */
    data class SyllableSwapped(val from: String, val to: String) : ParseNote()
    /** A piece of a name or spelled word that isn't a toki pona syllable at all, so it was left out. */
    data class SyllableDropped(val syllable: String) : ParseNote()
}

/**
 * One part of a sentence. [separator] is the container: "li", "e", "o", "lon", "pi", "cartouche" (a name),
 * "cloud" (a word with no glyph, spelled out)...
 */
data class SentencePart(
    /** What role the part plays. */
    val kind: PartKind,
    /** Its words (or a name's syllables). */
    val tokens: List<String>,
    /** The container it's drawn in, or null. */
    val separator: String? = null,
    /** Nested parts, for containers that hold other containers. */
    val parts: List<SentencePart>? = null,
)

/** One parsed sentence: its parts in reading order. */
data class SsSentence(val parts: List<SentencePart>)

/**
 * Splits toki pona text into sentences of nested parts for the layout engine. [allowedWords] are the words that have a glyph; any other word is spelled out in a cloud, and reported in [warnings].
 */
class SsParser(private val allowedWords: Set<String>) {

    /** Prepositions that start a prepositional phrase. */
    private val prepositions = setOf("tawa", "tan", "lon", "kepeken", "sama", "poka")
    /** Particles that start a predicate (li) or object (e). */
    private val objectMarkers = setOf("li", "e")
    /** Words drawn as a container around the phrase that follows. */
    private val prepositionContainers = setOf("lon", "tan", "kepeken", "tawa", "sama", "poka", "pi")
    /** Syllables that have a glyph, for spelling names in cartouches. */
    private val allowedSyllables = (
        "o u i a e mo mu mi ma me no nu ni na ne po pu pi pa pe to tu ta te ko ku ki ka ke so su si " +
            "sa se wi wa we lo lu li la le jo ju ja je on un in an en mon mun min man men non nun nin nan " +
            "nen pon pun pin pan pen ton tun tan ten kon kun kin kan ken son sun sin san sen win wan wen " +
            "lon lun lin lan len jon jun jin jan jen"
        ).split(" ").toSet()

    /** A piece of a sentence before parsing: words or a punctuation mark. */
    private sealed class Parsable {
        /** A run of words. */
        data class Content(val text: String) : Parsable()
        /** A punctuation mark, by glyph name ("period", "comma"...). */
        data class Punct(val name: String) : Parsable()
    }

    /** Words the parser dropped because no glyph exists for them. */
    val warnings = mutableListOf<ParseNote>()

    /**
     * Parses [text] into sentences. Words without a glyph, and name syllables it had to change, are listed in [warnings] afterward.
     */
    fun parse(text: String): List<SsSentence> {
        warnings.clear()
        val cleaned = text.filter { it !in "\"'`{}[]" }.replace("  ", " ")
        return preformat(cleaned).mapNotNull { parseSentence(it) }
    }

    /** Splits text into sentences, each a list of word runs and punctuation marks. */
    private fun preformat(text: String): List<List<Parsable>> {
        val re = SENTENCE_RE
        val matches = re.findAll(text).toList()
        val chunks = if (matches.isEmpty()) listOf(text) else buildList {
            matches.forEach { add(it.value) }
            val rest = text.substring(matches.last().range.last + 1).trim()
            if (rest.isNotEmpty()) add(rest)
        }

        val result = mutableListOf<List<Parsable>>()
        for (sentence in chunks) {
            val trimmed = sentence.trim()
            if (trimmed.isEmpty()) continue
            val parsable = mutableListOf<Parsable>()

            val lastWord = trimmed.split(WHITESPACE_RE).lastOrNull()?.trimEnd('.', ':', '!', '?', '#')
            val endsWithLa = lastWord == "la"
            val trailing = mutableListOf<Char>()
            var remaining = trimmed.trimEnd()
            while (remaining.isNotEmpty() && remaining.last() in ".:!?#") {
                trailing.add(0, remaining.last()); remaining = remaining.dropLast(1).trimEnd()
            }
            val bodyText = if (endsWithLa) remaining.removeSuffix(" la").removeSuffix("la") else remaining
            val body = bodyText.replace(", la ", " la ").replace("la, ", "la ").replace(", li ", " li ")

            val laParts = body.split(" la ")
            laParts.forEachIndexed { i, laPart ->
                val colonParts = laPart.split(':')
                colonParts.forEachIndexed { j, colonPart ->
                    val commaParts = colonPart.split(',')
                    commaParts.forEachIndexed { commaIndex, commaPart ->
                        val trimmedPart = commaPart.trim()
                        if (trimmedPart.isNotEmpty()) parsable += Parsable.Content(trimmedPart)
                        if (commaIndex < commaParts.size - 1) parsable += Parsable.Punct("comma")
                    }
                    if (j < colonParts.size - 1) parsable += Parsable.Punct("colon")
                }
                if (i < laParts.size - 1) parsable += Parsable.Punct("la") // upstream only handled a single la
            }
            if (endsWithLa) parsable += Parsable.Punct("la")
            for (character in trailing) when (character) {
                '.' -> parsable += Parsable.Punct("period")
                ':' -> parsable += Parsable.Punct("colon")
                '!' -> parsable += Parsable.Punct("exclamation")
                '?' -> parsable += Parsable.Punct("question")
                '#' -> parsable += Parsable.Punct("banner")
            }
            result += parsable
        }
        return result
    }

    /** Parses one sentence into parts; null if nothing drawable is left. */
    private fun parseSentence(sentence: List<Parsable>): SsSentence? {
        val structured = mutableListOf<SentencePart>()
        for (part in sentence) when (part) {
            is Parsable.Content -> {
                val names = NAME_RE.findAll(part.text).map { it.value }.toMutableList()
                var content = part.text
                for (name in names) content = content.replace(name, "'Name'")
                val value = simpleStructure(content)
                names.reverse()
                structured += value.map { structuredPart ->
                    if (structuredPart.kind in setOf(PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE, PartKind.ADDRESS)) {
                        structuredPart.copy(tokens = structuredPart.tokens.map { token -> if (token == "'Name'" && names.isNotEmpty()) names.removeAt(names.size - 1) else token })
                    } else structuredPart
                }
            }
            is Parsable.Punct -> structured += SentencePart(PartKind.PUNCTUATION, listOf(part.name))
        }
        val post = nestQuotes(postprocess(structured))
        return if (post.isEmpty()) null else SsSentence(post)
    }

    /**
     * "ona li toki e ni: mi pona." -> the clause after the colon goes inside the "e ni" container,
     * so the speech is drawn as the object of the verb rather than as a separate block.
     */
    private fun nestQuotes(parts: List<SentencePart>): List<SentencePart> {
        val colon = parts.indexOfFirst { it.kind == PartKind.PUNCTUATION && it.tokens == listOf("colon") }
        if (colon <= 0) return parts
        val target = parts[colon - 1]
        val endsWithNi = target.kind == PartKind.OBJECT_MARKER && target.separator == "e" &&
            target.parts == null && target.tokens.lastOrNull() == "ni"
        if (!endsWithNi) return parts
        var end = parts.size
        while (end > colon + 1 && parts[end - 1].kind == PartKind.PUNCTUATION) end--
        val quote = parts.subList(colon + 1, end)
        if (quote.isEmpty()) return parts
        val nested = target.copy(
            tokens = emptyList(),
            parts = listOf(SentencePart(PartKind.SUBJECT, target.tokens), parts[colon]) + quote,
        )
        return parts.subList(0, colon - 1) + nested + parts.subList(end, parts.size)
    }

    /** Splits a run of words into subject, li/e/o phrases and prepositional phrases. */
    private fun simpleStructure(parseable: String): List<SentencePart> {
        val tokens = parseable.split(WHITESPACE_RE).filter { it.isNotEmpty() }
        val sentence = mutableListOf(SentencePart(PartKind.SUBJECT, emptyList()))
        var current = 0

        // "mi lon tomo", "sina tawa ma": with no li, the word right after mi/sina is the verb,
        // so lon/tawa there stay plain glyphs instead of opening a preposition container.
        // (The predicate itself gets no li box: mi/sina sentences are drawn as one block.)
        val bareMiSina = tokens.size > 1 && tokens[0].lowercase() in setOf("mi", "sina") &&
            tokens.none { it.lowercase() == "li" }
        var afterMarker = false

        fun addToken(token: String) {
            val part = sentence[current]
            if (part.kind in setOf(PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE, PartKind.ADDRESS)) {
                sentence[current] = part.copy(tokens = part.tokens + token)
            }
        }

        for ((index, token) in tokens.withIndex()) {
            val lower = token.lowercase()
            val wasAfterMarker = afterMarker
            afterMarker = false
            if (bareMiSina && index == 1 && lower in prepositions && lower in allowedWords) {
                addToken(lower); continue
            }
            if (lower == "o" && index < tokens.size - 1 && sentence[current].kind == PartKind.SUBJECT &&
                sentence[current].tokens.isEmpty()
            ) {
                // "o lape": a command with no addressee wraps the predicate in the o container
                sentence += SentencePart(PartKind.OBJECT_MARKER, emptyList(), "o")
                current = sentence.size - 1
                afterMarker = true
                continue
            }
            if (lower in objectMarkers && index < tokens.size - 1) {
                sentence += SentencePart(PartKind.OBJECT_MARKER, emptyList(), lower)
                current = sentence.size - 1
                afterMarker = true
                continue
            } else if (lower in prepositions && !wasAfterMarker &&
                (index == 0 || tokens[index - 1].lowercase() !in objectMarkers) &&
                index < tokens.size - 1 &&
                tokens[index + 1].lowercase() !in objectMarkers
            ) {
                sentence += SentencePart(PartKind.PREP_PHRASE, emptyList(), lower)
                current = sentence.size - 1
                continue
            } else if (lower == "o") {
                val part = sentence[current]
                if (part.kind == PartKind.SUBJECT && part.tokens.isNotEmpty()) {
                    sentence[current] = SentencePart(PartKind.ADDRESS, part.tokens, "o")
                    sentence += SentencePart(PartKind.SUBJECT, emptyList())
                    current = sentence.size - 1
                    continue
                }
            } else if (lower == "a") {
                val part = sentence[current]
                val hasSeparator = when (part.kind) {
                    PartKind.SUBJECT -> part.tokens.isNotEmpty() && part.separator != null
                    PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE -> part.tokens.isNotEmpty()
                    else -> false
                }
                if (hasSeparator) {
                    sentence += SentencePart(PartKind.INTERJECTION, listOf(lower))
                    current = sentence.size - 1
                    continue
                }
            }

            if (token == "'Name'") { addToken(token); continue }
            if (lower !in allowedWords) {
                // no glyph for this word: spell it with syllable glyphs in a cloud (see postprocess step 2)
                if (lower.any { it.isLetter() }) { warnings += ParseNote.SpelledOut(lower); addToken(CLOUD_MARK + lower) }
                continue
            }
            addToken(lower)
        }
        return sentence.filter { it.tokens.isNotEmpty() }
    }

    /**
     * Splits a name into drawable syllables; a syllable with no glyph is swapped for the closest one that has one.
     */
    private fun splitName(name: String): List<String> {
        val chars = name.lowercase().toList()
        val out = mutableListOf<String>()
        val vowels = "aeiou"
        var i = 0
        while (i < chars.size) {
            val first = chars[i]
            val second = chars.getOrNull(i + 1) ?: ' '
            val third = chars.getOrNull(i + 2) ?: ' '
            val fourth = chars.getOrNull(i + 3) ?: ' '
            val length = if (first !in vowels) {
                if (third == 'n' && fourth !in vowels) 3 else 2
            } else {
                if (chars.size - i == 2) 2 else if (second == 'n' && third !in vowels) 2 else 1
            }
            if (i + length > chars.size) break
            val syllable = chars.subList(i, i + length).joinToString("")
            when {
                syllable in allowedSyllables -> out += syllable
                nearestSyllable(syllable) != null -> { val to = nearestSyllable(syllable)!!; out += to; warnings += ParseNote.SyllableSwapped(syllable, to) }
                else -> warnings += ParseNote.SyllableDropped(syllable)
            }
            i += length
            if (first in vowels && chars.size - (i - length) == 2) break
        }
        return out
    }

    /** ti/ji/wo/wu (and their -n forms) aren't toki pona syllables: use the closest legal one. */
    private fun nearestSyllable(syllable: String): String? {
        val coda = if (syllable.length > 1 && syllable.endsWith("n") && syllable.dropLast(1).last() in "aeiou") "n" else ""
        val core = syllable.removeSuffix(coda)
        val swapped = when (core) {
            "ti" -> "te"; "ji" -> "je"; "wo" -> "we"; "wu" -> "wi"
            else -> return null
        }
        return (swapped + coda).takeIf { it in allowedSyllables } ?: swapped.takeIf { it in allowedSyllables }
    }

    /** Whether [part] holds words (rather than punctuation or markers). */
    private fun isContent(part: SentencePart) =
        part.kind == PartKind.SUBJECT || part.kind == PartKind.OBJECT_MARKER || part.kind == PartKind.PREP_PHRASE

    /** Tidies the parts: nests preposition and pi containers, joins names, and wraps unknown words in clouds. */
    private fun postprocess(input: List<SentencePart>): List<SentencePart> {
        val sentence = input.toMutableList()

        // 1. split preposition / pi containers inside parts
        for (i in sentence.indices) {
            val part = sentence[i]
            if (!isContent(part) || part.parts != null) continue
            val tokens = part.tokens
            val isObjectMarker = part.kind == PartKind.OBJECT_MARKER
            val ranges = mutableListOf<Triple<Int, Int, String>>()
            var j = 0
            while (j < tokens.size) {
                if (tokens[j] in prepositionContainers && j < tokens.size - 1) {
                    if (isObjectMarker && j == 0) { j++; continue }
                    // "mi lon tomo": lon right after a bare mi/sina subject is the verb
                    if (part.kind == PartKind.SUBJECT && part.separator == null && j == 1 &&
                        tokens[0] in setOf("mi", "sina")
                    ) { j++; continue }
                    var end = tokens.size
                    for (nextIndex in j + 1 until tokens.size) {
                        val token = tokens[nextIndex].lowercase()
                        if (token == "en" || token == "anu" || token == "li" || token == "e") { end = nextIndex; break }
                        if (token in prepositionContainers && token != "pi") { end = nextIndex; break }
                    }
                    ranges += Triple(j, end, tokens[j])
                    j = end
                } else j++
            }
            if (ranges.isEmpty()) continue

            val parts = mutableListOf<SentencePart>()
            var lastEnd = 0
            for ((start, end, separator) in ranges) {
                if (start > lastEnd) parts += SentencePart(PartKind.SUBJECT, tokens.subList(lastEnd, start))
                parts += SentencePart(PartKind.SUBJECT, tokens.subList(start + 1, end), separator)
                lastEnd = end
            }
            if (lastEnd < tokens.size) parts += SentencePart(PartKind.SUBJECT, tokens.subList(lastEnd, tokens.size))
            val processed = parts.flatMap { postprocess(listOf(it)) }
            sentence[i] = part.copy(tokens = emptyList(), parts = processed)
        }

        // 2. proper names -> cartouches of syllables (also inside "X o" addresses, which upstream misses)
        for (i in sentence.indices) {
            val part = sentence[i]
            if (!isContent(part) && part.kind != PartKind.ADDRESS) continue
            val tokens = part.tokens
            val nameIndices = tokens.indices.filter {
                tokens[it].firstOrNull()?.isUpperCase() == true || tokens[it].startsWith(CLOUD_MARK)
            }
            if (nameIndices.isEmpty()) continue

            // The parent part keeps its container (e, li, lon...) around the whole phrase; the pieces
            // inside it are plain. (Upstream gave the pieces the parent's separator too, so "e jan Anjela"
            // drew a second e box around "jan" alone.)
            fun plain(tokens: List<String>) = SentencePart(PartKind.SUBJECT, tokens)

            val newParts = mutableListOf<SentencePart>()
            var last = 0
            for (index in nameIndices) {
                if (index > last) newParts += plain(tokens.subList(last, index))
                val unknown = tokens[index].startsWith(CLOUD_MARK)
                val syllables = splitName(tokens[index].removePrefix(CLOUD_MARK))
                if (syllables.isNotEmpty()) newParts += SentencePart(PartKind.SUBJECT, syllables, if (unknown) "cloud" else "cartouche")
                last = index + 1
            }
            val lastNameIndex = nameIndices.last()
            if (lastNameIndex < tokens.size - 1) newParts += plain(tokens.subList(lastNameIndex + 1, tokens.size))
            sentence[i] = part.copy(tokens = emptyList(), parts = newParts)
        }
        return sentence
    }
}

// Patterns compiled once, not on every call.
/** One sentence with its closing punctuation. */
private val SENTENCE_RE = Regex("[^.!?#]+[.!?#]+")
/** Whitespace runs. */
private val WHITESPACE_RE = Regex("\\s+")
/** A capitalized name. */
private val NAME_RE = Regex("[A-Z][\\w-]*")
