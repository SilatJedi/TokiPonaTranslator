package com.madsonnoir.tokipona.glyphs

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PagePlacement
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SharedCache
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsSentencePic

/**
 * Captions under each sitelen sitelen sentence: the Latin text, the sitelen pona text, or both
 * and/or an English translation (top to bottom: sitelen pona, Latin, English). Sizes are in inches of paper, so captions scale with the page.
 */
class SsCaptions(
    /** Measures and lays out caption text. */
    private val measurer: TextMeasurer,
    /** The sitelen pona font, or null if it isn't loaded (no pona captions then). */
    private val ponaFont: FontFamily?,
    /** Show the Latin text. */
    val latin: Boolean,
    /** Show the sitelen pona text. */
    val pona: Boolean,
    /** Show the English translation. */
    val english: Boolean = false,
    /** toki pona sentence -> English, used when [english] is on. */
    private val translate: (String) -> String = { it },
) {
    /** Whether any caption will be drawn. */
    val enabled get() = latin || english || (pona && ponaFont != null)

    /** English translations of sentences, computed once each. */
    private val translations = SharedCache<String, String>()
    /** The English for toki pona [text] (empty if it can't be translated). */
    private fun englishOf(text: String) = translations.getOrPut(text) { runCatching { translate(text) }.getOrDefault("") }

    /** The caption lines for [text], top to bottom, each with its style at the reference size. */
    private fun lines(text: String): List<Pair<String, TextStyle>> = buildList {
        if (text.isBlank()) return@buildList
        if (pona && ponaFont != null) add(SitelenPona.encode(text) to TextStyle(fontFamily = ponaFont, fontSize = PONA_IN.sp, lineHeight = (PONA_IN * 1.25).sp))
        if (latin) add(text to TextStyle(fontSize = LATIN_IN.sp, lineHeight = (LATIN_IN * 1.3).sp, color = Color(0xFF444444)))
        if (english) englishOf(text).takeIf { it.isNotBlank() }?.let {
            add(it to TextStyle(fontSize = LATIN_IN.sp, lineHeight = (LATIN_IN * 1.3).sp, color = Color(0xFF1F4E8C), fontStyle = FontStyle.Italic))
        }
    }

    /** Lays [text] out with [style] scaled so 1 inch = [pxPerIn] px, wrapped to [widthPx]. */
    private fun measure(text: String, style: TextStyle, pxPerIn: Float, widthPx: Float): TextLayoutResult {
        val scaled = style.copy(
            fontSize = (style.fontSize.value * pxPerIn).sp,
            lineHeight = (style.lineHeight.value * pxPerIn).sp,
            textAlign = TextAlign.Center,
            // no extra leading above the first line or below the last: the caption hugs its drawing
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        )
        return measurer.measure(
            text, scaled,
            // fixed width so TextAlign.Center centers in the column, not within the text's own width
            constraints = Constraints.fixedWidth(widthPx.toInt().coerceAtLeast(1)),
            density = Density(1f),
        )
    }

    /** Caption height in inches for [sentencePicture] set in a column [columnWidth] inches wide (0 when captions are off). */
    fun height(sentencePicture: SsSentencePic, columnWidth: Double): Double {
        val parts = lines(sentencePicture.text)
        if (parts.isEmpty()) return 0.0
        return parts.sumOf { (text, style) -> measure(text, style, REF, (columnWidth * REF).toFloat()).size.height.toDouble() / REF } +
            (parts.size - 1) * LINE_GAP_IN
    }

    /**
     * Draws [placement]'s caption; [scale] is px per inch and ([offsetX], [offsetY]) the page origin in px. Lines that would be under
     * [MIN_DRAW_PX] tall are skipped: on a tiny page they'd be unreadable, and text laid out at a size of 0 throws.
     */
    fun DrawScope.draw(placement: PagePlacement, scale: Float, offsetX: Float, offsetY: Float) {
        if (placement.captionHeight <= 0 || !(scale > 0f) || !scale.isFinite()) return
        var y = offsetY + (placement.captionY * scale).toFloat()
        for ((text, style) in lines(placement.text)) {
            if (style.fontSize.value * scale < MIN_DRAW_PX) continue
            val measured = measure(text, style, scale, (placement.captionWidth * scale).toFloat())
            drawText(measured, topLeft = Offset(offsetX + (placement.captionX * scale).toFloat(), y))
            y += measured.size.height + (LINE_GAP_IN * scale).toFloat()
        }
    }

    companion object {
        /** Reference font size the styles are set at; lines are scaled from it to the paper size. */
        private const val REF = 100f
        /** Latin and English caption height, in inches. */
        const val LATIN_IN = 0.12f
        /** sitelen pona caption height, in inches. */
        const val PONA_IN = 0.2f
        /** Gap between caption lines, in inches. */
        const val LINE_GAP_IN = 0.02
        /** Smallest caption text drawn, in pixels; smaller would be unreadable (and a size of 0 is invalid). */
        private const val MIN_DRAW_PX = 1f
    }
}
