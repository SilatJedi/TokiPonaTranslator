package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/*
 * Kotlin port of the layout engine in sitelen-sitelen-renderer by Olaf Janssen (MIT License).
 * Every part becomes a block; blocks are packed by trying every way of stacking runs of them
 * down or across, scaling each run to fit, and keeping the options with the smallest area.
 */

/** A width and height in layout units (a word glyph is 1 x 1). */
data class SSize(val width: Double, val height: Double) {
    /** Width / height; 0 for a zero-height size. */
    val ratio get() = if (height > 0) width / height else 0.0
    /** Area. */
    val surface get() = width * height
}

/** A position in layout units, from the top-left of the enclosing block. */
data class SPos(val x: Double, val y: Double)

/** Whether a block is a container (draws content inside it) or punctuation (a mark after the sentence). */
enum class LayoutType { CONTAINER, PUNCTUATION }

/** One block to place: a word glyph, a name syllable, or a container holding placed blocks. */
sealed class LUnit {
    /** The block's size before it is scaled to fit. */
    abstract val size: SSize
    /** A word glyph, drawn from the sprite symbol for [token]. */
    data class Word(val token: String, override val size: SSize) : LUnit()
    /** One syllable of a name, drawn inside a cartouche. */
    data class Syllable(val token: String, override val size: SSize) : LUnit()
    /** A group of placed blocks, drawn inside the container for [separator] (li, e, pi, a preposition...), if any. */
    data class Container(
        /** The blocks inside, already placed. */
        val units: List<Placed>,
        override val size: SSize,
        /** Which container it is ("li", "e", "pi", "lon", "cartouche"...), or null for a plain group. */
        val separator: String?,
        /** Container or punctuation. */
        val type: LayoutType,
        /** Decorated container art (see [ContainerArt]); [size] then includes room for the decoration. */
        val art: String? = null,
        /** Size of the content alone, when [art] adds decoration room around it. */
        val contentSize: SSize? = null,
    ) : LUnit()
}

/** A block, the size it was scaled to, and where it sits in its container. */
data class Placed(val unit: LUnit, val size: SSize, val position: SPos)

/** A layout in progress: the blocks placed so far, their bounding size, and the corners still free to build on. */
data class LState(val units: List<Placed>, val size: SSize, val forbidden: List<SPos>)

/** One finished way of packing a container's blocks; the engine keeps several per container. */
data class LOption(
    /** Container or punctuation. */
    val type: LayoutType,
    /** The container it is drawn in ("li", "e", "pi"...), or null. */
    val separator: String?,
    /** The placed blocks. */
    val state: LState,
    /** The bounding size. */
    val size: SSize,
    /** Decorated container art (see [ContainerArt]), if any. */
    val art: String? = null,
) {
    /** Width / height of the option. */
    val ratio get() = size.ratio
    /** Area of the option; the engine prefers small ones. */
    val surface get() = size.surface
}

/** Packs parsed sentences into layout options (see the port note at the top of this file). */
class SsLayoutEngine {
    /** Tolerance for comparing sizes. */
    private val epsilon = 1e-6
    /** Options more than this many times the smallest area are dropped. */
    private val maxSurfaceRatio = 2.0

    /** One part of a sentence and its layout options, before they are combined. */
    private data class Entry(val type: LayoutType, val separator: String?, val options: List<LOption>)

    /** Every layout option for [sentence], smallest area first. */
    fun layoutCompound(sentence: SsSentence): List<LOption> {
        val entries = sentence.parts.map { part ->
            when (part.kind) {
                PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PREP_PHRASE, PartKind.ADDRESS -> {
                    val opts = when {
                        part.parts != null -> layoutCompound(SsSentence(part.parts))
                        part.separator == "cartouche" || part.separator == "cloud" -> convertCartouche(part.tokens)
                        else -> convertNounPhrase(part.tokens)
                    }
                    Entry(LayoutType.CONTAINER, part.separator, opts)
                }
                PartKind.PUNCTUATION -> Entry(LayoutType.PUNCTUATION, null, convertNounPhrase(part.tokens))
                PartKind.INTERJECTION -> Entry(LayoutType.CONTAINER, null, convertNounPhrase(part.tokens))
            }
        }
        val out = mutableListOf<LOption>()
        if (entries.isNotEmpty()) combine(0, entries, emptyList(), out)
        return out
    }

    /**
     * Builds every combination of one option per entry (from [index] on) and lays each combination out as a container.
     */
    private fun combine(index: Int, entries: List<Entry>, units: List<LUnit>, out: MutableList<LOption>) {
        val entry = entries[index]
        for (option in entry.options) {
            val separator = entry.separator
            val art = if (separator != null && entry.type == LayoutType.CONTAINER && separator in ContainerArt.DECORATED) {
                ContainerArt.idFor(separator, option.size).takeIf { ContainerArt.body(it) != null }
            } else null
            val outer = if (art != null) ContainerArt.outerSize(art, option.size) else option.size
            val next = units + LUnit.Container(option.state.units, outer, separator, entry.type, art, option.size)
            if (index + 1 < entries.size) {
                combine(index + 1, entries, next, out)
            } else {
                for (combined in layoutContainer(next)) out += combined.copy(separator = null, type = entry.type)
            }
        }
    }

    /** The running state of one [layoutContainer] search. */
    private class Search {
        /** The options found so far. */
        val options = mutableListOf<LOption>()
        /** Keys of options already found, so identical layouts are kept once (see [key]). */
        val seen = HashSet<String>()
        /** Smallest area found so far; options more than [maxSurfaceRatio] times bigger are dropped. */
        var minSurface = 1_000_000.0
    }

    /** Every way of packing [units] into one container, keeping the smallest-area options. */
    fun layoutContainer(units: List<LUnit>): List<LOption> {
        if (units.isEmpty()) return emptyList()
        val search = Search()
        val first = units[0].size
        val state = LState(listOf(Placed(units[0], first, SPos(0.0, 0.0))), first, listOf(SPos(first.width, first.height)))
        if (units.size == 1) {
            search.options += LOption(LayoutType.CONTAINER, null, state, state.size)
            return search.options
        }
        for (j in 1 until units.size) {
            if (!isPunctuation(units[1])) place(units, state, 1, j, false, search)
            place(units, state, 1, j, true, search)
        }
        return search.options
    }

    /**
     * Tries placing [length] blocks starting at [index] as one run, below ([goesDown]) or to the right of what is placed; recurses until every block is placed.
     */
    private fun place(units: List<LUnit>, state: LState, index: Int, length: Int, goesDown: Boolean, search: Search) {
        if (index + length > units.size) return
        val previousSize = units[index].size
        val start = if (goesDown) SPos(0.0, state.size.height) else SPos(state.size.width, 0.0)

        var sumWidth = 0.0; var sumHeight = 0.0
        for (i in index until index + length) {
            val unitSize = units[i].size
            if ((goesDown && abs(unitSize.height - previousSize.height) > epsilon) || (!goesDown && abs(unitSize.width - previousSize.width) > epsilon)) return
            sumWidth += unitSize.width; sumHeight += unitSize.height
        }

        val placed = state.units.toMutableList()
        val forbidden = state.forbidden.toMutableList()
        var size = state.size
        var cursor = start
        for (i in index until index + length) {
            val unitSize = units[i].size
            val add = if (goesDown) unitSize.height * size.width / sumWidth else unitSize.width * size.height / sumHeight
            val grown = if (goesDown) SSize(unitSize.width * add / unitSize.height, add) else SSize(add, unitSize.height * add / unitSize.width)
            if (i == index) {
                size = if (goesDown) SSize(size.width, size.height + grown.height) else SSize(size.width + grown.width, size.height)
            }
            if (goesDown && forbidden.any { abs(it.x - cursor.x) < epsilon && abs(it.y - cursor.y) < epsilon }) return
            placed += Placed(units[i], grown, cursor)
            cursor = if (goesDown) SPos(cursor.x + grown.width, cursor.y) else SPos(cursor.x, cursor.y + grown.height)
            forbidden += if (goesDown) SPos(cursor.x + grown.width, cursor.y) else SPos(cursor.x, cursor.y + grown.height)
        }
        val newState = LState(placed, size, forbidden)

        if (index + length == units.size) {
            finalize(newState, search); return
        }
        val next = index + length
        for (j in 1 until units.size - next + 1) {
            if (!isPunctuation(units[next])) place(units, newState, next, j, false, search)
            place(units, newState, next, j, true, search)
        }
    }

    /** Scales a finished layout so the smallest glyph is 1 unit, and keeps it if it is small enough and new. */
    private fun finalize(state: LState, search: Search) {
        // normalize so the smallest glyph is unit size
        var minSize = 1.0
        for (placed in state.units) if (placed.size.width < minSize) minSize = max(placed.size.width, placed.size.height)
        val units = state.units.map {
            it.copy(
                size = SSize(it.size.width / minSize, it.size.height / minSize),
                position = SPos(it.position.x / minSize, it.position.y / minSize),
            )
        }
        val size = SSize(state.size.width / minSize, state.size.height / minSize)
        val option = LOption(LayoutType.CONTAINER, null, LState(units, size, state.forbidden), size)

        search.minSurface = min(search.minSurface, option.surface)
        if (option.surface / search.minSurface < maxSurfaceRatio) {
            val key = key(option)
            if (search.seen.add(key)) search.options += option
        }
    }

    /** [value] to 4 decimal places, for [key]. */
    private fun f4(value: Double): String = ((value * 10000).toLong()).toString()

    /** A text key that is the same for identical layouts. */
    private fun key(option: LOption): String = buildString {
        append(option.type).append(':').append(f4(option.size.width)).append(':').append(f4(option.size.height))
        for (placed in option.state.units) {
            append('|')
            when (val unit = placed.unit) {
                is LUnit.Word -> append("w:").append(unit.token)
                is LUnit.Syllable -> append("s:").append(unit.token)
                is LUnit.Container -> append("c:").append(unit.type).append(unit.separator)
            }
            append(f4(placed.position.x)).append(',').append(f4(placed.position.y)).append(',')
                .append(f4(placed.size.width)).append(',').append(f4(placed.size.height))
        }
    }

    /** Whether [unit] is punctuation (which is never placed beside other blocks). */
    private fun isPunctuation(unit: LUnit) = unit is LUnit.Container && unit.type == LayoutType.PUNCTUATION

    /**
     * Lays out the words of a phrase; small modifiers (lili, mute...) get half-height cells, number and joining words half-width ones.
     */
    private fun convertNounPhrase(tokens: List<String>): List<LOption> {
        val small = setOf("kon", "lili", "mute", "sin")
        val narrow = setOf("wan", "tu", "anu", "en", "kin")
        val punct = setOf("period", "exclamation", "question")
        val single = setOf("comma", "colon")
        val large = setOf("la", "banner")
        fun sizeOf(token: String) = when (token) {
            in single -> SSize(4.0, 0.5)
            in punct -> SSize(4.0, 0.75)
            in large -> SSize(4.0, 1.0)
            in small -> SSize(1.0, 0.5)
            in narrow -> SSize(0.5, 1.0)
            else -> SSize(1.0, 1.0)
        }
        return layoutContainer(tokens.map { LUnit.Word(it, sizeOf(it)) })
    }

    /** Lays out a name's syllables in a cartouche; syllables with thin glyphs get half-width cells. */
    private fun convertCartouche(tokens: List<String>): List<LOption> {
        val narrow = setOf(
            "li", "ni", "si", "lin", "nin", "sin", "le", "ne", "se", "len", "nen", "sen", "lo", "no", "so",
            "lon", "non", "son", "la", "na", "sa", "lan", "nan", "san", "lu", "nu", "su", "lun", "nun", "sun",
        )
        return layoutContainer(tokens.map { LUnit.Syllable(it, if (it in narrow) SSize(0.5, 1.0) else SSize(1.0, 1.0)) })
    }
}

/** Glyphs that mark the end of a sentence or clause; they are drawn to fit the cell, not scaled like words. */
internal val PUNCTUATION_TOKENS = setOf("period", "question", "exclamation", "comma", "colon", "la", "banner")

/**
 * Smallest word glyph height divided by the largest, across every nesting level of [option]
 * (1.0 = all words the same size). Small-modifier glyphs (lili, mute...) are measured against their
 * own half-height cell, so they don't count as "too small".
 */
fun glyphSpread(option: LOption): Double {
    val heights = glyphHeights(option)
    if (heights.isEmpty()) return 1.0
    return heights.min() / heights.max()
}

/** Final height of every word glyph in [option], in the option's own units. */
fun glyphHeights(option: LOption): List<Double> {
    val heights = ArrayList<Double>()
    fun walk(units: List<Placed>, scale: Double) {
        for (placed in units) when (val unit = placed.unit) {
            is LUnit.Container -> if (unit.type == LayoutType.CONTAINER) {
                // the renderer insets container content: decorated art by its glyph margin, plain
                // containers (li, e...) by their content scale, bare groups barely at all
                val inset = when {
                    unit.art != null -> 1.2
                    unit.separator != null -> 1.32
                    else -> 1.02
                }
                walk(unit.units, scale * placed.size.width / unit.size.width / inset)
            }
            is LUnit.Word -> if (unit.token !in PUNCTUATION_TOKENS) heights += placed.size.height * scale / unit.size.height
            is LUnit.Syllable -> heights += placed.size.height * scale / unit.size.height
        }
    }
    walk(option.state.units, 1.0)
    return heights
}

/**
 * Splits a sentence at punctuation into compounds and picks a layout for each.
 *
 * Among all arrangements the engine finds, it keeps those where no word glyph is smaller than
 * [minGlyph] of the largest one (so nested containers don't shrink words into unreadable specks),
 * then takes the one whose shape is closest to [optimalRatio]. If no arrangement reaches [minGlyph],
 * it takes the best compromise between glyph size and shape.
 */
fun layoutSentence(
    engine: SsLayoutEngine,
    sentence: SsSentence,
    optimalRatio: Double = 0.75,
    minGlyph: Double = MIN_GLYPH,
): List<LOption> = layoutSentenceVariants(engine, sentence, optimalRatio, minGlyph).map { it.first() }

/**
 * Every distinct layout worth offering for each compound of [sentence], best first (the first entry is the
 * one [layoutSentence] picks). When some layouts keep every glyph at least [minGlyph] tall, only those are
 * offered; otherwise the best-scoring ones are. At most [maxPerCompound] per compound.
 */
fun layoutSentenceVariants(
    engine: SsLayoutEngine,
    sentence: SsSentence,
    optimalRatio: Double = 0.75,
    minGlyph: Double = MIN_GLYPH,
    maxPerCompound: Int = 12,
): List<List<LOption>> {
    val compounds = mutableListOf<List<LOption>>()
    val buffer = mutableListOf<SentencePart>()
    fun flush() {
        if (buffer.isEmpty()) return
        val options = engine.layoutCompound(SsSentence(buffer.toList()))
        val scored = options.map { it to glyphSpread(it) }
        val legible = scored.filter { it.second >= minGlyph }
        val ranked = if (legible.isNotEmpty()) {
            legible.sortedBy { abs(it.first.ratio - optimalRatio) }
        } else {
            // nothing reaches the minimum: trade a little shape for the biggest smallest-glyph
            scored.sortedByDescending { (option, spread) -> spread - 0.15 * abs(ln(option.ratio / optimalRatio)) }
        }
        // many options are the same picture reached different ways: keep one per shape
        val distinct = ranked.map { it.first }
            .distinctBy { option -> "${(option.ratio * 1000).toInt()}|${(glyphSpread(option) * 1000).toInt()}|${option.type}" }
            .take(maxPerCompound)
        if (distinct.isNotEmpty()) compounds += distinct
        buffer.clear()
    }
    for (part in sentence.parts) {
        buffer += part
        if (part.kind == PartKind.PUNCTUATION) flush()
    }
    flush()
    return compounds
}

/** Default minimum word glyph height, as a fraction of the largest word glyph in the compound. */
const val MIN_GLYPH = 0.35
