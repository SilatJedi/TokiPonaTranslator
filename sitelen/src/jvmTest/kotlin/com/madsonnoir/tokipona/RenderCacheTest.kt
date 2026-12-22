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
        val document = doc()
        val first = document.paragraphs(emptyMap())
        val again = document.paragraphs(emptyMap())
        first.flatten().zip(again.flatten()).forEach { (firstPicture, secondPicture) -> assertSame(firstPicture.picture, secondPicture.picture, "sentence ${firstPicture.key} was drawn twice") }
    }

    @Test
    fun aTapRedrawsOnlyTheTappedSentence() {
        val document = doc()
        val before = document.paragraphs(emptyMap()).flatten()
        val after = document.paragraphs(mapOf((0 to 0) to 1)).flatten()
        assertNotSame(before.first().picture, after.first().picture, "the tapped sentence gets its new layout")
        before.drop(1).zip(after.drop(1)).forEach { (firstPicture, secondPicture) -> assertSame(firstPicture.picture, secondPicture.picture, "untouched sentence ${firstPicture.key} was redrawn") }
    }

    @Test
    fun renderingFromSeveralThreadsAtOnceIsSafe() {
        val document = doc()
        val expected = glyphs.document(
            "jan Jame li olin e jan Anjela. mi wile moku e mulapisu. o pana e tenpo lili mi mute luka luka.\n" +
                "sina moku kepeken ilo lon tomo. soweli lili li lape lon tomo mi.",
        ).paragraphs(mapOf((0 to 0) to 2)).flatten().map { it.picture }
        val errors = mutableListOf<Throwable>()
        val threads = (1..4).map { thread ->
            Thread {
                runCatching { repeat(10) { round -> document.paragraphs(mapOf((0 to 0) to 2, (thread % 2 to 1) to round)) } }
                    .onFailure { synchronized(errors) { errors += it } }
            }
        }
        threads.forEach { it.start() }; threads.forEach { it.join() }
        assertTrue(errors.isEmpty(), "rendering failed on a thread: ${errors.firstOrNull()}")
        // and the drawings match a single-threaded render
        assertEquals(expected, document.paragraphs(mapOf((0 to 0) to 2)).flatten().map { it.picture })
    }

    @Test fun variantDrawingsMatchThePageAndAreCached() {
        val document = doc()
        val key = document.sentences.flatten().first { it.count > 1 }.key
        val picked = document.paragraphs(mapOf(key to 1)).flatten().first { it.key == key }.picture
        assertSame(picked, document.variant(key, 1), "the picker shows the same drawing the page uses")
        assertSame(document.variant(key, 1), document.variant(key, 1 + document.variantCount(key)), "variants wrap around")
        assertEquals(null, document.variant(99 to 99, 0))
        assertTrue(document.text(key).isNotBlank())
    }

    @Test fun strokeScaleThickensOrThinsLinesWithinLimits() {
        val defaults = RenderConfig.DEFAULT
        assertEquals(defaults.strokeDivisor / 1.5, defaults.withStrokeScale(1.5).strokeDivisor, 1e-9)
        assertEquals(defaults.minStrokePx * 0.5f, defaults.withStrokeScale(0.5).minStrokePx, 1e-6f)
        assertEquals(defaults.withStrokeScale(RenderConfig.MAX_STROKE_SCALE), defaults.withStrokeScale(9.0)) // capped
        assertEquals(defaults.withStrokeScale(RenderConfig.MIN_STROKE_SCALE), defaults.withStrokeScale(0.0))
        assertEquals(defaults, defaults.withStrokeScale(1.0))
    }
}
