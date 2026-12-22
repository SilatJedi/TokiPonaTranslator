package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.glyphs.sitelensitelen.SettingsStore
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorMath
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSetStore
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFill
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphGroup
import com.madsonnoir.tokipona.glyphs.sitelensitelen.ssGlyphGroup
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.fillRegions
import com.madsonnoir.tokipona.glyphs.sitelensitelen.migrate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Color sets: paint-bucket areas, pouring and erasing, how a set is written down, and how any number are kept. */
class SsColorsTest {
    /** The sprites, loaded once. */
    private val glyphs by lazy { SsGlyphs.parse(AppFiles.file("sitelen_sitelen.txt").readText()) }

    /** A settings store backed by a map, like the app's, but in memory. */
    private class MapSettings : SettingsStore {
        val values = HashMap<String, String>()
        override fun load(key: String) = values[key]
        override fun save(key: String, value: String) { values[key] = value }
    }

    // points in sina (as fractions of its viewBox): its round outline, the face, an eye, and the mouth
    private val sinaOutline = 0.1125 to 0.625
    private val sinaFace = 0.3125 to 0.425
    private val sinaRight = 0.6125 to 0.675
    private val sinaLeft = 0.35 to 0.7

    @Test fun linesInsideAWhiteShapeSplitItIntoSeparateAreas() {
        // sina is one white shape, but its inner lines make four areas, like a coloring book
        assertEquals(1, glyphs.fillRegions("tp-wg-sina").size)
        assertEquals(4, glyphs.bucket.areaCount("tp-wg-sina"))
        val areas = listOf(sinaOutline, sinaFace, sinaRight, sinaLeft).map { (x, y) -> assertNotNull(glyphs.bucket.areaAt("tp-wg-sina", x, y)) }
        assertEquals(4, areas.toSet().size)
        // every glyph with white in it has somewhere to pour
        for (id in glyphs.symbols.keys) if (glyphs.fillRegions(id).isNotEmpty()) assertTrue(glyphs.bucket.areaCount(id) > 0, id)
    }

    @Test fun pouringOutsideTheGlyphOrOnALineDoesNothing() {
        assertNotNull(glyphs.bucket.areaAt("tp-c-cartouche", 0.5, 0.5))
        assertNull(glyphs.bucket.areaAt("tp-c-cartouche", 0.01, 0.01)) // the corner of the box, outside the cartouche
        assertNull(glyphs.bucket.areaAt("tp-c-cartouche", 0.5, 2.0)) // off the glyph
        val set = SsColorSet("t")
        assertEquals(set, set.pour(glyphs.bucket, "tp-c-cartouche", 0.01, 0.01, 0xFFFF0000))
        // somewhere along a line across the middle of sina there's ink, and pouring there changes nothing
        val onInk = (0 until 200).map { it / 200.0 }.first { glyphs.bucket.areaAt("tp-wg-sina", it, 0.6) == null && it > 0.2 }
        assertEquals(set, set.pour(glyphs.bucket, "tp-wg-sina", onInk, 0.6, 0xFFFF0000))
    }

    @Test fun aPourFillsItsAreaAndReplacesWhatWasThere() {
        val bucket = glyphs.bucket
        var set = SsColorSet("Spring")
        set = set.pour(bucket, "tp-wg-sina", sinaFace.first, sinaFace.second, 0xFFFF0000)
        set = set.pour(bucket, "tp-wg-sina", sinaRight.first, sinaRight.second, 0xFF00FF00)
        assertEquals(2, set.fillsFor("tp-wg-sina").size)
        // pouring blue anywhere else in the face replaces the red there, and leaves the eye alone
        val elsewhereInFace = (0 until 200).map { it / 200.0 }.first { x ->
            bucket.areaAt("tp-wg-sina", x, 0.38) == bucket.areaAt("tp-wg-sina", sinaFace.first, sinaFace.second) && kotlin.math.abs(x - sinaFace.first) > 0.05
        }
        set = set.pour(bucket, "tp-wg-sina", elsewhereInFace, 0.38, 0xFF0000FF)
        assertEquals(listOf(0xFF00FF00, 0xFF0000FF), set.fillsFor("tp-wg-sina").map { it.color })
        // the eraser empties an area back to white
        set = set.pour(bucket, "tp-wg-sina", sinaRight.first, sinaRight.second, null)
        assertEquals(listOf(0xFF0000FF), set.fillsFor("tp-wg-sina").map { it.color })
        set = set.withoutFills("tp-wg-sina")
        assertTrue(set.fills.isEmpty())
    }

    @Test fun containerVersionsShareTheirFills() {
        val set = SsColorSet("t").pour(glyphs.bucket, "tp-c-cartouche", 0.5, 0.5, 0xFFFF0000)
        assertEquals(set.fillsFor("tp-c-cartouche"), set.fillsFor("tp-c-cartouche-tall"))
        assertEquals(set.fillsFor("tp-c-cartouche"), set.fillsFor("tp-c-cartouche-wide"))
        // the same pour point lands in an area of the tall and wide versions too
        assertNotNull(glyphs.bucket.areaAt("tp-c-cartouche-tall", 0.5, 0.5))
        assertNotNull(glyphs.bucket.areaAt("tp-c-cartouche-wide", 0.5, 0.5))
    }

    @Test fun anAreasShapeCoversItAndStaysInsideTheGlyph() {
        val symbol = glyphs.symbols.getValue("tp-wg-sina")
        val area = glyphs.bucket.areaAt("tp-wg-sina", sinaFace.first, sinaFace.second)!!
        val rectangles = glyphs.bucket.shape("tp-wg-sina", area)
        assertTrue(rectangles.isNotEmpty())
        val px = symbol.viewBoxX + sinaFace.first * symbol.viewBoxWidth; val py = symbol.viewBoxY + sinaFace.second * symbol.viewBoxHeight
        assertTrue(rectangles.any { px >= it[0] && px <= it[2] && py >= it[1] && py <= it[3] }, "the pour point is covered")
        for (r in rectangles) {
            assertTrue(r[0] >= symbol.viewBoxX - 1e-6 && r[2] <= symbol.viewBoxX + symbol.viewBoxWidth + 1e-6)
            assertTrue(r[1] >= symbol.viewBoxY - 1e-6 && r[3] <= symbol.viewBoxY + symbol.viewBoxHeight + 1e-6)
        }
        // the face's shape doesn't reach the eye's middle (another area)
        val ex = symbol.viewBoxX + sinaRight.first * symbol.viewBoxWidth; val ey = symbol.viewBoxY + sinaRight.second * symbol.viewBoxHeight
        assertTrue(rectangles.none { ex >= it[0] && ex <= it[2] && ey >= it[1] && ey <= it[3] })
    }

    @Test fun aSetSurvivesBeingWrittenAndReadBack() {
        val set = SsColorSet(
            "Spring | colors = 2",
            mapOf("tp-wg-sina" to listOf(SsFill(0.3125, 0.425, 0xFFF2C14E), SsFill(0.0001, 1.0, 0x804E9AF2)), "tp-c-li" to listOf(SsFill(0.5, 0.5, 0xFF000000))),
        )
        val text = set.encode()
        assertTrue(text.startsWith(SsColorSet.HEADER))
        assertTrue("tp-wg-sina|0.3125,0.425=FFF2C14E" in text)
        assertEquals(set, SsColorSet.decode(text))
        assertEquals("one line", SsColorSet.decode(SsColorSet("one\nline").encode()).name)
    }

    @Test fun setsFromTheFirstFormatBecomeBucketFills() {
        // version 1 colored whole white shapes by number: sina's only shape, cartouche's only shape
        val old = "# sitelen sitelen colors 1\nname=Old\ntp-wg-sina|0=FFFF0000\ntp-c-cartouche|0=FF00FF00\n"
        val decoded = SsColorSet.decode(old)
        assertEquals("Old", decoded.name)
        assertEquals(mapOf(0 to 0xFFFF0000), decoded.shapeFills["tp-wg-sina"])
        assertEquals(decoded, SsColorSet.decode(decoded.encode())) // kept until migrated
        val migrated = decoded.migrate(glyphs, glyphs.bucket)
        assertTrue(migrated.shapeFills.isEmpty())
        // the pour point is inside the shape, in an area that shows white
        val fill = migrated.fillsFor("tp-wg-sina").single()
        assertEquals(0xFFFF0000, fill.color)
        assertNotNull(glyphs.bucket.areaAt("tp-wg-sina", fill.x, fill.y))
        assertEquals(0xFF00FF00, migrated.fillsFor("tp-c-cartouche").single().color)
    }

    @Test fun anyNumberOfSetsAreKeptAndLargeSetsAreSplit() {
        val settings = MapSettings()
        val store = SsColorSetStore(settings)
        // a set with a fill in every area of every glyph: far longer than one stored value may be
        val fills = glyphs.symbols.keys.associateWith { id -> (0 until 40).map { SsFill(it / 40.0, 0.5, 0xFF000000L + it) } }
        val big = SsColorSet("Everything", fills)
        assertTrue(big.encode().length > SsColorSetStore.PART_LENGTH * 2)
        val bigId = store.save(big)
        val ids = (1..50).map { store.save(SsColorSet("Set $it", mapOf("tp-wg-moku" to listOf(SsFill(0.5, 0.5, 0xFF00FF00L + it))))) }
        assertTrue(settings.values.values.all { it.length <= SsColorSetStore.PART_LENGTH })
        val all = SsColorSetStore(settings).all()
        assertEquals(listOf(bigId) + ids, all.map { it.id })
        assertEquals(big, all.first().set)
        assertEquals("Set 50", all.last().set.name)

        // saving under an id replaces that set; a shorter set leaves no stale parts behind
        store.save(SsColorSet("Small"), bigId)
        assertEquals(SsColorSet("Small"), store.all().first { it.id == bigId }.set)
        store.delete(ids[0])
        assertEquals(50, store.all().size)
        assertTrue(store.all().none { it.id == ids[0] })
        assertNotEquals(ids[1], store.save(SsColorSet("New"))) // ids aren't reused while their set exists
    }

    @Test fun theCloudAndTheLiBoxAreFilledWhole() {
        var set = SsColorSet("t")
        // the cloud has no glyph art: a pour anywhere fills it, and the eraser empties it
        set = set.pour(glyphs.bucket, SsColorSet.CLOUD, 0.1, 0.9, 0xFFFF0000)
        assertEquals(0xFFFF0000, set.wholeFill(SsColorSet.CLOUD))
        set = set.pour(glyphs.bucket, SsColorSet.CLOUD, 0.5, 0.5, 0xFF00FF00)
        assertEquals(listOf(0xFF00FF00), set.fillsFor(SsColorSet.CLOUD).map { it.color })
        set = set.pour(glyphs.bucket, SsColorSet.CLOUD, 0.5, 0.5, null)
        assertNull(set.wholeFill(SsColorSet.CLOUD))
        // the li box is colored by whatever was poured into the li glyph (any of its versions)
        assertNull(set.wholeFill(SsColorSet.LI_BOX))
        set = set.pour(glyphs.bucket, "tp-c-li-wide", 0.5, 0.5, 0xFF0000FF)
        assertEquals(0xFF0000FF, set.wholeFill(SsColorSet.LI_BOX))
        assertEquals(set, SsColorSet.decode(set.encode()))
    }

    @Test fun colorsConvertBetweenHsvRgbAndHex() {
        assertEquals(0xFFFF0000, SsColorMath.fromHsv(0.0, 1.0, 1.0))
        assertEquals(0xFF00FF00, SsColorMath.fromHsv(120.0, 1.0, 1.0))
        assertEquals(0xFF0000FF, SsColorMath.fromHsv(240.0, 1.0, 1.0))
        assertEquals(0xFFFFFFFF, SsColorMath.fromHsv(77.0, 0.0, 1.0))
        assertEquals(0xFF000000, SsColorMath.fromHsv(200.0, 1.0, 0.0))
        assertEquals(0xFFFF0000, SsColorMath.fromHsv(360.0, 1.0, 1.0)) // hue wraps around
        // every palette-like color survives a round trip through HSV
        for (color in listOf(0xFFE53935, 0xFF7CB342, 0xFF3949AB, 0xFF757575, 0xFFFFF9C4, 0xFF1D1D1B)) {
            val (h, sat, v) = SsColorMath.toHsv(color).toList()
            assertEquals(color, SsColorMath.fromHsv(h, sat, v), SsColorMath.toHex(color))
        }
        assertEquals("#E53935", SsColorMath.toHex(0xFFE53935))
        assertEquals(0xFFE53935, SsColorMath.parseHex("#e53935"))
        assertEquals(0xFFE53935, SsColorMath.parseHex(" E53935 "))
        assertEquals(0xFFFF0000, SsColorMath.parseHex("#f00"))
        assertNull(SsColorMath.parseHex("#12345"))
        assertNull(SsColorMath.parseHex("#GG0000"))
        assertNull(SsColorMath.parseHex(""))
    }

    @Test fun glyphsAreSortedIntoWordsSyllablesContainersAndPunctuation() {
        assertEquals(SsGlyphGroup.WORDS, ssGlyphGroup("tp-wg-jan"))
        assertEquals(SsGlyphGroup.WORDS, ssGlyphGroup("tp-wg-lape")) // starts like "la", but it's a word
        assertEquals(SsGlyphGroup.SYLLABLES, ssGlyphGroup("tp-syl-ka"))
        assertEquals(SsGlyphGroup.CONTAINERS, ssGlyphGroup("tp-c-cartouche"))
        assertEquals(SsGlyphGroup.CONTAINERS, ssGlyphGroup(SsColorSet.CLOUD))
        for (mark in listOf("period", "question", "exclamation", "comma", "colon", "la", "banner")) {
            assertEquals(SsGlyphGroup.PUNCTUATION, ssGlyphGroup("tp-wg-$mark"), mark)
        }
        assertNull(ssGlyphGroup("something-else"))
        // every glyph in the file has a group
        for (id in glyphs.symbols.keys) assertNotNull(ssGlyphGroup(id), id)
        assertEquals(listOf("Words", "Syllables", "Containers", "Punctuation"), SsGlyphGroup.entries.map { it.title })
    }
}
