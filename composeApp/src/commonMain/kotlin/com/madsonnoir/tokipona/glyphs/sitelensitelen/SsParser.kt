package com.madsonnoir.tokipona.glyphs.sitelensitelen

/*
 * Kotlin port of the parser in sitelen-sitelen-renderer by Olaf Janssen (MIT License).
 * https://github.com/olafjanssen/sitelen-sitelen-renderer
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
    val kind: PartKind,
    val tokens: List<String>,
    val separator: String? = null,
    val parts: List<SentencePart>? = null,
)

data class SsSentence(val parts: List<SentencePart>)

class SsParser(private val allowedWords: Set<String>) {

    private val prepositions = setOf("tawa", "tan", "lon", "kepeken", "sama", "poka")
    private val objectMarkers = setOf("li", "e")
    private val prepositionContainers = setOf("lon", "tan", "kepeken", "tawa", "sama", "poka", "pi")
    private val allowedSyllables = (
        "o u i a e mo mu mi ma me no nu ni na ne po pu pi pa pe to tu ta te ko ku ki ka ke so su si " +
            "sa se wi wa we lo lu li la le jo ju ja je on un in an en mon mun min man men non nun nin nan " +
            "nen pon pun pin pan pen ton tun tan ten kon kun kin kan ken son sun sin san sen win wan wen " +
            "lon lun lin lan len jon jun jin jan jen"
        ).split(" ").toSet()

    private sealed class Parsable {
        data class Content(val text: String) : Parsable()
        data class Punct(val name: String) : Parsable()
    }

    /** Words the parser dropped because no glyph exists for them. */
    val warnings = mutableListOf<ParseNote>()

    fun parse(text: String): List<SsSentence> {
        warnings.clear()
        val cleaned = text.filter { it !in "\"'`{}[]" }.replace("  ", " ")
        return preformat(cleaned).mapNotNull { parseSentence(it) }
    }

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
            var temp = trimmed.trimEnd()
            while (temp.isNotEmpty() && temp.last() in ".:!?#") {
                trailing.add(0, temp.last()); temp = temp.dropLast(1).trimEnd()
            }
            val bodyStr = if (endsWithLa) temp.removeSuffix(" la").removeSuffix("la") else temp
            val body = bodyStr.replace(", la ", " la ").replace("la, ", "la ").replace(", li ", " li ")

            val laParts = body.split(" la ")
            laParts.forEachIndexed { i, laPart ->
                val colonParts = laPart.split(':')
                colonParts.forEachIndexed { j, colonPart ->
                    val commaParts = colonPart.split(',')
                    commaParts.forEachIndexed { k, commaPart ->
                        val t = commaPart.trim()
                        if (t.isNotEmpty()) parsable += Parsable.Content(t)
                        if (k < commaParts.size - 1) parsable += Parsable.Punct("comma")
                    }
                    if (j < colonParts.size - 1) parsable += Parsable.Punct("colon")
                }
                if (i < laParts.size - 1) parsable += Parsable.Punct("la") // upstream only handled a single la
            }
            if (endsWithLa) parsable += Parsable.Punct("la")
            for (c in trailing) when (c) {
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

    private fun parseSentence(sentence: List<Parsable>): SsSentence? {
        val structured = mutableListOf<SentencePart>()
        for (part in sentence) when (part) {
            is Parsable.Content -> {
                val names = NAME_RE.findAll(part.text).map { it.value }.toMutableList()
                var content = part.text
                for (n in names) content = content.replace(n, "'Name'")
                val value = simpleStructure(content)
                names.reverse()
                structured += value.map { p ->
                    if (p.kind in setOf(PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE, PartKind.ADDRESS)) {
                        p.copy(tokens = p.tokens.map { t -> if (t == "'Name'" && names.isNotEmpty()) names.removeAt(names.size - 1) else t })
                    } else p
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

        fun addToken(t: String) {
            val p = sentence[current]
            if (p.kind in setOf(PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE, PartKind.ADDRESS)) {
                sentence[current] = p.copy(tokens = p.tokens + t)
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
                val p = sentence[current]
                if (p.kind == PartKind.SUBJECT && p.tokens.isNotEmpty()) {
                    sentence[current] = SentencePart(PartKind.ADDRESS, p.tokens, "o")
                    sentence += SentencePart(PartKind.SUBJECT, emptyList())
                    current = sentence.size - 1
                    continue
                }
            } else if (lower == "a") {
                val p = sentence[current]
                val hasSep = when (p.kind) {
                    PartKind.SUBJECT -> p.tokens.isNotEmpty() && p.separator != null
                    PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE -> p.tokens.isNotEmpty()
                    else -> false
                }
                if (hasSep) {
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
            val len = if (first !in vowels) {
                if (third == 'n' && fourth !in vowels) 3 else 2
            } else {
                if (chars.size - i == 2) 2 else if (second == 'n' && third !in vowels) 2 else 1
            }
            if (i + len > chars.size) break
            val syl = chars.subList(i, i + len).joinToString("")
            when {
                syl in allowedSyllables -> out += syl
                nearestSyllable(syl) != null -> { val to = nearestSyllable(syl)!!; out += to; warnings += ParseNote.SyllableSwapped(syl, to) }
                else -> warnings += ParseNote.SyllableDropped(syl)
            }
            i += len
            if (first in vowels && chars.size - (i - len) == 2) break
        }
        return out
    }

    /** ti/ji/wo/wu (and their -n forms) aren't toki pona syllables: use the closest legal one. */
    private fun nearestSyllable(syl: String): String? {
        val coda = if (syl.length > 1 && syl.endsWith("n") && syl.dropLast(1).last() in "aeiou") "n" else ""
        val core = syl.removeSuffix(coda)
        val swapped = when (core) {
            "ti" -> "te"; "ji" -> "je"; "wo" -> "we"; "wu" -> "wi"
            else -> return null
        }
        return (swapped + coda).takeIf { it in allowedSyllables } ?: swapped.takeIf { it in allowedSyllables }
    }

    private fun isContent(p: SentencePart) =
        p.kind == PartKind.SUBJECT || p.kind == PartKind.OBJECT_MARKER || p.kind == PartKind.PREP_PHRASE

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
                    for (k in j + 1 until tokens.size) {
                        val t = tokens[k].lowercase()
                        if (t == "en" || t == "anu" || t == "li" || t == "e") { end = k; break }
                        if (t in prepositionContainers && t != "pi") { end = k; break }
                    }
                    ranges += Triple(j, end, tokens[j])
                    j = end
                } else j++
            }
            if (ranges.isEmpty()) continue

            val parts = mutableListOf<SentencePart>()
            var lastEnd = 0
            for ((start, end, sep) in ranges) {
                if (start > lastEnd) parts += SentencePart(PartKind.SUBJECT, tokens.subList(lastEnd, start))
                parts += SentencePart(PartKind.SUBJECT, tokens.subList(start + 1, end), sep)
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
            val nameIdx = tokens.indices.filter {
                tokens[it].firstOrNull()?.isUpperCase() == true || tokens[it].startsWith(CLOUD_MARK)
            }
            if (nameIdx.isEmpty()) continue

            // The parent part keeps its container (e, li, lon...) around the whole phrase; the pieces
            // inside it are plain. (Upstream gave the pieces the parent's separator too, so "e jan Anjela"
            // drew a second e box around "jan" alone.)
            fun plain(t: List<String>) = SentencePart(PartKind.SUBJECT, t)

            val newParts = mutableListOf<SentencePart>()
            var last = 0
            for (idx in nameIdx) {
                if (idx > last) newParts += plain(tokens.subList(last, idx))
                val unknown = tokens[idx].startsWith(CLOUD_MARK)
                val syl = splitName(tokens[idx].removePrefix(CLOUD_MARK))
                if (syl.isNotEmpty()) newParts += SentencePart(PartKind.SUBJECT, syl, if (unknown) "cloud" else "cartouche")
                last = idx + 1
            }
            val lastIdx = nameIdx.last()
            if (lastIdx < tokens.size - 1) newParts += plain(tokens.subList(lastIdx + 1, tokens.size))
            sentence[i] = part.copy(tokens = emptyList(), parts = newParts)
        }
        return sentence
    }
}

// Patterns compiled once, not on every call.
private val SENTENCE_RE = Regex("[^.!?#]+[.!?#]+")
private val WHITESPACE_RE = Regex("\\s+")
private val NAME_RE = Regex("[A-Z][\\w-]*")
