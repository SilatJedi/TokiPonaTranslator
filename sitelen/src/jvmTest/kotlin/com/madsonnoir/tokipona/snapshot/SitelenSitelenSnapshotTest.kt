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
            glyphs.document(sentence).sentences.flatten().forEachIndexed { si, s ->
                for (layout in 0 until minOf(s.count, MAX_LAYOUTS)) {
                    val pic = glyphs.render(s.pick(layout), RenderConfig.DEFAULT)
                    val title = "$sentence  [sentence ${si + 1}, layout ${layout + 1}/${s.count}]"
                    text.append("# ").append(title).append('\n').append(displayList(pic)).append('\n')
                    svg.add(title, pic)
                }
            }
        }
        Snapshots.check("sitelen-sitelen.txt", text.toString(), mapOf("sitelen-sitelen.svg" to svg.build()))
    }

    /** [v] to 3 decimals. */
    private fun n(v: Double) = String.format(Locale.ROOT, "%.3f", v)
    /** Short text form of a transform. */
    private fun t(a: Affine) = "${n(a.sx)} ${n(a.sy)} ${n(a.tx)} ${n(a.ty)}"

    /** A text listing of [pic]'s draw ops, for comparing. */
    private fun displayList(pic: SsPicture) = buildString {
        append("view ${n(pic.viewX)} ${n(pic.viewY)} ${n(pic.viewW)} ${n(pic.viewH)}\n")
        for (op in pic.ops) when (op) {
            is DrawOp.Symbol -> append("symbol ${op.id} ${n(op.x)} ${n(op.y)} ${n(op.w)} ${n(op.h)} | ${t(op.transform)}\n")
            is DrawOp.RoundRect -> append("rect ${n(op.left)} ${n(op.top)} ${n(op.right)} ${n(op.bottom)} r ${n(op.rx)} ${n(op.ry)}\n")
            is DrawOp.Cloud -> append("cloud ${n(op.left)} ${n(op.top)} ${n(op.right)} ${n(op.bottom)}\n")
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

        /** Adds [pic] under [title]. */
        fun add(title: String, pic: SsPicture) {
            val k = width / pic.viewW
            val sw = width / 100
            fun x(v: Double) = (v - pic.viewX) * k
            fun yy(v: Double) = (v - pic.viewY) * k
            body.append("<text x='0' y='${y + 16}' font-size='13' font-family='sans-serif'>${title.replace("&", "&amp;").replace("<", "&lt;")}</text>")
            body.append("<g transform='translate(0,${y + 24})'>")
            for (op in pic.ops) when (op) {
                is DrawOp.RoundRect -> body.append("<rect x='${x(op.left)}' y='${yy(op.top)}' width='${(op.right - op.left) * k}' height='${(op.bottom - op.top) * k}' rx='${op.rx * k}' fill='#fff' stroke='#000' stroke-width='$sw'/>")
                is DrawOp.Cloud -> cloudPuffs(op.left, op.top, op.right, op.bottom).forEach { p ->
                    body.append("<circle cx='${x(p[0])}' cy='${yy(p[1])}' r='${p[2] * k}' fill='#fff' stroke='#000' stroke-width='${sw * 1.5}'/>")
                }
                is DrawOp.Symbol -> {
                    val sym = glyphs.symbols[op.id] ?: continue
                    val a = op.transform * Affine.viewport(sym.vbX, sym.vbY, sym.vbW, sym.vbH, op.x, op.y, op.w, op.h)
                    for (e in sym.elements) {
                        val fill = if (e.fillBlack) "#000" else if (e.fillWhite) "#fff" else "none"
                        body.append("<path d='${e.d}' transform='matrix(${a.sx * k},0,0,${a.sy * k},${x(a.tx)},${yy(a.ty)})' fill='$fill' stroke='${if (e.stroke) "#000" else "none"}' stroke-width='$sw' vector-effect='non-scaling-stroke'/>")
                    }
                }
            }
            body.append("</g>")
            y += 24 + pic.viewH * k + 24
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
