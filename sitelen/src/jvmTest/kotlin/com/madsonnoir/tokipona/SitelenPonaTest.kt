package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.glyphs.SitelenPona
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tests for the sitelen pona encoder and decoder. */
class SitelenPonaTest {
    init { TestDictionary.install() }

    @Test fun glyphsRoundTrip() {
        val latin = "mi olin e sina, jan Sala."
        val glyphs = SitelenPona.encode(latin)
        assertTrue(SitelenPona.containsGlyphs(glyphs))
        assertEquals(latin, SitelenPona.decode(glyphs))
    }
}
