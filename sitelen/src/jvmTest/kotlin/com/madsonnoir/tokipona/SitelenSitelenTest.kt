package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.glyphs.sitelensitelen.DrawOp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsRenderer
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPageLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPicture
import com.madsonnoir.tokipona.glyphs.sitelensitelen.ParseNote
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PartKind
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsLayoutEngine
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsParser
import com.madsonnoir.tokipona.glyphs.sitelensitelen.layoutSentence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tests for the sitelen sitelen parser, layout and renderer. */
class SitelenSitelenTest {
    init { TestDictionary.install() }

    /** Words that have glyphs. */
    private val words = com.madsonnoir.tokipona.core.Lexicon.PU_ORDER.toSet()

    @Test fun parsesContainers() {
        val sentence = SsParser(words).parse("mi olin e sina.").single()
        // "mi olin" stays one block (no li box), then the e container around "sina"
        assertEquals(listOf(PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PUNCTUATION), sentence.parts.map { it.kind })
        assertEquals(listOf("mi", "olin"), sentence.parts[0].tokens)
        assertEquals("e", sentence.parts[1].separator)
    }

    @Test fun namesBecomeCartouchesEvenInAddresses() {
        val sentence = SsParser(words).parse("jan Sala o, sina pona!").single()
        val address = sentence.parts.first()
        assertEquals(PartKind.ADDRESS, address.kind)
        val cartouche = address.parts!!.single { it.separator == "cartouche" }
        assertEquals(listOf("sa", "la"), cartouche.tokens)
    }

    @Test fun layoutProducesOneCompoundPerPunctuatedChunk() {
        val parser = SsParser(words)
        val sentence = parser.parse("tenpo pini la mi moku e kili.").single()
        val compounds = layoutSentence(SsLayoutEngine(), sentence)
        assertTrue(compounds.isNotEmpty())
        assertTrue(compounds.all { it.size.width > 0 && it.size.height > 0 })
    }

    @Test fun unknownWordsAreReported() {
        val parser = SsParser(words)
        parser.parse("mi olin e xyz.")
        assertTrue(ParseNote.SpelledOut("xyz") in parser.warnings)
    }

    @Test fun rendererEmitsLiRectangle() {
        val sentence = SsParser(words).parse("jan pona li pona.").single()
        val picture = com.madsonnoir.tokipona.glyphs.sitelensitelen.SsRenderer().render(layoutSentence(SsLayoutEngine(), sentence))
        assertTrue(picture.drawOps.any { it is DrawOp.RoundRect })
        assertTrue(picture.drawOps.any { it is DrawOp.Symbol && it.id == "tp-wg-jan" })
    }

    @Test fun spelledOutWordsGetACloudOrACapsule() {
        val compounds = layoutSentence(SsLayoutEngine(), SsParser(words).parse("jan li moku e glorbs.").single())
        val cloud = SsRenderer().render(compounds).drawOps
        assertEquals(1, cloud.count { it is DrawOp.Cloud })
        assertEquals(listOf(SsColorSet.LI_BOX), cloud.filterIsInstance<DrawOp.RoundRect>().map { it.colorKey })
        // a capsule is a rounded box in place of the cloud, still colored by the spelled-out word's own color
        val capsule = SsRenderer(RenderConfig(capsules = true)).render(compounds).drawOps
        assertTrue(capsule.none { it is DrawOp.Cloud })
        assertEquals(setOf(SsColorSet.LI_BOX, SsColorSet.CLOUD), capsule.filterIsInstance<DrawOp.RoundRect>().map { it.colorKey }.toSet())
        // the same glyphs in the same order, only the container differs
        assertEquals(cloud.filterIsInstance<DrawOp.Symbol>().map { it.id }, capsule.filterIsInstance<DrawOp.Symbol>().map { it.id })
    }

    /** The parsed parts of [text] as "KIND:tokens". */
    private fun kinds(text: String) = SsParser(words).parse(text).single().parts.map { "${it.kind}:${it.separator}:${it.tokens}" }

    @Test fun bareCommandGetsOContainer() {
        assertEquals("OBJECT_MARKER:o:[lape]", kinds("o lape.").first())
    }

    @Test fun miAndSinaSentencesHaveNoLiBox() {
        assertEquals(listOf("SUBJECT:null:[mi, moku]", "PUNCTUATION:null:[period]"), kinds("mi moku."))
        assertEquals("SUBJECT:null:[mi, mute]", kinds("mi mute li moku.")[0]) // explicit li untouched
    }

    @Test fun lonAndTawaAfterMiStayVerbs() {
        assertEquals("SUBJECT:null:[mi, lon, tomo]", kinds("mi lon tomo.")[0])
        assertEquals("SUBJECT:null:[mi, tawa, tomo]", kinds("mi tawa tomo tan ma.")[0])
        assertEquals("PREP_PHRASE:tan:[ma]", kinds("mi tawa tomo tan ma.")[1])
    }

    @Test fun everyLaGetsItsBar() {
        assertEquals(2, kinds("tenpo pini la mi lape la mi pilin pona.").count { it == "PUNCTUATION:null:[la]" })
    }

    @Test fun quotedSpeechNestsInsideENi() {
        val sentence = SsParser(words).parse("ona li toki e ni: mi pona.").single()
        val eContainer = sentence.parts.single { it.separator == "e" }
        assertEquals(listOf("ni"), eContainer.parts!!.first().tokens)
        assertTrue(eContainer.parts.any { it.tokens == listOf("mi", "pona") })
    }

    @Test fun forbiddenNameSyllablesAreReplaced() {
        val parser = SsParser(words)
        val sentence = parser.parse("jan Tina li pona.").single()
        assertEquals(listOf("te", "na"), sentence.parts.first().parts!!.single { it.separator == "cartouche" }.tokens)
        val swap = parser.warnings.filterIsInstance<ParseNote.SyllableSwapped>().single()
        assertEquals("ti", swap.from)
        assertEquals("te", swap.to)
    }

    @Test fun nameSyllablesThatArentTokiPonaAreDropped() {
        val parser = SsParser(words)
        val sentence = parser.parse("jan Xamu li pona.").single()
        assertEquals(listOf("mu"), sentence.parts.first().parts!!.single { it.separator == "cartouche" }.tokens)
        assertEquals("xa", parser.warnings.filterIsInstance<ParseNote.SyllableDropped>().single().syllable)
    }

    @Test fun nameInsideObjectStaysInOneContainer() {
        val sentence = SsParser(words).parse("jan Jame li olin e jan Anjela.").single()
        val eContainer = sentence.parts.single { it.separator == "e" }
        // one e around the whole phrase; the pieces inside carry no separator of their own
        assertTrue(eContainer.parts!!.none { it.separator == "e" })
        assertEquals(listOf("an", "je", "la"), eContainer.parts.single { it.separator == "cartouche" }.tokens)
    }

    @Test fun landscapeTurnsTheSheetSideways() {
        for (sheet in listOf(PaperSize.LETTER, PaperSize.A4)) {
            val wide = sheet.oriented(true)
            assertTrue(wide.landscape && wide.widthIn > wide.heightIn, "$wide")
            assertEquals(sheet.widthIn, wide.heightIn)
            assertEquals(sheet.heightIn, wide.widthIn)
            assertEquals(sheet, wide.sheet)
            assertEquals(sheet, wide.oriented(false))
        }
    }

    @Test fun landscapeKeepsTheColumnWidthAndAddsColumns() {
        for (sheet in listOf(PaperSize.LETTER, PaperSize.A4)) {
            val portraitWidth = SsPageLayout.targetColumnWidth(sheet)
            assertEquals(SsPageLayout.columnWidth(sheet), portraitWidth, 1e-9) // the original default
            assertEquals(SsPageLayout.COLUMNS, SsPageLayout.columnsFor(sheet, portraitWidth)) // portrait unchanged
            val wide = sheet.oriented(true)
            assertEquals(portraitWidth, SsPageLayout.targetColumnWidth(wide), 1e-9, "landscape keeps the width")
            assertTrue(SsPageLayout.columnsFor(wide, portraitWidth) > SsPageLayout.COLUMNS, "and fits more columns")
        }
    }

    @Test fun columnScaleChangesTheWidthWithinLimits() {
        val base = SsPageLayout.targetColumnWidth(PaperSize.LETTER)
        assertEquals(base * 1.5, SsPageLayout.targetColumnWidth(PaperSize.LETTER, 1.5), 1e-9)
        assertEquals(base * SsPageLayout.MIN_COLUMN_SCALE, SsPageLayout.targetColumnWidth(PaperSize.LETTER, 0.1), 1e-9)
        assertEquals(base * SsPageLayout.MAX_COLUMN_SCALE, SsPageLayout.targetColumnWidth(PaperSize.LETTER, 9.0), 1e-9)
        assertTrue(SsPageLayout.columnsFor(PaperSize.LETTER, SsPageLayout.targetColumnWidth(PaperSize.LETTER, 1.6)) < 4)
        assertTrue(SsPageLayout.columnsFor(PaperSize.LETTER, SsPageLayout.targetColumnWidth(PaperSize.LETTER, 0.6)) > 4)
        assertEquals(3..8, SsPageLayout.columnChoices(PaperSize.LETTER)) // up to two past the 60% count
    }

    @Test fun marginsAreHalfAnInchOnEverySheetOrientationAndWidth() {
        // tall drawings: each one fills a column, so the pages use every column
        val tall = (0 until 40).map { SsPicture(emptyList(), 0.0, 0.0, 1.0, 100.0) }
        for (paper in PaperSize.entries) for (scale in listOf(0.6, 1.0, 1.3, 1.6)) {
            val pages = SsPageLayout.layout(listOf(tall), paper, scale)
            for (page in pages.dropLast(1)) {
                val left = page.placements.minOf { it.captionX }
                val right = page.placements.maxOf { it.captionX + it.captionWidth }
                val top = page.placements.minOf { it.y }
                val bottom = page.placements.maxOf { it.y + it.height }
                val margin = SsPageLayout.MARGIN_IN
                assertEquals(margin, left, 1e-9, "left margin on $paper at $scale")
                assertEquals(margin, paper.widthIn - right, 1e-9, "right margin on $paper at $scale")
                assertEquals(margin, top, 1e-9, "top margin on $paper at $scale")
                assertEquals(margin, paper.heightIn - bottom, 1e-9, "bottom margin on $paper at $scale")
            }
        }
    }

    @Test fun everyColumnChoiceIsReachableAndDistinct() {
        for (paper in PaperSize.entries) {
            val choices = SsPageLayout.columnChoices(paper)
            assertTrue(choices.first <= SsPageLayout.columnsFor(paper, SsPageLayout.targetColumnWidth(paper)) && choices.last > choices.first, "$paper: $choices")
            for (columns in choices) {
                val scale = SsPageLayout.scaleFor(paper, columns)
                assertEquals(columns, SsPageLayout.columnsFor(paper, SsPageLayout.targetColumnWidth(paper, scale)), "$paper: $columns columns round-trips")
            }
        }
    }
}
