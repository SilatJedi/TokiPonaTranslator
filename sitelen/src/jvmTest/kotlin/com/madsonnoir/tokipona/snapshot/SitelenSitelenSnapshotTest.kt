package com.madsonnoir.tokipona.snapshot

import com.madsonnoir.tokipona.AppFiles
import com.madsonnoir.tokipona.TestDictionary
import com.madsonnoir.tokipona.glyphs.sitelensitelen.Affine
import com.madsonnoir.tokipona.glyphs.sitelensitelen.DrawOp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPicture
import com.madsonnoir.tokipona.glyphs.sitelensitelen.cloudPuffs
import java.util.Locale
import kotlin.test.Test

/**
 * The sitelen sitelen drawing for a set of sentences that cover every container and layout rule.
 * The golden is a plain-text display list (one line per shape), so a diff shows exactly what moved;
 * `build/snapshots/sitelen-sitelen.svg` shows the same drawings to look at.
 */
class SitelenSitelenSnapshotTest {
    init { TestDictionary.install() }

    /** The sprites, loaded once. */
    private val glyphs by lazy { SsGlyphs.parse(AppFiles.file("sitelen_sitelen.txt").readText()) }

    @Test
    fun drawingsAreUnchanged() {
        val text = StringBuilder()
        val svg = SvgSheet()
        for (sentence in SENTENCES) {
            glyphs.document(sentence).sentences.flatten().forEachIndexed { sentenceIndex, parsedSentence ->
                for (layout in 0 until minOf(parsedSentence.count, MAX_LAYOUTS)) {
                    val picture = glyphs.render(parsedSentence.pick(layout), RenderConfig.DEFAULT)
                    val title = "$sentence  [sentence ${sentenceIndex + 1}, layout ${layout + 1}/${parsedSentence.count}]"
                    text.append("# ").append(title).append('\n').append(displayList(picture)).append('\n')
                    svg.add(title, picture)
                }
            }
        }
        Snapshots.check("sitelen-sitelen.txt", text.toString(), mapOf("sitelen-sitelen.svg" to svg.build()))
    }

    /** [value] to 3 decimals. */
    private fun n(value: Double) = String.format(Locale.ROOT, "%.3f", value)
    /** Short text form of a transform. */
    private fun t(affine: Affine) = "${n(affine.scaleX)} ${n(affine.scaleY)} ${n(affine.translateX)} ${n(affine.translateY)}"

    /** A text listing of [picture]'s draw ops, for comparing. */
    private fun displayList(picture: SsPicture) = buildString {
        append("view ${n(picture.viewX)} ${n(picture.viewY)} ${n(picture.viewWidth)} ${n(picture.viewHeight)}\n")
        for (drawOp in picture.drawOps) when (drawOp) {
            is DrawOp.Symbol -> append("symbol ${drawOp.id} ${n(drawOp.x)} ${n(drawOp.y)} ${n(drawOp.width)} ${n(drawOp.height)} | ${t(drawOp.transform)}\n")
            is DrawOp.RoundRect -> append("rect ${n(drawOp.left)} ${n(drawOp.top)} ${n(drawOp.right)} ${n(drawOp.bottom)} r ${n(drawOp.radiusX)} ${n(drawOp.radiusY)}\n")
            is DrawOp.Cloud -> append("cloud ${n(drawOp.left)} ${n(drawOp.top)} ${n(drawOp.right)} ${n(drawOp.bottom)}\n")
        }
    }

    /** All the drawings on one SVG page, for review (not compared). */
    private inner class SvgSheet {
        /** SVG markup so far. */
        private val body = StringBuilder()
        /** Height used so far. */
        private var y = 0.0
        /** Sheet width. */
        private val width = 360.0

        /** Adds [picture] under [title]. */
        fun add(title: String, picture: SsPicture) {
            val scale = width / picture.viewWidth
            val strokeWidth = width / 100
            fun x(value: Double) = (value - picture.viewX) * scale
            fun yy(value: Double) = (value - picture.viewY) * scale
            body.append("<text x='0' y='${y + 16}' font-size='13' font-family='sans-serif'>${title.replace("&", "&amp;").replace("<", "&lt;")}</text>")
            body.append("<g transform='translate(0,${y + 24})'>")
            for (drawOp in picture.drawOps) when (drawOp) {
                is DrawOp.RoundRect -> body.append("<rect x='${x(drawOp.left)}' y='${yy(drawOp.top)}' width='${(drawOp.right - drawOp.left) * scale}' height='${(drawOp.bottom - drawOp.top) * scale}' rx='${drawOp.radiusX * scale}' fill='#fff' stroke='#000' stroke-width='$strokeWidth'/>")
                is DrawOp.Cloud -> cloudPuffs(drawOp.left, drawOp.top, drawOp.right, drawOp.bottom).forEach { point ->
                    body.append("<circle cx='${x(point[0])}' cy='${yy(point[1])}' r='${point[2] * scale}' fill='#fff' stroke='#000' stroke-width='${strokeWidth * 1.5}'/>")
                }
                is DrawOp.Symbol -> {
                    val symbol = glyphs.symbols[drawOp.id] ?: continue
                    val transform = drawOp.transform * Affine.viewport(symbol.viewBoxX, symbol.viewBoxY, symbol.viewBoxWidth, symbol.viewBoxHeight, drawOp.x, drawOp.y, drawOp.width, drawOp.height)
                    for (element in symbol.elements) {
                        val fill = if (element.fillBlack) "#000" else if (element.fillWhite) "#fff" else "none"
                        body.append("<path d='${element.pathData}' transform='matrix(${transform.scaleX * scale},0,0,${transform.scaleY * scale},${x(transform.translateX)},${yy(transform.translateY)})' fill='$fill' stroke='${if (element.stroke) "#000" else "none"}' stroke-width='$strokeWidth' vector-effect='non-scaling-stroke'/>")
                    }
                }
            }
            body.append("</g>")
            y += 24 + picture.viewHeight * scale + 24
        }

        /** The finished SVG. */
        fun build() = "<svg xmlns='http://www.w3.org/2000/svg' width='$width' height='$y'><rect width='100%' height='100%' fill='#fff'/>$body</svg>"
    }

    companion object {
        /** Most layouts snapshotted per sentence. */
        const val MAX_LAYOUTS = 3
        /** One sentence per rule: li, e, pi, la, o, prepositions, names (cartouche), unknown words (cloud), punctuation. */
        val SENTENCES = listOf(
            "mi olin e sina.",
            "soweli li moku e kili.",
            "jan pi pona mute li toki.",
            "tenpo kama la mi lukin e sina.",
            "jan Sonja o, sina pona!",
            "sina moku kepeken ilo lon tomo.",
            "mi tawa ma Kanata.",
            "mi wile e glorbs.",
            "sina pilin seme?",
            "mi en sina li kulupu. ona li pona.",
        )
    }
}
