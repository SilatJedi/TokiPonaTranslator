package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.min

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
    val pic: SsPicture,
    /** Left edge. */
    val x: Double,
    /** Top edge. */
    val y: Double,
    /** Width. */
    val w: Double,
    /** Height. */
    val h: Double,
    /** Which sentence this is, (paragraph, sentence), and how many layouts it can switch between. */
    val key: Pair<Int, Int>? = null, val variant: Int = 0, val variantCount: Int = 1,
    /** Caption under the drawing: its text and the box it's drawn in (inches; height 0 = no caption). */
    val text: String = "", val capX: Double = 0.0, val capY: Double = 0.0, val capW: Double = 0.0, val capH: Double = 0.0,
) {
    /** Whether the point (inches) is on this drawing or its caption, for taps. */
    fun contains(px: Double, py: Double) = px in x..(x + w) && py in y..(y + h) ||
        (capH > 0 && px in capX..(capX + capW) && py in capY..(capY + capH))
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
    /** Blank border around the page, inches. */
    const val MARGIN_IN = 0.5
    /** Space between columns, inches. */
    const val GUTTER_IN = 0.3
    /** Space between sentences in a column, inches. */
    const val SENTENCE_GAP_IN = 0.15
    /** Columns per page. */
    const val COLUMNS = 4
    /** Space between a drawing and its caption, inches. */
    const val CAPTION_GAP_IN = 0.01

    /** Width of one column on [paper], inches. */
    fun columnWidth(paper: PaperSize, columns: Int = COLUMNS): Double =
        (paper.widthIn - 2 * MARGIN_IN - (columns - 1) * GUTTER_IN) / columns

    /**
     * Flows plain drawings (one list per paragraph) onto pages; [layoutSentences] does the same with captions and tap info.
     */
    fun layout(
        paragraphs: List<List<SsPicture>>,
        paper: PaperSize = PaperSize.LETTER,
        columns: Int = COLUMNS,
    ): List<SsPage> = layoutSentences(paragraphs.map { p -> p.map { SsSentencePic(it, -1 to -1, 0, 1) } }, paper, columns)

    /**
     * [paragraphs]: one list of sentence pictures per line of text.
     * [captionHeight]: height in inches of the caption for a sentence set in a column this wide (0 = none).
     */
    fun layoutSentences(
        paragraphs: List<List<SsSentencePic>>,
        paper: PaperSize = PaperSize.LETTER,
        columns: Int = COLUMNS,
        captionHeight: (SsSentencePic, Double) -> Double = { _, _ -> 0.0 },
    ): List<SsPage> {
        val colW = columnWidth(paper, columns)
        val colH = paper.heightIn - 2 * MARGIN_IN
        val pages = mutableListOf<SsPage>()
        var current = mutableListOf<PagePlacement>()
        var col = 0
        var y = 0.0 // used height of the current column

        fun nextColumn() {
            col++; y = 0.0
            if (col >= columns) {
                pages += SsPage(paper, current); current = mutableListOf(); col = 0
            }
        }

        for (para in paragraphs) {
            if (para.isEmpty()) continue
            if (y > 0.0) nextColumn() // line break: start a fresh column
            for (sp in para) {
                val pic = sp.pic
                if (pic.viewW <= 0 || pic.viewH <= 0) continue
                val capH = captionHeight(sp, colW).coerceIn(0.0, colH / 2)
                val capGap = if (capH > 0) CAPTION_GAP_IN else 0.0
                // fill the column width; a sentence taller than a whole column is shrunk to fit it
                val k = min(colW / pic.viewW, (colH - capH - capGap) / pic.viewH)
                val w = pic.viewW * k
                val h = pic.viewH * k
                val total = h + capGap + capH
                val needed = if (y > 0.0) SENTENCE_GAP_IN + total else total
                if (y > 0.0 && y + needed > colH) nextColumn()
                val top = if (y > 0.0) y + SENTENCE_GAP_IN else 0.0
                val colX = MARGIN_IN + col * (colW + GUTTER_IN)
                val x = colX + (colW - w) / 2
                current += PagePlacement(
                    pic, x, MARGIN_IN + top, w, h, sp.key, sp.variant, sp.variantCount,
                    sp.text, colX, MARGIN_IN + top + h + capGap, colW, capH,
                )
                y = top + total
            }
        }
        if (current.isNotEmpty()) pages += SsPage(paper, current)
        return pages
    }
}

/** The page (index) and sentence under a point given in inches on that page, if any. */
fun SsPage.sentenceAt(xIn: Double, yIn: Double): PagePlacement? = placements.firstOrNull { it.contains(xIn, yIn) }

/** A rectangle on a page, in inches. */
data class InchRect(val x: Double, val y: Double, val w: Double, val h: Double)

/** How a page is framed: the whole sheet of paper, or cropped to just the drawings on it. */
enum class SsFrame { FIT, FULL_PAGE }

/** The part of the page to show for [frame]. FIT keeps a small margin around the drawings. */
fun SsPage.viewport(frame: SsFrame, marginIn: Double = 0.2): InchRect {
    if (frame == SsFrame.FULL_PAGE || placements.isEmpty()) return InchRect(0.0, 0.0, paper.widthIn, paper.heightIn)
    val x0 = placements.minOf { if (it.capH > 0) minOf(it.x, it.capX) else it.x } - marginIn
    val y0 = placements.minOf { it.y } - marginIn
    val x1 = placements.maxOf { if (it.capH > 0) maxOf(it.x + it.w, it.capX + it.capW) else it.x + it.w } + marginIn
    val y1 = placements.maxOf { maxOf(it.y + it.h, it.capY + it.capH) } + marginIn
    return InchRect(x0, y0, x1 - x0, y1 - y0)
}
