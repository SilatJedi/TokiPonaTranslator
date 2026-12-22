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


    /**
     * A symbol's geometry in its own viewBox: points sampled along its strokes, and its filled shapes as polygons.
     */
    private class Shape(val strokePoints: List<DoubleArray>, val fills: List<List<DoubleArray>>)

    /** Each symbol's [Shape], computed once and shared between threads. */
    private val shapes = SharedCache<String, Shape?>()

    /** The cached [Shape] of symbol [id]; null for an unknown id. */
    private fun shape(id: String): Shape? = shapes.getOrPut(id) { computeShape(id) }

    /** Flattens symbol [id]'s paths into sampled stroke points and fill polygons. */
    private fun computeShape(id: String): Shape? {
        val sym = glyphs.symbols[id] ?: return null
        val strokes = ArrayList<DoubleArray>()
        val fills = ArrayList<List<DoubleArray>>()
        val spacing = max(sym.vbW, sym.vbH) / 60.0
        for (e in sym.elements) {
            val polys = flatten(e.d)
            if (e.stroke) for (p in polys) strokes += resample(p, spacing)
            if (e.fillWhite || e.fillBlack) fills += polys.filter { it.size >= 3 }
        }
        return Shape(strokes, fills)
    }

    /** Each symbol's ink bounds, computed once (see [inkBounds]). */
    private val bounds = SharedCache<String, DoubleArray?>()

    /**
     * Where symbol [id]'s line work reaches, as fractions of its viewBox (left, top, right, bottom); null
     * if it has none. The renderer uses it to size each glyph by its ink, not by its artwork box.
     */
    fun inkBounds(id: String): DoubleArray? = bounds.getOrPut(id) { computeInkBounds(id) }

    /** Works out [inkBounds] from the symbol's [Shape]. */
    private fun computeInkBounds(id: String): DoubleArray? {
        val sym = glyphs.symbols[id]
        val s = shape(id)
        val pts = s?.let { it.strokePoints + it.fills.flatten() }.orEmpty()
        val b = if (sym == null || pts.isEmpty()) null else doubleArrayOf(
            (pts.minOf { it[0] } - sym.vbX) / sym.vbW, (pts.minOf { it[1] } - sym.vbY) / sym.vbH,
            (pts.maxOf { it[0] } - sym.vbX) / sym.vbW, (pts.maxOf { it[1] } - sym.vbY) / sym.vbH,
        ).takeIf { it[2] - it[0] > 1e-6 && it[3] - it[1] > 1e-6 }
        return b
    }

    /**
     * Grows individual glyphs to touch their neighbors. For each word glyph and each direction, it finds the
     * nearest ink of any other drawing in the glyph's own span (the real edge of the box below, not a bump
     * off to the side). If there's a gap, it stretches only that glyph toward it, keeping its opposite edge
     * fixed. A glyph inside a container never grows toward that container's wall, so it keeps its padding.
     * Each glyph stretches at most [maxStretch] per direction overall, so wide gaps narrow without warping.
     */
    fun closeGaps(pic: SsPicture, maxStretch: Double = 1.3): SsPicture {
        val ops = pic.ops.toMutableList()
        val points = arrayOfNulls<List<DoubleArray>>(ops.size)
        fun pts(i: Int): List<DoubleArray> = points[i] ?: inkPoints(ops[i]).also { points[i] = it }
        fun box(p: List<DoubleArray>) = doubleArrayOf(p.minOf { it[0] }, p.minOf { it[1] }, p.maxOf { it[0] }, p.maxOf { it[1] })

        // Which containers hold each drawing, judged by its center (a glyph inside a box is drawn a little
        // larger than its space and can poke past the outline, so plain bounding-box containment misses it)
        val startBoxes = ops.indices.map { pts(it).takeIf { p -> p.isNotEmpty() }?.let(::box) }
        fun isContainer(op: DrawOp) = op is DrawOp.RoundRect || op is DrawOp.Cloud || (op is DrawOp.Symbol && op.id.startsWith("tp-c-"))
        val holders = ops.indices.map { j ->
            val bj = startBoxes[j] ?: return@map emptySet<Int>()
            val cx = (bj[0] + bj[2]) / 2; val cy = (bj[1] + bj[3]) / 2
            ops.indices.filter { k ->
                val bk = startBoxes[k]
                k != j && bk != null && isContainer(ops[k]) && cx in bk[0]..bk[2] && cy in bk[1]..bk[3] &&
                    (bk[2] - bk[0]) * (bk[3] - bk[1]) > (bj[2] - bj[0]) * (bj[3] - bj[1]) * 1.3
            }.toSet()
        }

        for (i in ops.indices) {
            val op = ops[i] as? DrawOp.Symbol ?: continue
            if (word(op) == null || pts(i).isEmpty()) continue
            val own = holders[i]
            var growX = 1.0; var growY = 1.0
            for (dir in Dir.entries) {
                val b = box(pts(i))
                val w = b[2] - b[0]; val h = b[3] - b[1]
                if (w <= 0 || h <= 0) continue
                // A glyph never grows through its own container's wall (a drawing that encloses it): that
                // side is padding to keep, whatever lies beyond (a period bar can overlap the wall). Otherwise,
                // grow toward the nearest ink of any other drawing.
                // Something inside another container counts only through that container's outline: grow
                // to the box's edge, not to the glyph inside it. Siblings in our own container still count.
                var gap: Double? = null; var walled = false
                for (j in ops.indices) {
                    if (j == i || pts(j).isEmpty()) continue
                    if ((holders[j] - own).isNotEmpty()) continue
                    val g = nearestGap(dir, b, pts(j).asSequence()) ?: continue
                    if (j in own) { walled = true; break }
                    if (gap == null || g < gap) gap = g
                }
                if (gap == null || walled) continue
                val size = if (dir.vertical) h else w
                if (gap <= size * 0.01) continue // already touching
                val room = maxStretch / (if (dir.vertical) growY else growX)
                val f = minOf((size + gap) / size, room)
                if (f <= 1.0001) continue
                val s = when (dir) {
                    Dir.DOWN -> Affine.scaleAbout(1.0, f, 0.0, b[1])
                    Dir.UP -> Affine.scaleAbout(1.0, f, 0.0, b[3])
                    Dir.RIGHT -> Affine.scaleAbout(f, 1.0, b[0], 0.0)
                    Dir.LEFT -> Affine.scaleAbout(f, 1.0, b[2], 0.0)
                }
                if (dir.vertical) growY *= f else growX *= f
                ops[i] = (ops[i] as DrawOp.Symbol).let { it.copy(transform = s * it.transform) }
                points[i] = null
            }
        }
        return pic.copy(ops = ops)
    }

    /** A direction a glyph can grow in to close a gap. */
    private enum class Dir(val vertical: Boolean) { DOWN(true), UP(true), RIGHT(false), LEFT(false) }

    /** Distance from box [b]'s [dir] side to the nearest ink in the middle of its span, or null if none. */
    private fun nearestGap(dir: Dir, b: DoubleArray, ink: Sequence<DoubleArray>): Double? {
        val w = b[2] - b[0]; val h = b[3] - b[1]
        // only ink facing the glyph's middle counts: a neighbor's corner diagonal to it isn't blocking
        val x0 = b[0] + w * 0.2; val x1 = b[2] - w * 0.2
        val y0 = b[1] + h * 0.2; val y1 = b[3] - h * 0.2
        // Anything past the glyph's center on that side counts; ink already inside the glyph's own edge
        // (a neighbor it overlaps) gives a gap of 0, so it doesn't grow through it to the far side.
        val cx = (b[0] + b[2]) / 2; val cy = (b[1] + b[3]) / 2
        return when (dir) {
            Dir.DOWN -> ink.filter { it[0] in x0..x1 && it[1] > cy }.minOfOrNull { it[1] - b[3] }
            Dir.UP -> ink.filter { it[0] in x0..x1 && it[1] < cy }.minOfOrNull { b[1] - it[1] }
            Dir.RIGHT -> ink.filter { it[1] in y0..y1 && it[0] > cx }.minOfOrNull { it[0] - b[2] }
            Dir.LEFT -> ink.filter { it[1] in y0..y1 && it[0] < cx }.minOfOrNull { b[0] - it[0] }
        }?.coerceAtLeast(0.0)
    }

    /** Ink of a drawing in picture coordinates: line samples and fill outlines; container boxes as their edges. */
    private fun inkPoints(op: DrawOp): List<DoubleArray> = when (op) {
        is DrawOp.Symbol -> {
            val s = shape(op.id)
            if (s == null) emptyList() else {
                val a = total(op)
                (s.strokePoints + s.fills.flatten()).map { doubleArrayOf(a.x(it[0]), a.y(it[1])) }
            }
        }
        is DrawOp.RoundRect -> rectEdge(op.left, op.top, op.right, op.bottom)
        is DrawOp.Cloud -> rectEdge(op.left, op.top, op.right, op.bottom)
    }

    /** Points along the edges of the box (l, t, r, b), for drawings that have no symbol (the li box, clouds). */
    private fun rectEdge(l: Double, t: Double, r: Double, b: Double, n: Int = 24): List<DoubleArray> = buildList {
        for (k in 0..n) {
            val fx = l + (r - l) * k / n; val fy = t + (b - t) * k / n
            add(doubleArrayOf(fx, t)); add(doubleArrayOf(fx, b)); add(doubleArrayOf(l, fy)); add(doubleArrayOf(r, fy))
        }
    }

    /** The full transform of [op]: its viewBox into its cell, then its own transform. */
    private fun total(op: DrawOp.Symbol): Affine {
        val sym = glyphs.symbols.getValue(op.id)
        return op.transform * Affine.viewport(sym.vbX, sym.vbY, sym.vbW, sym.vbH, op.x, op.y, op.w, op.h)
    }

    /** The word (or name syllable) [op] draws, or null for punctuation and containers, which are never shrunk. */
    private fun word(op: DrawOp.Symbol): String? = when {
        op.id.startsWith("tp-syl-") -> op.id
        op.id.startsWith("tp-wg-") && op.id.removePrefix("tp-wg-") !in PUNCTUATION -> op.id.removePrefix("tp-wg-")
        else -> null
    }

    /** A drawing's fill polygons in picture coordinates, with their bounding box. */
    private class Placed(val fills: List<List<DoubleArray>>, val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

    /** [op]'s fills and bounds in picture coordinates; null if it draws nothing. */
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
     *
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

    /** Shrinks glyph [i] by [step] about its center, and records it in [factor]; false if it isn't a glyph. */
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

        /** Punctuation glyphs; their position is fixed, so they are never shrunk. */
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
/** One SVG path command letter or number. */
private val PATH_TOKEN_RE = Regex("[MLCQZ]|-?\\d*\\.?\\d+(?:e-?\\d+)?")
