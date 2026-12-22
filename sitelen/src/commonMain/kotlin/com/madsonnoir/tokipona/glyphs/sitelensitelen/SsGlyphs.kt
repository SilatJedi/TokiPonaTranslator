package com.madsonnoir.tokipona.glyphs.sitelensitelen

import com.madsonnoir.tokipona.core.normalizeSpaces

/**
 * The sitelen sitelen sprite: every word glyph, syllable glyph, container and punctuation mark
 * as path data. Loaded from composeResources/files/sitelen_sitelen.txt.
 *
 * Glyph art: vectorized by jan Same (2015) from Jonathan Gabel's sitelen sitelen; cleaned in
 * sitelen-sitelen-renderer by Olaf Janssen (MIT).
 */
class SsGlyphs private constructor(val symbols: Map<String, Symbol>) {

    /** One path of a sprite. */
    data class Element(
        /** Filled white. */
        val fillWhite: Boolean,
        /** Filled black. */
        val fillBlack: Boolean,
        /** Outlined. */
        val stroke: Boolean,
        /** SVG path data. */
        val pathData: String,
        /** Round line ends (SVG default is flat). */
        val roundCap: Boolean = false,
        /** Round corners (SVG default is mitred). */
        val roundJoin: Boolean = false,
    )
    /** One sprite: its SVG viewBox and the paths that draw it. */
    data class Symbol(val viewBoxX: Double, val viewBoxY: Double, val viewBoxWidth: Double, val viewBoxHeight: Double, val elements: List<Element>)

    /** Overlap control: see [SsOcclusion]; limits come from [RenderConfig]. */
    val occlusion: SsOcclusion by lazy { SsOcclusion(this) }

    /** Paint-bucket areas for coloring: see [SsBucket]. */
    val bucket: SsBucket by lazy { SsBucket(this) }

    /** Words that have a glyph (the parser drops anything else and reports it). */
    val words: Set<String> = symbols.keys.filter { it.startsWith("tp-wg-") }.map { it.removePrefix("tp-wg-") }.toSet()

    companion object {
        /**
         * Reads the bundled glyph file: one sprite per line, `id|viewBox|kind:pathData|...`; lines starting with # are comments.
         */
        fun parse(text: String): SsGlyphs {
            val map = HashMap<String, Symbol>()
            for (line in text.lineSequence()) {
                if (line.isBlank() || line.startsWith("#")) continue
                val parts = line.split('|')
                val viewBox = parts[1].split(' ').map { it.toDouble() }
                val elements = parts.drop(2).filter { ':' in it }.map { part ->
                    val kind = part.substringBefore(':')
                    Element('W' in kind, 'F' in kind, 'S' in kind, part.substringAfter(':'), 'r' in kind, 'j' in kind)
                }
                map[parts[0]] = Symbol(viewBox[0], viewBox[1], viewBox[2], viewBox[3], elements)
            }
            return SsGlyphs(map)
        }
    }

    /**
     * Parses [tokiPona] (one paragraph per line) and lays out every sentence, ready to draw with
     * [SsDocument.paragraphs]. [minGlyph] is the smallest allowed word glyph height as a fraction of the largest
     * (see [layoutSentence]); what the parser changed or couldn't draw is in [SsDocument.warnings].
     */
    fun picture(tokiPona: String, minGlyph: Double = MIN_GLYPH, config: RenderConfig = RenderConfig.DEFAULT): Pair<SsPicture?, List<ParseNote>> {
        val parser = SsParser(words + setOf(".", "?", "!", ":", ","))
        val engine = SsLayoutEngine()
        val sentences = parser.parse(tokiPona)
        val compounds = sentences.flatMap { layoutSentence(engine, it, minGlyph = minGlyph) }
        if (compounds.isEmpty()) return null to parser.warnings.toList()
        // shrink any glyph whose line work is more than its allowed share hidden by what's drawn over it
        return render(compounds, config) to parser.warnings.toList()
    }

    /**
     * Each line of [tokiPona] becomes a paragraph and each sentence keeps all its layout variants, so the
     * reader can tap through them. Parse once per text; render with [SsDocument.paragraphs].
     */
    fun document(tokiPona: String, minGlyph: Double = MIN_GLYPH, config: RenderConfig = RenderConfig.DEFAULT): SsDocument {
        val parser = SsParser(words + setOf(".", "?", "!", ":", ","))
        val engine = SsLayoutEngine()
        val warnings = mutableListOf<ParseNote>()
        val paras = normalizeSpaces(tokiPona).lines().filter { it.isNotBlank() }.map { line ->
            val sentences = parser.parse(line)
            warnings += parser.warnings
            val texts = sentenceTexts(line)
            val captions = if (texts.size == sentences.size) texts
            // quoted speech folds sentences together: put the whole line under its last drawing
            else List(sentences.size) { i -> if (i == sentences.lastIndex) texts.joinToString(" ") else "" }
            sentences.mapIndexed { i, sentence -> layoutSentenceVariants(engine, sentence, minGlyph = minGlyph) to captions[i] }
                .filter { it.first.isNotEmpty() }
        }.filter { it.isNotEmpty() }
        val keyed = paras.mapIndexed { paragraphIndex, para -> para.mapIndexed { i, (compounds, text) -> SsSentenceVariants(paragraphIndex to i, compounds, text) } }
        return SsDocument(this, keyed, warnings, config)
    }

    /** The sentences of [line] as written, split the same way the parser splits them. */
    private fun sentenceTexts(line: String): List<String> {
        val cleaned = line.filter { it !in "\"'`{}[]" }.replace("  ", " ")
        val matches = SENTENCE_RE.findAll(cleaned).toList()
        val chunks = if (matches.isEmpty()) listOf(cleaned) else buildList {
            matches.forEach { add(it.value) }
            val rest = cleaned.substring(matches.last().range.last + 1).trim()
            if (rest.isNotEmpty()) add(rest)
        }
        return chunks.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** Draws one layout choice, then fixes overlaps and closes gaps as [config] says (see [SsOcclusion]). */
    fun render(compounds: List<LOption>, config: RenderConfig = RenderConfig.DEFAULT): SsPicture =
        occlusion.fit(SsRenderer(config, occlusion::inkBounds).render(compounds), config.occlusionLimit, config.occlusionLimits)
            .let { if (config.closeGaps) occlusion.closeGaps(it, config.maxGapStretch) else it }
}

/** All layout choices for one sentence; [key] is (paragraph index, sentence index). */
class SsSentenceVariants(val key: Pair<Int, Int>, val compounds: List<List<LOption>>, val text: String = "") {
    /** Number of different pictures: every combination of the compounds' options, capped. */
    val count: Int = compounds.fold(1) { accumulated, compound -> (accumulated * compound.size).coerceAtMost(MAX_VARIANTS) }

    /** The compounds for variant [variant] (wraps around); variant 0 is the engine's own pick. */
    fun pick(variant: Int): List<LOption> {
        var remainder = variant.mod(count)
        return compounds.map { compound -> compound[remainder % compound.size].also { remainder /= compound.size } }
    }

    /** Most layouts offered per sentence; more would make tapping through them tedious. */
    companion object { const val MAX_VARIANTS = 64 }
}

/** A rendered sentence plus what's needed to switch it to another variant. */
data class SsSentencePic(
    /** The drawing. */
    val picture: SsPicture,
    /** (paragraph, sentence) index of the sentence in the document. */
    val key: Pair<Int, Int>,
    /** Which layout variant is shown. */
    val variant: Int,
    /** How many variants exist. */
    val variantCount: Int,
    /** The sentence in Latin letters, for captions. */
    val text: String = "",
)

/**
 * A laid-out text: every sentence's layout choices, grouped by paragraph, with drawings cached as they are
 * rendered. Made by [SsGlyphs.document]; the app keeps one per text and asks it for [paragraphs].
 */
class SsDocument(
    /** The sprite set drawings use. */
    val glyphs: SsGlyphs,
    /** Each sentence's layout variants, by paragraph. */
    val sentences: List<List<SsSentenceVariants>>,
    /** Words the parser couldn't draw. */
    val warnings: List<ParseNote>,
    /** Visual tuning for the drawings. */
    val config: RenderConfig = RenderConfig.DEFAULT,
) {
    val isEmpty get() = sentences.isEmpty()

    /**
     * Each sentence's drawing per layout variant, once rendered. A tap changes one sentence, so only that
     * one is drawn again; sending a picture reuses what's already on screen.
     */
    private val renders = SharedCache<Pair<Pair<Int, Int>, Int>, SsPicture>(maxSize = 2048)

    /** Renders every sentence with the variant in [choices] (missing key = default layout). */
    fun paragraphs(choices: Map<Pair<Int, Int>, Int>): List<List<SsSentencePic>> = sentences.map { para ->
        para.map { sentence ->
            val variant = (choices[sentence.key] ?: 0).mod(sentence.count)
            val picture = renders.getOrPut(sentence.key to variant) { glyphs.render(sentence.pick(variant), config) }
            SsSentencePic(picture, sentence.key, variant, sentence.count, sentence.text)
        }
    }

    /**
     * The drawing of layout [variant] of the sentence at [key] (paragraph, sentence), for the layout picker;
     * null for an unknown key. Cached with the page drawings, so picking a shown variant draws nothing new.
     */
    fun variant(key: Pair<Int, Int>, variant: Int): SsPicture? {
        val sentence = sentences.getOrNull(key.first)?.getOrNull(key.second) ?: return null
        val wrappedVariant = variant.mod(sentence.count)
        return renders.getOrPut(key to wrappedVariant) { glyphs.render(sentence.pick(wrappedVariant), config) }
    }

    /** The sentence at [key] in Latin letters (empty for an unknown key), for the layout picker's title. */
    fun text(key: Pair<Int, Int>): String = sentences.getOrNull(key.first)?.getOrNull(key.second)?.text.orEmpty()

    /** How many layouts the sentence at [key] (paragraph, sentence) has; 1 for an unknown key. */
    fun variantCount(key: Pair<Int, Int>): Int = sentences.getOrNull(key.first)?.getOrNull(key.second)?.count ?: 1
}

// Patterns compiled once, not on every call.
/** One sentence with its closing punctuation ("#" ends a sentence with no mark). */
private val SENTENCE_RE = Regex("[^.!?#]+[.!?#]+")
