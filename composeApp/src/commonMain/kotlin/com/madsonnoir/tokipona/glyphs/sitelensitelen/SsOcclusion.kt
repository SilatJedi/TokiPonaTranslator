package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Measures how much of each glyph's line work ends up hidden under shapes drawn after it, and shrinks
 * glyphs that are hidden more than their allowed share so every word stays legible.
 *
 * Occlusion of a glyph = (sample points along its strokes that fall inside the filled area of any
 * later-drawn glyph or container) / (all its sample points).
 */
class SsOcclusion(private val glyphs: SsGlyphs) {


    private class Shape(val strokePoints: List<DoubleArray>, val fills: List<List<DoubleArray>>)

    private val shapes = HashMap<String, Shape>()

    private fun shape(id: String): Shape? = shapes.getOrPut(id) {
        val sym = glyphs.symbols[id] ?: return null
        val strokes = ArrayList<DoubleArray>()
        val fills = ArrayList<List<DoubleArray>>()
        val spacing = max(sym.vbW, sym.vbH) / 60.0
        for (e in sym.elements) {
            val polys = flatten(e.d)
            if (e.stroke) for (p in polys) strokes += resample(p, spacing)
            if (e.fillWhite || e.fillBlack) fills += polys.filter { it.size >= 3 }
        }
        Shape(strokes, fills)
    }

    private fun total(op: DrawOp.Symbol): Affine {
        val sym = glyphs.symbols.getValue(op.id)
        return op.transform * Affine.viewport(sym.vbX, sym.vbY, sym.vbW, sym.vbH, op.x, op.y, op.w, op.h)
    }

    private fun word(op: DrawOp.Symbol): String? = when {
        op.id.startsWith("tp-syl-") -> op.id
        op.id.startsWith("tp-wg-") && op.id.removePrefix("tp-wg-") !in PUNCTUATION -> op.id.removePrefix("tp-wg-")
        else -> null
    }

    private class Placed(val fills: List<List<DoubleArray>>, val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

    private fun place(op: DrawOp): Placed? {
        val polys: List<List<DoubleArray>> = when (op) {
            is DrawOp.RoundRect -> listOf(
                listOf(
                    doubleArrayOf(op.left, op.top), doubleArrayOf(op.right, op.top),
                    doubleArrayOf(op.right, op.bottom), doubleArrayOf(op.left, op.bottom),
                ),
            )
            is DrawOp.Cloud -> listOf(
                listOf(
                    doubleArrayOf(op.left, op.top), doubleArrayOf(op.right, op.top),
                    doubleArrayOf(op.right, op.bottom), doubleArrayOf(op.left, op.bottom),
                ),
            )
            is DrawOp.Symbol -> {
                val s = shape(op.id) ?: return null
                val a = total(op)
                s.fills.map { poly -> poly.map { doubleArrayOf(a.x(it[0]), a.y(it[1])) } }
            }
        }
        if (polys.isEmpty()) return null
        var x0 = Double.MAX_VALUE; var y0 = Double.MAX_VALUE; var x1 = -Double.MAX_VALUE; var y1 = -Double.MAX_VALUE
        for (p in polys) for (pt in p) { x0 = min(x0, pt[0]); y0 = min(y0, pt[1]); x1 = max(x1, pt[0]); y1 = max(y1, pt[1]) }
        return Placed(polys, x0, y0, x1, y1)
    }

    /** Occlusion (0..1) of every op; null for ops that aren't word/syllable glyphs. */
    fun measure(ops: List<DrawOp>): List<Double?> {
        val placed = ops.map { place(it) }
        return ops.mapIndexed { i, op ->
            if (op !is DrawOp.Symbol || word(op) == null) return@mapIndexed null
            val s = shape(op.id) ?: return@mapIndexed null
            if (s.strokePoints.isEmpty()) return@mapIndexed 0.0
            val a = total(op)
            var hidden = 0
            for (pt in s.strokePoints) {
                val x = a.x(pt[0]); val y = a.y(pt[1])
                for (j in i + 1 until ops.size) {
                    val p = placed[j] ?: continue
                    if (x < p.minX || x > p.maxX || y < p.minY || y > p.maxY) continue
                    if (p.fills.any { inside(it, x, y) }) { hidden++; break }
                }
            }
            hidden.toDouble() / s.strokePoints.size
        }
    }

    /**
     * Shrinks over-occluded glyphs toward their own cell (down to [minScale] of their drawn size, i.e.
     * from 1.2x back to 1.0x), then shrinks whatever covers them if that isn't enough.
     */
    /**
     * [defaultLimit]: allowed occlusion for a glyph with no entry in [limits] (per-word overrides, e.g.
     * "sina" to 0.25: its legs can be covered without losing the word).
     */
    fun fit(
        pic: SsPicture,
        defaultLimit: Double = DEFAULT_LIMIT,
        limits: Map<String, Double> = emptyMap(),
        minScale: Double = 1.0 / 1.2,
        step: Double = 0.96,
        maxRounds: Int = 12,
    ): SsPicture {
        val ops = pic.ops.toMutableList()
        val factor = DoubleArray(ops.size) { 1.0 }
        repeat(maxRounds) {
            val occ = measure(ops)
            var changed = false
            for (i in ops.indices) {
                val op = ops[i] as? DrawOp.Symbol ?: continue
                val o = occ[i] ?: continue
                val w = word(op) ?: continue
                if (o <= (limits[w] ?: defaultLimit)) continue
                // shrink the covered glyph first; once it's back to its cell, shrink the glyphs covering it
                val target = if (factor[i] * step >= minScale - 1e-9) i else coveringGlyph(ops, i, factor, minScale, step)
                if (target != null && shrink(ops, factor, target, step)) changed = true
            }
            if (!changed) return pic.copy(ops = ops)
        }
        return pic.copy(ops = ops)
    }

    private fun shrink(ops: MutableList<DrawOp>, factor: DoubleArray, i: Int, step: Double): Boolean {
        val op = ops[i] as? DrawOp.Symbol ?: return false
        val cx = op.x + op.w / 2; val cy = op.y + op.h / 2
        ops[i] = op.copy(transform = op.transform * Affine.scaleAbout(step, step, cx, cy))
        factor[i] *= step
        return true
    }

    /** The later-drawn word glyph that hides the most of glyph [i] and can still shrink. */
    private fun coveringGlyph(ops: List<DrawOp>, i: Int, factor: DoubleArray, minScale: Double, step: Double): Int? {
        val op = ops[i] as DrawOp.Symbol
        val s = shape(op.id) ?: return null
        val a = total(op)
        val counts = HashMap<Int, Int>()
        for (pt in s.strokePoints) {
            val x = a.x(pt[0]); val y = a.y(pt[1])
            for (j in i + 1 until ops.size) {
                val other = ops[j] as? DrawOp.Symbol ?: continue
                if (word(other) == null || factor[j] * step < minScale - 1e-9) continue
                val p = place(other) ?: continue
                if (x < p.minX || x > p.maxX || y < p.minY || y > p.maxY) continue
                if (p.fills.any { inside(it, x, y) }) { counts[j] = (counts[j] ?: 0) + 1; break }
            }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    companion object {
        /** Default share of a glyph's line work that may be hidden. */
        const val DEFAULT_LIMIT = 0.20

        private val PUNCTUATION = setOf("period", "comma", "colon", "exclamation", "question", "banner", "la")

        /** Even-odd point-in-polygon. */
        fun inside(poly: List<DoubleArray>, x: Double, y: Double): Boolean {
            var c = false
            var j = poly.size - 1
            for (i in poly.indices) {
                val xi = poly[i][0]; val yi = poly[i][1]; val xj = poly[j][0]; val yj = poly[j][1]
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
                j = i
            }
            return c
        }

        /** Flattens an absolute M/L/C/Q/Z path into polylines (one per subpath). */
        fun flatten(d: String): List<List<DoubleArray>> {
            val tokens = PATH_TOKEN_RE.findAll(d).map { it.value }.toList()
            val out = ArrayList<List<DoubleArray>>()
            var cur = ArrayList<DoubleArray>()
            var cmd = 'M'; var i = 0
            var x = 0.0; var y = 0.0; var sx = 0.0; var sy = 0.0
            fun num() = tokens[i++].toDouble()
            while (i < tokens.size) {
                val t = tokens[i]
                if (t.length == 1 && t[0] in "MLCQZ") {
                    cmd = t[0]; i++
                    if (cmd == 'Z') { cur.add(doubleArrayOf(sx, sy)); x = sx; y = sy }
                    continue
                }
                when (cmd) {
                    'M' -> {
                        if (cur.size > 1) out += cur
                        cur = ArrayList(); x = num(); y = num(); sx = x; sy = y; cur.add(doubleArrayOf(x, y)); cmd = 'L'
                    }
                    'L' -> { x = num(); y = num(); cur.add(doubleArrayOf(x, y)) }
                    'C' -> {
                        val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num(); val x3 = num(); val y3 = num()
                        for (k in 1..8) {
                            val u = k / 8.0; val v = 1 - u
                            cur.add(doubleArrayOf(
                                v * v * v * x + 3 * v * v * u * x1 + 3 * v * u * u * x2 + u * u * u * x3,
                                v * v * v * y + 3 * v * v * u * y1 + 3 * v * u * u * y2 + u * u * u * y3,
                            ))
                        }
                        x = x3; y = y3
                    }
                    'Q' -> {
                        val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num()
                        for (k in 1..6) {
                            val u = k / 6.0; val v = 1 - u
                            cur.add(doubleArrayOf(v * v * x + 2 * v * u * x1 + u * u * x2, v * v * y + 2 * v * u * y1 + u * u * y2))
                        }
                        x = x2; y = y2
                    }
                    else -> i++
                }
            }
            if (cur.size > 1) out += cur
            return out
        }

        /** Points every [spacing] units along a polyline. */
        fun resample(p: List<DoubleArray>, spacing: Double): List<DoubleArray> {
            val out = ArrayList<DoubleArray>()
            var carry = 0.0
            for (k in 1 until p.size) {
                val ax = p[k - 1][0]; val ay = p[k - 1][1]; val bx = p[k][0]; val by = p[k][1]
                val len = hypot(bx - ax, by - ay)
                if (len < 1e-9) continue
                var d = spacing - carry
                while (d <= len) {
                    val u = d / len
                    out.add(doubleArrayOf(ax + (bx - ax) * u, ay + (by - ay) * u))
                    d += spacing
                }
                carry = len - (d - spacing)
            }
            if (out.isEmpty() && p.isNotEmpty()) out.add(p[0])
            return out
        }
    }
}

// Patterns compiled once, not on every call.
private val PATH_TOKEN_RE = Regex("[MLCQZ]|-?\\d*\\.?\\d+(?:e-?\\d+)?")
