package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.abs
import kotlin.math.max

/*
 * Kotlin port of the renderer in sitelen-sitelen-renderer by Olaf Janssen (MIT License).
 * Instead of writing nested SVG it resolves every glyph to one scale+translate transform,
 * producing a flat list of draw operations that Compose (or a test) can draw.
 */

/** x' = sx * x + tx, y' = sy * y + ty */
data class Affine(val sx: Double, val sy: Double, val tx: Double, val ty: Double) {
    /** this ∘ other: apply [other] first, then this. */
    operator fun times(other: Affine) = Affine(sx * other.sx, sy * other.sy, sx * other.tx + tx, sy * other.ty + ty)
    /** Maps an x coordinate. */
    fun x(v: Double) = sx * v + tx
    /** Maps a y coordinate. */
    fun y(v: Double) = sy * v + ty

    companion object {
        /** Maps viewBox (vx, vy, vw, vh) onto the rect (x, y, w, h), preserveAspectRatio="none". */
        fun viewport(vx: Double, vy: Double, vw: Double, vh: Double, x: Double, y: Double, w: Double, h: Double) =
            Affine(w / vw, h / vh, x - vx * w / vw, y - vy * h / vh)

        /** Uniform scale by (s0, s1) about (cx, cy). */
        fun scaleAbout(s0: Double, s1: Double, cx: Double, cy: Double) = Affine(s0, s1, cx - s0 * cx, cy - s1 * cy)
    }
}

/**
 * One shape in a finished drawing: a glyph, the li box, or a cloud. All coordinates are in the [SsPicture]'s viewBox.
 */
sealed class DrawOp {
    /** Draw sprite symbol [id], whose viewBox is mapped by [transform] into picture coordinates. */
    data class Symbol(val id: String, val x: Double, val y: Double, val w: Double, val h: Double, val transform: Affine) : DrawOp()
    /** The "li" container: a plain white rounded rectangle (already in picture coordinates). */
    data class RoundRect(val left: Double, val top: Double, val right: Double, val bottom: Double, val rx: Double, val ry: Double) : DrawOp()
    /** A cartoon-cloud container around a spelled-out word that has no glyph (picture coordinates). */
    data class Cloud(val left: Double, val top: Double, val right: Double, val bottom: Double) : DrawOp()
}

/** A finished sentence drawing: its shapes in drawing order, and the viewBox they are measured in. */
data class SsPicture(
    /** The shapes, in drawing order. */
    val ops: List<DrawOp>,
    /** Picture viewBox: draw ops are in these coordinates. */
    val viewX: Double, val viewY: Double, val viewW: Double, val viewH: Double,
)

/**
 * Turns layout options into a flat drawing. [scale] lets a glyph's ink reach past its cell (1.2 = 20%), and
 * [scaleSkew] allows more stretch in a tall, thin cell; [config] holds the visual tuning (see [RenderConfig]).
 */
class SsRenderer(
    /** Visual tuning. */
    private val config: RenderConfig = RenderConfig.DEFAULT,
    /** Ink bounds of a symbol as viewBox fractions (see [SsOcclusion.inkBounds]); null = use the 1.2x allowance. */
    private val inkBounds: (String) -> DoubleArray? = { null },
    /** How far a glyph may reach past its cell. */
    private val scale: Double = 1.2,
    /** Extra stretch allowed in a tall, thin cell. */
    private val scaleSkew: Double = 1.3,
) {

    /** Draws [compounds] (a sentence's pieces, stacked top to bottom at a common width) into one picture. */
    fun render(compounds: List<LOption>): SsPicture {
        val ops = mutableListOf<DrawOp>()
        val xSize = compounds.maxOfOrNull { it.size.width } ?: 0.0
        val ySize = compounds.sumOf { it.size.height * xSize / it.size.width }
        val bw = xSize * 100; val bh = ySize * 100

        var yPos = 0.0
        for (option in compounds) {
            val innerW = xSize * 100
            val innerH = option.size.height * xSize / option.size.width * 100
            val t = Affine.viewport(0.0, 0.0, 100.0, 100.0, 0.0, yPos, innerW, innerH)
            renderPart(option, t, null, null, null, ops)
            yPos += innerH
        }
        return SsPicture(
            ops,
            viewX = -(bw * scaleSkew - bw) / 2, viewY = -(bh * scale - bh) / 2,
            viewW = bw * scaleSkew, viewH = bh * scale,
        )
    }

    private fun containerId(sep: String, ratio: Double): String = when {
        ratio > 1.5 -> "tp-c-$sep-wide"
        ratio < 0.667 -> "tp-c-$sep-tall"
        else -> "tp-c-$sep"
    }

    private fun drawSeparator(
        option: LOption, sep: String, t: Affine, sepScale: DoubleArray,
        boxX: Double, boxY: Double, boxW: Double, boxH: Double, rx: Double, ry: Double, ops: MutableList<DrawOp>,
    ) {
        val m = t * Affine.scaleAbout(sepScale[0], sepScale[1], boxX + boxW / 2, boxY + boxH / 2)
        if (sep == "li") {
            ops += DrawOp.RoundRect(m.x(boxX), m.y(boxY), m.x(boxX + boxW), m.y(boxY + boxH), rx * m.sx, ry * m.sy)
        } else if (sep == "cloud") {
            ops += DrawOp.Cloud(m.x(boxX), m.y(boxY), m.x(boxX + boxW), m.y(boxY + boxH))
        } else {
            ops += DrawOp.Symbol(containerId(sep, option.ratio), boxX, boxY, boxW, boxH, m)
        }
    }

    private fun renderPart(
        option: LOption,
        t: Affine,
        position: SPos?,
        sizeParent: SSize?,
        sizeParentNormed: SSize?,
        ops: MutableList<DrawOp>,
        /** Inside a drawn container (li, e, lon, cartouche, cloud...): glyphs keep their original sizing. */
        boxed: Boolean = false,
    ) {
        val glyphScale = scale
        val childrenBoxed = boxed || option.separator != null
        val sepScale = separatorScale(option, glyphScale)
        val containerScale = containerScale(option, glyphScale)
        var inner = t

        if (position == null && option.separator != null) {
            val w = option.size.width * 100; val h = option.size.height * 100
            val maxSize = max(option.size.width, option.size.height)
            drawSeparator(
                option, option.separator, t, sepScale, 0.0, 0.0, w, h,
                15.0 / option.size.width * maxSize / sepScale[0], 15.0 / option.size.height * maxSize / sepScale[1], ops,
            )
        }

        if (position != null && sizeParent != null && sizeParentNormed != null) {
            val boxX = position.x * 100 / sizeParentNormed.width
            val boxY = position.y * 100 / sizeParentNormed.height
            val boxW = sizeParent.width * 100 / sizeParentNormed.width
            val boxH = sizeParent.height * 100 / sizeParentNormed.height
            val art = option.art
            val body = art?.let { ContainerArt.clear(it) }
            if (art != null && body != null) {
                // Decorated container: the art fills its own (enlarged) cell exactly, and the content sits
                // inside the clear body, inset so the 1.2x glyphs don't spill onto the decoration.
                // stretch the art a touch so its ink, not its (slightly larger) box, fills the cell
                val ink = ContainerArt.ink(art)
                val dw = boxW / (ink[2] - ink[0]); val dh = boxH / (ink[3] - ink[1])
                val dx = boxX - ink[0] * dw; val dy = boxY - ink[1] * dh
                ops += DrawOp.Symbol(art, dx, dy, dw, dh, t)
                // The content is stretched to fill the clear area (each axis on its own). No extra padding:
                // the clear area already stops short of the decoration.
                val pad = overhang(glyphScale) * 100
                val bw = (body[2] - body[0]) * dw; val bh = (body[3] - body[1]) * dh
                val gx = 0.0; val gy = 0.0
                inner = t * Affine.viewport(
                    -pad, -pad, 100 + 2 * pad, 100 + 2 * pad,
                    dx + body[0] * dw + gx, dy + body[1] * dh + gy, bw - 2 * gx, bh - 2 * gy,
                )
            } else if (option.separator != null) {
                val maxSize = max(sizeParent.width, sizeParent.height)
                drawSeparator(
                    option, option.separator, t, sepScale, boxX, boxY, boxW, boxH,
                    15.0 / sizeParentNormed.width * maxSize / sepScale[0],
                    15.0 / sizeParentNormed.height * maxSize / sepScale[1], ops,
                )
            }
            if (body == null) {
                val vw = 100 * containerScale
                val vx = sepScale[2] - (vw - 100) / 2
                val vy = (if (option.type == LayoutType.PUNCTUATION) 20.0 else sepScale[3]) - (vw - 100) / 2
                inner = t * Affine.viewport(vx, vy, vw, vw, boxX, boxY, boxW, boxH)
                // a cloud's puffs bulge inward: shrink its syllables a little so they get room above and below
                val stretchy = option.separator == "cloud" || option.separator == "li" ||
                    (option.separator == "cartouche" && config.stretchCartouches)
                if (stretchy) {
                    // height: shrink evenly so the syllables get padding above and below
                    val even = Affine.scaleAbout(config.cloudInset, config.cloudInset, boxX + boxW / 2, boxY + boxH / 2) *
                        Affine.viewport(vx, vy, vw, vw, boxX, boxY, boxW, boxH)
                    inner = if (config.stretchToFill) {
                        val isCloud = option.separator == "cloud"
                        // Measure the padding the even shrink leaves on each side (glyphs' drawn edge to the
                        // container's inner edge), use the tighter one as the padding all round, then stretch
                        // the glyphs evenly to fill up to it.
                        val cx = boxX + boxW / 2; val cy = boxY + boxH / 2
                        val cw = boxW * sepScale[0]; val ch = boxH * sepScale[1]
                        val sxp = abs(t.sx); val syp = abs(t.sy)           // box units -> picture units
                        // the container's clear inside, in box units
                        val inL: Double; val inT: Double; val inR: Double; val inB: Double
                        if (isCloud) {
                            val r = minOf(cw * sxp, ch * syp) * 0.2      // puff radius, as cloudPuffs draws it
                            inL = cx - cw / 2 + r / sxp; inR = cx + cw / 2 - r / sxp
                            inT = cy - ch / 2 + r / syp; inB = cy + ch / 2 - r / syp
                        } else if (option.separator == "li") {
                            // the li rectangle is drawn in code: its inside is the box less a line's width
                            val e = minOf(cw * sxp, ch * syp) * 0.03
                            inL = cx - cw / 2 + e / sxp; inR = cx + cw / 2 - e / sxp
                            inT = cy - ch / 2 + e / syp; inB = cy + ch / 2 - e / syp
                        } else {
                            // measured from the cartouche artwork (see CARTOUCHE_BODIES)
                            val body = CARTOUCHE_BODIES.getValue(containerId("cartouche", option.ratio))
                            inL = cx + (body[0] - 0.5) * cw; inR = cx + (body[2] - 0.5) * cw
                            inT = cy + (body[1] - 0.5) * ch; inB = cy + (body[3] - 0.5) * ch
                        }
                        val over = overhang(scale)                         // glyphs draw this far past their cell
                        val cellH = 100.0 / option.size.height; val cellW = 100.0 / option.size.width
                        val padY = (even.ty - over * cellH * even.sy - inT) * syp
                        val padX = (even.tx - over * cellW * even.sx - inL) * sxp
                        // never more than a set share of the short side, so a layout that starts out small
                        // still grows into its container
                        val short = minOf((inR - inL) * sxp, (inB - inT) * syp)
                        val pad = minOf(padX, padY, config.containerPad * short).coerceAtLeast(0.0)
                        // fill both directions up to that padding (never shrinking below the even fit): a row
                        // is already at it top and bottom so it only widens, a column only grows taller
                        val iw = (inR - inL - 2 * pad / sxp) / (1 + 2 * over * cellW / 100)
                        val ih = (inB - inT - 2 * pad / syp) / (1 + 2 * over * cellH / 100)
                        val fx = maxOf(iw / 100, even.sx); val fy = maxOf(ih / 100, even.sy)
                        t * Affine(
                            fx, fy,
                            if (fx > even.sx) (inL + inR) / 2 - 50 * fx else even.tx,
                            if (fy > even.sy) (inT + inB) / 2 - 50 * fy else even.ty,
                        )
                    } else {
                        t * even
                    }
                }
            }
        }

        val containers = mutableListOf<Triple<LOption, SPos, SSize>>()
        for (g in option.state.units) {
            when (val u = g.unit) {
                is LUnit.Container -> containers += Triple(
                    LOption(u.type, u.separator, LState(u.units, u.contentSize ?: u.size, emptyList()), u.contentSize ?: u.size, u.art),
                    g.position, g.size,
                )
                else -> renderGlyph(g, inner, option.size, glyphScale, ops, fill = config.fillCells && !childrenBoxed)
            }
        }
        for ((nested, pos, size) in containers.asReversed()) {
            renderPart(nested, inner, pos, size, option.size, ops, childrenBoxed)
        }
    }

    /**
     * Room a container keeps between its edge and its glyph cells, per side, as a share of a cell. This is
     * the 1.2x glyph allowance of the original renderer; it stays even when glyphs fill their cells
     * ([RenderConfig.fillCells]), so words keep their padding inside containers.
     */
    private fun overhang(glyphScale: Double) = (glyphScale - 1) / 2

    private fun renderGlyph(p: Placed, t: Affine, container: SSize, glyphScale: Double, ops: MutableList<DrawOp>, fill: Boolean) {
        val boxX = p.position.x * 100 / container.width
        val boxY = p.position.y * 100 / container.height
        val boxW = p.size.width * 100 / container.width
        val boxH = p.size.height * 100 / container.height
        val (id, isWord) = when (val u = p.unit) {
            is LUnit.Word -> "tp-wg-${u.token}" to (u.token !in PUNCTUATION_TOKENS)
            is LUnit.Syllable -> "tp-syl-${u.token}" to true
            is LUnit.Container -> return
        }
        val ink = if (fill && isWord) inkBounds(id) else null
        if (ink == null) {
            ops += DrawOp.Symbol(id, boxX, boxY, boxW, boxH, t * Affine.scaleAbout(glyphScale, glyphScale, boxX + boxW / 2, boxY + boxH / 2))
            return
        }
        // Stretch so the ink spans the cell; when ink and cell differ in shape, fill the tighter direction
        // and stretch the other at most maxGlyphStretch past proportion. Centre the ink in the cell.
        val fx = 1 / (ink[2] - ink[0]); val fy = 1 / (ink[3] - ink[1])
        val even = minOf(fx, fy)
        val sx = minOf(fx, even * config.maxGlyphStretch); val sy = minOf(fy, even * config.maxGlyphStretch)
        val dw = boxW * sx; val dh = boxH * sy
        val dx = boxX + boxW / 2 - (ink[0] + ink[2]) / 2 * dw
        val dy = boxY + boxH / 2 - (ink[1] + ink[3]) / 2 * dh
        ops += DrawOp.Symbol(id, dx, dy, dw, dh, t)
    }

    private fun near1(r: Double) = abs(r - 1.0) < 1e-6

    private fun separatorScale(option: LOption, base: Double): DoubleArray {
        val r = option.ratio
        val s = doubleArrayOf(base * if (r < 0.667) 1.2 else 0.92, base * if (r < 0.667) 0.9 else 0.92, 0.0, 0.0)
        when (val sep = option.separator) {
            "li" -> { s[0] = base * if (r < 0.667) 1.2 else 0.88; s[1] = base * if (r < 0.667) 0.9 else 0.88 }
            "o" -> when {
                near1(r) -> { s[1] = base; s[3] = -10.0 }
                r < 0.667 -> { s[0] = base; s[1] = base * 0.88; s[3] = -15.0 }
                r > 1.5 -> { s[1] = base; s[2] = -15.0; s[3] = -10.0 }
            }
            "e" -> when {
                near1(r) -> { s[0] = base; s[2] = 10.0 }
                r > 1.5 -> s[2] = 5.0
            }
            "tawa" -> when {
                near1(r) -> { s[0] = base * 0.9; s[1] = base * 0.9; s[2] = 5.0; s[3] = -10.0 }
                r < 0.667 -> { s[0] = base * 0.9; s[3] = -10.0 }
                r > 1.5 -> s[2] = 10.0
            }
            "poka", "sama", "kepeken", "tan", "lon" -> when {
                near1(r) -> {
                    s[0] = base * 0.9; s[1] = base * 1.1
                    s[3] = if (sep == "sama" || sep == "lon") -15.0 else -20.0
                }
                r < 0.667 -> { s[0] = base * 0.9; s[3] = -10.0 }
                r > 1.5 -> s[2] = 10.0
            }
        }
        return s
    }

    private fun containerScale(option: LOption, base: Double): Double {
        var scale = if (option.separator != null) base * 1.1 else 1.02
        val r = option.ratio
        when (option.separator) {
            "e", "tawa" -> if (near1(r)) scale = base * 1.2
            "tan" -> when {
                r > 1.5 -> scale = base * 1.2
                near1(r) -> scale = base * 1.4
                r < 0.667 -> scale = base * 1.2
            }
            "kepeken" -> if (r > 1.5 || r < 0.667) scale = base * 1.2
            "lon" -> if (near1(r)) scale = base * 1.3
        }
        return scale
    }
}

/**
 * Clear inside of each cartouche outline as fractions of its artwork box (left, top, right, bottom),
 * measured by rasterizing the sprite and finding the largest rectangle inside the outline.
 */
val CARTOUCHE_BODIES: Map<String, DoubleArray> = mapOf(
    "tp-c-cartouche" to doubleArrayOf(0.0712, 0.0694, 0.9288, 0.9776),
    "tp-c-cartouche-tall" to doubleArrayOf(0.1068, 0.1066, 0.8932, 0.9713),
    "tp-c-cartouche-wide" to doubleArrayOf(0.1055, 0.0566, 0.9703, 0.9644),
)

/**
 * The outline of a cartoon cloud filling the box: a ring of round puffs around an inner rectangle.
 * Returns the puffs as (centerX, centerY, radius); the outline is the outer edge of their union.
 * Shared by the Compose renderer and tests so both draw the same cloud.
 */
fun cloudPuffs(left: Double, top: Double, right: Double, bottom: Double): List<DoubleArray> {
    val w = right - left; val h = bottom - top
    val r = minOf(w, h) * 0.2             // puff radius
    val il = left + r; val it = top + r; val ir = right - r; val ib = bottom - r
    val puffs = mutableListOf<DoubleArray>()
    fun edge(x0: Double, y0: Double, x1: Double, y1: Double) {
        val len = kotlin.math.hypot(x1 - x0, y1 - y0)
        val n = maxOf(1, kotlin.math.round(len / (r * 1.7)).toInt())
        for (i in 0 until n) {
            val f = i.toDouble() / n
            // alternate puff sizes a little so it reads as a cloud, not a gear
            val rr = r * (if (i % 2 == 0) 1.0 else 0.7)
            puffs += doubleArrayOf(x0 + (x1 - x0) * f, y0 + (y1 - y0) * f, rr)
        }
    }
    edge(il, it, ir, it); edge(ir, it, ir, ib); edge(ir, ib, il, ib); edge(il, ib, il, it)
    return puffs
}
