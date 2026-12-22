package com.madsonnoir.tokipona

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.madsonnoir.tokipona.glyphs.SitelenSitelen
import com.madsonnoir.tokipona.glyphs.SsCaptions
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.viewport
import com.madsonnoir.tokipona.glyphs.ssLayout
import java.io.File
import kotlin.test.Test

/** Drawing pages into almost no space (a window squeezed very narrow) must not crash, captions included. */
class TinyDrawTest {
    // the build passes the app's resource folder to every test task as "app.resources"
    private val glyphs by lazy { SsGlyphs.parse(File(System.getProperty("app.resources"), "sitelen_sitelen.txt").readText()) }

    @Test fun pagesWithCaptionsDrawAtTinyAndZeroSizes() {
        val measurer = TextMeasurer(
            defaultFontFamilyResolver = createFontFamilyResolver(),
            defaultDensity = Density(1f),
            defaultLayoutDirection = LayoutDirection.Ltr,
            defaultLocaleList = LocaleList("en-US"), // a fixed locale: the test needs no device setting
        )
        val captions = SsCaptions(measurer, ponaFont = null, latin = true, pona = false, english = true, translate = { "I love you." })
        val document = glyphs.document("mi olin e sina. sina pona.")
        val pages = ssLayout(document.paragraphs(emptyMap()), PaperSize.LETTER, captions)
        val bitmap = ImageBitmap(4, 4)
        for (frame in SsFrame.entries) for (size in listOf(Size(0f, 0f), Size(1f, 1f), Size(2f, 40f), Size(0.3f, 0.3f))) {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), size) {
                with(SitelenSitelen) { drawPage(pages.first(), glyphs, pages.first().viewport(frame), captions) }
            }
        }
    }
}
