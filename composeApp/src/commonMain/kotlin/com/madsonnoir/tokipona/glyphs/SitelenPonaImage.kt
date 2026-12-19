package com.madsonnoir.tokipona.glyphs

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/**
 * Draws toki pona as sitelen pona glyphs into a bitmap, using the app's bundled font, so the
 * message can be sent as a picture. (As text, the glyphs only render where the font is installed.)
 */
object SitelenPonaImage {
    /** Draws [tokiPona] in [font], wrapped to [widthPx], one glyph about [glyphPx] tall, on a white background. */
    fun render(
        tokiPona: String,
        font: FontFamily,
        measurer: TextMeasurer,
        widthPx: Int = 1080,
        glyphPx: Int = 120,
    ): ImageBitmap {
        val density = Density(1f) // 1sp = 1px inside the bitmap
        val padding = glyphPx / 2
        val style = TextStyle(
            fontFamily = font,
            fontSize = glyphPx.sp,
            lineHeight = (glyphPx * 1.3f).sp,
            color = Color(0xFF1D1D1B),
            textAlign = TextAlign.Center,
        )
        val layout = measurer.measure(
            text = SitelenPona.encode(tokiPona),
            style = style,
            constraints = Constraints(maxWidth = widthPx - padding * 2),
            density = density,
            layoutDirection = LayoutDirection.Ltr,
        )
        val heightPx = ceil(layout.size.height.toFloat()).toInt() + padding * 2
        val bitmap = ImageBitmap(widthPx, heightPx)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(widthPx.toFloat(), heightPx.toFloat())) {
            drawRect(Color.White)
            drawText(layout, topLeft = Offset(padding.toFloat(), padding.toFloat()))
        }
        return bitmap
    }
}
