package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.glyphs.sitelensitelen.DrawOp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Per-glyph gap closing: only a glyph with a gap grows, and never through a container's edge. */
class GapClosingTest {
    init { TestDictionary.install() }

    /** The sprites, loaded once. */
    private val glyphs: SsGlyphs by lazy {
        SsGlyphs.parse(AppFiles.file("sitelen_sitelen.txt").readText())
    }

    /** Each glyph's transform with and without gap closing, for the default layout of [sentence]. */
    private fun growth(sentence: String): Map<String, Pair<Double, Double>> {
        val sentenceVariants = glyphs.document(sentence).sentences[0][0]
        val on = glyphs.render(sentenceVariants.pick(0), RenderConfig.DEFAULT).drawOps
        val off = glyphs.render(sentenceVariants.pick(0), RenderConfig(closeGaps = false)).drawOps
        return on.zip(off).mapNotNull { (withClosing, withoutClosing) ->
            if (withClosing is DrawOp.Symbol && withoutClosing is DrawOp.Symbol && withClosing.id.startsWith("tp-wg-")) {
                withClosing.id.removePrefix("tp-wg-") to (withClosing.transform.scaleX / withoutClosing.transform.scaleX to withClosing.transform.scaleY / withoutClosing.transform.scaleY)
            } else null
        }.toMap()
    }

    @Test
    fun aGlyphWithAGapGrowsToMeetTheContainerBelow() {
        // moku sits over the lon box with white between them: it stretches down to meet it
        val (_, moku) = growth("sina moku kepeken ilo lon tomo.").getValue("moku")
        assertTrue(moku > 1.05, "moku should grow downward, grew ${moku}x")
    }

    @Test
    fun glyphsInsideContainersKeepTheirPadding() {
        // tomo is inside the lon box: it never grows toward the box's walls
        assertEquals(1.0 to 1.0, growth("sina moku kepeken ilo lon tomo.").getValue("tomo"))
    }

    @Test
    fun aGlyphStopsAtANeighbouringContainersEdgeNotTheGlyphInsideIt() {
        // soweli already reaches the edge of the box beside it, so it doesn't grow into that box
        val (growthX, _) = growth("soweli lili li lape lon tomo mi.").getValue("soweli")
        assertEquals(1.0, growthX, 1e-9)
    }
}
