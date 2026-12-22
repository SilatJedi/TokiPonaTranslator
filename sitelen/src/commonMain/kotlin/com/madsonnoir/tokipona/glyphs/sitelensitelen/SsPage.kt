package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Standard printer paper and its orientation; sizes in inches as the page is read. */
enum class PaperSize(val widthIn: Double, val heightIn: Double, val landscape: Boolean = false) {
    /** US Letter, portrait. */
    LETTER(8.5, 11.0),
    /** ISO A4, portrait. */
    A4(8.27, 11.69),
    /** US Letter turned sideways. */
    LETTER_LANDSCAPE(11.0, 8.5, landscape = true),
    /** ISO A4 turned sideways. */
    A4_LANDSCAPE(11.69, 8.27, landscape = true),
    ;

    /** The sheet regardless of orientation: [LETTER] or [A4]. */
    val sheet: PaperSize get() = when (this) {
        LETTER, LETTER_LANDSCAPE -> LETTER
        A4, A4_LANDSCAPE -> A4
    }

    /** This sheet turned to portrait or [landscape]. */
    fun oriented(landscape: Boolean): PaperSize = when (sheet) {
        LETTER -> if (landscape) LETTER_LANDSCAPE else LETTER
        else -> if (landscape) A4_LANDSCAPE else A4
    }
}

/** One sentence drawing placed on a page; all units are inches from the page's top-left corner. */
data class PagePlacement(
    /** The drawing. */
    val picture: SsPicture,
    /** Left edge. */
    val x: Double,
    /** Top edge. */
    val y: Double,
    /** Width. */
    val width: Double,
    /** Height. */
    val height: Double,
    /** Which sentence this is, (paragraph, sentence), and how many layouts it can switch between. */
    val key: Pair<Int, Int>? = null, val variant: Int = 0, val variantCount: Int = 1,
    /** Caption under the drawing: its text and the box it's drawn in (inches; height 0 = no caption). */
    val text: String = "", val captionX: Double = 0.0, val captionY: Double = 0.0, val captionWidth: Double = 0.0, val captionHeight: Double = 0.0,
) {
    /** Whether the point (inches) is on this drawing or its caption, for taps. */
    fun contains(px: Double, pointY: Double) = px in x..(x + width) && pointY in y..(y + height) ||
        (captionHeight > 0 && px in captionX..(captionX + captionWidth) && pointY in captionY..(captionY + captionHeight))
}

/** One printed page and the sentence drawings on it. */
data class SsPage(val paper: PaperSize, val placements: List<PagePlacement>)

/**
 * Flows sentence drawings onto printer pages the way sitelen sitelen is written by hand: sentences run
 * top to bottom in a column, columns run left to right, and a full page starts a new page.
 *
 * A line break in the text is a hard break: the next paragraph always starts at the top of a new column.
 */
object SsPageLayout {
    /** Blank border on every side of the page, inches: the same on every sheet and orientation, never scaled. */
    const val MARGIN_IN = 0.5
    /** Space between columns, inches. */
    const val GUTTER_IN = 0.3
    /** Space between sentences in a column, inches. */
    const val SENTENCE_GAP_IN = 0.15
    /** Columns on a portrait sheet at the default column width; that width is kept when the sheet turns. */
    const val COLUMNS = 4
    /** Narrowest column-width setting accepted, as a share of the default width (room for [EXTRA_THIN_COLUMNS]). */
    const val MIN_COLUMN_SCALE = 0.35
    /** The share of the default width where the thin end of the column choices starts, before [EXTRA_THIN_COLUMNS]. */
    const val THIN_COLUMN_SCALE = 0.6
    /** Extra column counts offered past [THIN_COLUMN_SCALE] at the thin end. */
    const val EXTRA_THIN_COLUMNS = 2
    /** Widest column-width setting, as a share of the default width. */
    const val MAX_COLUMN_SCALE = 1.6
    /** Space between a drawing and its caption, inches. */
    const val CAPTION_GAP_IN = 0.01

    /** Width of one column when [paper]'s width is split into [columns], inches. */
    fun columnWidth(paper: PaperSize, columns: Int = COLUMNS): Double =
        (paper.widthIn - 2 * MARGIN_IN - (columns - 1) * GUTTER_IN) / columns

    /**
     * The column width for [paper] at [scale]: the sheet's portrait column width (the original default, the same
     * in landscape) times [scale], kept between the narrowest setting and the page's usable width.
     */
    fun targetColumnWidth(paper: PaperSize, scale: Double = 1.0): Double {
        val usable = paper.widthIn - 2 * MARGIN_IN
        return (columnWidth(paper.sheet) * scale.coerceIn(MIN_COLUMN_SCALE, MAX_COLUMN_SCALE)).coerceAtMost(usable)
    }

    /**
     * The column counts the width setting can give on [paper], fewest (widest) first: from the widest setting to
     * [EXTRA_THIN_COLUMNS] past the count at [THIN_COLUMN_SCALE].
     */
    fun columnChoices(paper: PaperSize): IntRange =
        columnsFor(paper, targetColumnWidth(paper, MAX_COLUMN_SCALE))..
            (columnsFor(paper, targetColumnWidth(paper, THIN_COLUMN_SCALE)) + EXTRA_THIN_COLUMNS)

    /** The column-width setting that gives exactly [columns] on [paper] (their width over the sheet's default width). */
    fun scaleFor(paper: PaperSize, columns: Int): Double = columnWidth(paper, columns) / columnWidth(paper.sheet)

    /** How many columns fill [paper]'s width (inside the margins) best at about [columnWidth] each: the nearest count, at least one. */
    fun columnsFor(paper: PaperSize, columnWidth: Double): Int {
        val usable = paper.widthIn - 2 * MARGIN_IN
        return max(1, ((usable + GUTTER_IN) / (columnWidth + GUTTER_IN)).roundToInt())
    }

    /**
     * Flows plain drawings (one list per paragraph) onto pages; [layoutSentences] does the same with captions and tap info.
     */
    fun layout(
        paragraphs: List<List<SsPicture>>,
        paper: PaperSize = PaperSize.LETTER,
        columnScale: Double = 1.0,
    ): List<SsPage> = layoutSentences(paragraphs.map { paragraph -> paragraph.map { SsSentencePic(it, -1 to -1, 0, 1) } }, paper, columnScale)

    /**
     * [paragraphs]: one list of sentence pictures per line of text.
     * [columnScale]: the column width as a share of the sheet's default (portrait) column width. It sets how many
     * columns go across; they then fill the page exactly inside its [MARGIN_IN] margins, so every sheet and
     * orientation has the same margins, and a landscape sheet gets more columns rather than wider ones.
     * [captionHeight]: height in inches of the caption for a sentence set in a column this wide (0 = none).
     */
    fun layoutSentences(
        paragraphs: List<List<SsSentencePic>>,
        paper: PaperSize = PaperSize.LETTER,
        columnScale: Double = 1.0,
        captionHeight: (SsSentencePic, Double) -> Double = { _, _ -> 0.0 },
    ): List<SsPage> {
        val columns = columnsFor(paper, targetColumnWidth(paper, columnScale))
        val columnWidthIn = columnWidth(paper, columns) // the columns share the width inside the margins exactly
        val left = MARGIN_IN
        val columnHeightIn = paper.heightIn - 2 * MARGIN_IN
        val pages = mutableListOf<SsPage>()
        var current = mutableListOf<PagePlacement>()
        var column = 0
        var y = 0.0 // used height of the current column

        fun nextColumn() {
            column++; y = 0.0
            if (column >= columns) {
                pages += SsPage(paper, current); current = mutableListOf(); column = 0
            }
        }

        for (para in paragraphs) {
            if (para.isEmpty()) continue
            if (y > 0.0) nextColumn() // line break: start a fresh column
            for (sentence in para) {
                val picture = sentence.picture
                if (picture.viewWidth <= 0 || picture.viewHeight <= 0) continue
                val captionHeightIn = captionHeight(sentence, columnWidthIn).coerceIn(0.0, columnHeightIn / 2)
                val captionGap = if (captionHeightIn > 0) CAPTION_GAP_IN else 0.0
                // fill the column width; a sentence taller than a whole column is shrunk to fit it
                val scale = min(columnWidthIn / picture.viewWidth, (columnHeightIn - captionHeightIn - captionGap) / picture.viewHeight)
                val width = picture.viewWidth * scale
                val height = picture.viewHeight * scale
                val total = height + captionGap + captionHeightIn
                val needed = if (y > 0.0) SENTENCE_GAP_IN + total else total
                if (y > 0.0 && y + needed > columnHeightIn) nextColumn()
                val top = if (y > 0.0) y + SENTENCE_GAP_IN else 0.0
                val columnX = left + column * (columnWidthIn + GUTTER_IN)
                val x = columnX + (columnWidthIn - width) / 2
                current += PagePlacement(
                    picture, x, MARGIN_IN + top, width, height, sentence.key, sentence.variant, sentence.variantCount,
                    sentence.text, columnX, MARGIN_IN + top + height + captionGap, columnWidthIn, captionHeightIn,
                )
                y = top + total
            }
        }
        if (current.isNotEmpty()) pages += SsPage(paper, current)
        return pages
    }
}

/** The page (index) and sentence under a point given in inches on that page, if any. */
fun SsPage.sentenceAt(xInches: Double, yInches: Double): PagePlacement? = placements.firstOrNull { it.contains(xInches, yInches) }

/** A rectangle on a page, in inches. */
data class InchRect(val x: Double, val y: Double, val width: Double, val height: Double)

/** How a page is framed: the whole sheet of paper, or cropped to just the drawings on it. */
enum class SsFrame { FIT, FULL_PAGE }

/** The part of the page to show for [frame]. FIT keeps a small margin around the drawings. */
fun SsPage.viewport(frame: SsFrame, marginIn: Double = 0.2): InchRect {
    if (frame == SsFrame.FULL_PAGE || placements.isEmpty()) return InchRect(0.0, 0.0, paper.widthIn, paper.heightIn)
    val x0 = placements.minOf { if (it.captionHeight > 0) minOf(it.x, it.captionX) else it.x } - marginIn
    val y0 = placements.minOf { it.y } - marginIn
    val x1 = placements.maxOf { if (it.captionHeight > 0) maxOf(it.x + it.width, it.captionX + it.captionWidth) else it.x + it.width } + marginIn
    val y1 = placements.maxOf { maxOf(it.y + it.height, it.captionY + it.captionHeight) } + marginIn
    return InchRect(x0, y0, x1 - x0, y1 - y0)
}
