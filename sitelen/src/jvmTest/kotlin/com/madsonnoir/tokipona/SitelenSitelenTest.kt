package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.glyphs.sitelensitelen.DrawOp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPageLayout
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
        val s = SsParser(words).parse("mi olin e sina.").single()
        // "mi olin" stays one block (no li box), then the e container around "sina"
        assertEquals(listOf(PartKind.SUBJECT, PartKind.OBJECT_MARKER, PartKind.PUNCTUATION), s.parts.map { it.kind })
        assertEquals(listOf("mi", "olin"), s.parts[0].tokens)
        assertEquals("e", s.parts[1].separator)
    }

    @Test fun namesBecomeCartouchesEvenInAddresses() {
        val s = SsParser(words).parse("jan Sala o, sina pona!").single()
        val address = s.parts.first()
        assertEquals(PartKind.ADDRESS, address.kind)
        val cartouche = address.parts!!.single { it.separator == "cartouche" }
        assertEquals(listOf("sa", "la"), cartouche.tokens)
    }

    @Test fun layoutProducesOneCompoundPerPunctuatedChunk() {
        val parser = SsParser(words)
        val s = parser.parse("tenpo pini la mi moku e kili.").single()
        val compounds = layoutSentence(SsLayoutEngine(), s)
        assertTrue(compounds.isNotEmpty())
        assertTrue(compounds.all { it.size.width > 0 && it.size.height > 0 })
    }

    @Test fun unknownWordsAreReported() {
        val parser = SsParser(words)
        parser.parse("mi olin e xyz.")
        assertTrue(ParseNote.SpelledOut("xyz") in parser.warnings)
    }

    @Test fun rendererEmitsLiRectangle() {
        val s = SsParser(words).parse("jan pona li pona.").single()
        val pic = com.madsonnoir.tokipona.glyphs.sitelensitelen.SsRenderer().render(layoutSentence(SsLayoutEngine(), s))
        assertTrue(pic.ops.any { it is DrawOp.RoundRect })
        assertTrue(pic.ops.any { it is DrawOp.Symbol && it.id == "tp-wg-jan" })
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
        val s = SsParser(words).parse("ona li toki e ni: mi pona.").single()
        val e = s.parts.single { it.separator == "e" }
        assertEquals(listOf("ni"), e.parts!!.first().tokens)
        assertTrue(e.parts.any { it.tokens == listOf("mi", "pona") })
    }

    @Test fun forbiddenNameSyllablesAreReplaced() {
        val p = SsParser(words)
        val s = p.parse("jan Tina li pona.").single()
        assertEquals(listOf("te", "na"), s.parts.first().parts!!.single { it.separator == "cartouche" }.tokens)
        assertTrue(p.warnings.any { it is ParseNote.SyllableSwapped && it.from.startsWith("ti") })
    }

    @Test fun nameInsideObjectStaysInOneContainer() {
        val s = SsParser(words).parse("jan Jame li olin e jan Anjela.").single()
        val e = s.parts.single { it.separator == "e" }
        // one e around the whole phrase; the pieces inside carry no separator of their own
        assertTrue(e.parts!!.none { it.separator == "e" })
        assertEquals(listOf("an", "je", "la"), e.parts.single { it.separator == "cartouche" }.tokens)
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

    @Test fun landscapeColumnsAreWider() {
        assertTrue(SsPageLayout.columnWidth(PaperSize.LETTER_LANDSCAPE) > SsPageLayout.columnWidth(PaperSize.LETTER))
        assertTrue(SsPageLayout.columnWidth(PaperSize.A4_LANDSCAPE) > SsPageLayout.columnWidth(PaperSize.A4))
    }
}
