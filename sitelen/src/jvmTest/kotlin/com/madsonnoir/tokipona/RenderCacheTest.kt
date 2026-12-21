package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsDocument
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Sentence drawings are cached per layout and safe to render from several threads (desktop JVM). */
class RenderCacheTest {
    init { TestDictionary.install() }

    /** The sprites, loaded once. */
    private val glyphs: SsGlyphs by lazy {
        // Gradle runs tests from the module folder
        SsGlyphs.parse(AppFiles.file("sitelen_sitelen.txt").readText())
    }

    /** A small test document. */
    private fun doc(): SsDocument = glyphs.document(
        "jan Jame li olin e jan Anjela. mi wile moku e mulapisu. o pana e tenpo lili mi mute luka luka.\n" +
            "sina moku kepeken ilo lon tomo. soweli lili li lape lon tomo mi.",
    )

    @Test
    fun theSameLayoutReusesItsDrawing() {
        val d = doc()
        val first = d.paragraphs(emptyMap())
        val again = d.paragraphs(emptyMap())
        first.flatten().zip(again.flatten()).forEach { (a, b) -> assertSame(a.pic, b.pic, "sentence ${a.key} was drawn twice") }
    }

    @Test
    fun aTapRedrawsOnlyTheTappedSentence() {
        val d = doc()
        val before = d.paragraphs(emptyMap()).flatten()
        val after = d.paragraphs(mapOf((0 to 0) to 1)).flatten()
        assertNotSame(before.first().pic, after.first().pic, "the tapped sentence gets its new layout")
        before.drop(1).zip(after.drop(1)).forEach { (a, b) -> assertSame(a.pic, b.pic, "untouched sentence ${a.key} was redrawn") }
    }

    @Test
    fun renderingFromSeveralThreadsAtOnceIsSafe() {
        val d = doc()
        val expected = glyphs.document(
            "jan Jame li olin e jan Anjela. mi wile moku e mulapisu. o pana e tenpo lili mi mute luka luka.\n" +
                "sina moku kepeken ilo lon tomo. soweli lili li lape lon tomo mi.",
        ).paragraphs(mapOf((0 to 0) to 2)).flatten().map { it.pic }
        val errors = mutableListOf<Throwable>()
        val threads = (1..4).map { k ->
            Thread {
                runCatching { repeat(10) { r -> d.paragraphs(mapOf((0 to 0) to 2, (k % 2 to 1) to r)) } }
                    .onFailure { synchronized(errors) { errors += it } }
            }
        }
        threads.forEach { it.start() }; threads.forEach { it.join() }
        assertTrue(errors.isEmpty(), "rendering failed on a thread: ${errors.firstOrNull()}")
        // and the drawings match a single-threaded render
        assertEquals(expected, d.paragraphs(mapOf((0 to 0) to 2)).flatten().map { it.pic })
    }

    @Test fun variantDrawingsMatchThePageAndAreCached() {
        val d = doc()
        val key = d.sentences.flatten().first { it.count > 1 }.key
        val picked = d.paragraphs(mapOf(key to 1)).flatten().first { it.key == key }.pic
        assertSame(picked, d.variant(key, 1), "the picker shows the same drawing the page uses")
        assertSame(d.variant(key, 1), d.variant(key, 1 + d.variantCount(key)), "variants wrap around")
        assertEquals(null, d.variant(99 to 99, 0))
        assertTrue(d.text(key).isNotBlank())
    }

    @Test fun strokeScaleThickensOrThinsLinesWithinLimits() {
        val d = RenderConfig.DEFAULT
        assertEquals(d.strokeDivisor / 1.5, d.withStrokeScale(1.5).strokeDivisor, 1e-9)
        assertEquals(d.minStrokePx * 0.5f, d.withStrokeScale(0.5).minStrokePx, 1e-6f)
        assertEquals(d.withStrokeScale(RenderConfig.MAX_STROKE_SCALE), d.withStrokeScale(9.0)) // capped
        assertEquals(d.withStrokeScale(RenderConfig.MIN_STROKE_SCALE), d.withStrokeScale(0.0))
        assertEquals(d, d.withStrokeScale(1.0))
    }
}
