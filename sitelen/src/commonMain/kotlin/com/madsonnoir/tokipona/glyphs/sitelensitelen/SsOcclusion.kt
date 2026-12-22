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
        val symbol = glyphs.symbols[id] ?: return null
        val strokes = ArrayList<DoubleArray>()
        val fills = ArrayList<List<DoubleArray>>()
        val spacing = max(symbol.viewBoxWidth, symbol.viewBoxHeight) / 60.0
        for (element in symbol.elements) {
            val polys = flatten(element.pathData)
            if (element.stroke) for (polygon in polys) strokes += resample(polygon, spacing)
            if (element.fillWhite || element.fillBlack) fills += polys.filter { it.size >= 3 }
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
        val symbol = glyphs.symbols[id]
        val glyphShape = shape(id)
        val points = glyphShape?.let { it.strokePoints + it.fills.flatten() }.orEmpty()
        val bounds = if (symbol == null || points.isEmpty()) null else doubleArrayOf(
            (points.minOf { it[0] } - symbol.viewBoxX) / symbol.viewBoxWidth, (points.minOf { it[1] } - symbol.viewBoxY) / symbol.viewBoxHeight,
            (points.maxOf { it[0] } - symbol.viewBoxX) / symbol.viewBoxWidth, (points.maxOf { it[1] } - symbol.viewBoxY) / symbol.viewBoxHeight,
        ).takeIf { it[2] - it[0] > 1e-6 && it[3] - it[1] > 1e-6 }
        return bounds
    }

    /**
     * Grows individual glyphs to touch their neighbors. For each word glyph and each direction, it finds the
     * nearest ink of any other drawing in the glyph's own span (the real edge of the box below, not a bump
     * off to the side). If there's a gap, it stretches only that glyph toward it, keeping its opposite edge
     * fixed. A glyph inside a container never grows toward that container's wall, so it keeps its padding.
     * Each glyph stretches at most [maxStretch] per direction overall, so wide gaps narrow without warping.
     */
    fun closeGaps(picture: SsPicture, maxStretch: Double = 1.3): SsPicture {
        val drawOps = picture.drawOps.toMutableList()
        val points = arrayOfNulls<List<DoubleArray>>(drawOps.size)
        fun pts(i: Int): List<DoubleArray> = points[i] ?: inkPoints(drawOps[i]).also { points[i] = it }
        fun box(points: List<DoubleArray>) = doubleArrayOf(points.minOf { it[0] }, points.minOf { it[1] }, points.maxOf { it[0] }, points.maxOf { it[1] })

        // Which containers hold each drawing, judged by its center (a glyph inside a box is drawn a little
        // larger than its space and can poke past the outline, so plain bounding-box containment misses it)
        val startBoxes = drawOps.indices.map { pts(it).takeIf { points -> points.isNotEmpty() }?.let(::box) }
        fun isContainer(drawOp: DrawOp) = drawOp is DrawOp.RoundRect || drawOp is DrawOp.Cloud || (drawOp is DrawOp.Symbol && drawOp.id.startsWith("tp-c-"))
        val holders = drawOps.indices.map { j ->
            val otherBox = startBoxes[j] ?: return@map emptySet<Int>()
            val centerX = (otherBox[0] + otherBox[2]) / 2; val centerY = (otherBox[1] + otherBox[3]) / 2
            drawOps.indices.filter { holder ->
                val holderBox = startBoxes[holder]
                holder != j && holderBox != null && isContainer(drawOps[holder]) && centerX in holderBox[0]..holderBox[2] && centerY in holderBox[1]..holderBox[3] &&
                    (holderBox[2] - holderBox[0]) * (holderBox[3] - holderBox[1]) > (otherBox[2] - otherBox[0]) * (otherBox[3] - otherBox[1]) * 1.3
            }.toSet()
        }

        for (i in drawOps.indices) {
            val drawOp = drawOps[i] as? DrawOp.Symbol ?: continue
            if (word(drawOp) == null || pts(i).isEmpty()) continue
            val own = holders[i]
            var growX = 1.0; var growY = 1.0
            for (direction in Dir.entries) {
                val glyphBox = box(pts(i))
                val width = glyphBox[2] - glyphBox[0]; val height = glyphBox[3] - glyphBox[1]
                if (width <= 0 || height <= 0) continue
                // A glyph never grows through its own container's wall (a drawing that encloses it): that
                // side is padding to keep, whatever lies beyond (a period bar can overlap the wall). Otherwise,
                // grow toward the nearest ink of any other drawing.
                // Something inside another container counts only through that container's outline: grow
                // to the box's edge, not to the glyph inside it. Siblings in our own container still count.
                var gap: Double? = null; var walled = false
                for (j in drawOps.indices) {
                    if (j == i || pts(j).isEmpty()) continue
                    if ((holders[j] - own).isNotEmpty()) continue
                    val candidateGap = nearestGap(direction, glyphBox, pts(j).asSequence()) ?: continue
                    if (j in own) { walled = true; break }
                    if (gap == null || candidateGap < gap) gap = candidateGap
                }
                if (gap == null || walled) continue
                val size = if (direction.vertical) height else width
                if (gap <= size * 0.01) continue // already touching
                val room = maxStretch / (if (direction.vertical) growY else growX)
                val stretch = minOf((size + gap) / size, room)
                if (stretch <= 1.0001) continue
                val scale = when (direction) {
                    Dir.DOWN -> Affine.scaleAbout(1.0, stretch, 0.0, glyphBox[1])
                    Dir.UP -> Affine.scaleAbout(1.0, stretch, 0.0, glyphBox[3])
                    Dir.RIGHT -> Affine.scaleAbout(stretch, 1.0, glyphBox[0], 0.0)
                    Dir.LEFT -> Affine.scaleAbout(stretch, 1.0, glyphBox[2], 0.0)
                }
                if (direction.vertical) growY *= stretch else growX *= stretch
                drawOps[i] = (drawOps[i] as DrawOp.Symbol).let { it.copy(transform = scale * it.transform) }
                points[i] = null
            }
        }
        return picture.copy(drawOps = drawOps)
    }

    /** A direction a glyph can grow in to close a gap. */
    private enum class Dir(val vertical: Boolean) { DOWN(true), UP(true), RIGHT(false), LEFT(false) }

    /** Distance from box [box]'s [direction] side to the nearest ink in the middle of its span, or null if none. */
    private fun nearestGap(direction: Dir, box: DoubleArray, ink: Sequence<DoubleArray>): Double? {
        val width = box[2] - box[0]; val height = box[3] - box[1]
        // only ink facing the glyph's middle counts: a neighbor's corner diagonal to it isn't blocking
        val x0 = box[0] + width * 0.2; val x1 = box[2] - width * 0.2
        val y0 = box[1] + height * 0.2; val y1 = box[3] - height * 0.2
        // Anything past the glyph's center on that side counts; ink already inside the glyph's own edge
        // (a neighbor it overlaps) gives a gap of 0, so it doesn't grow through it to the far side.
        val centerX = (box[0] + box[2]) / 2; val centerY = (box[1] + box[3]) / 2
        return when (direction) {
            Dir.DOWN -> ink.filter { it[0] in x0..x1 && it[1] > centerY }.minOfOrNull { it[1] - box[3] }
            Dir.UP -> ink.filter { it[0] in x0..x1 && it[1] < centerY }.minOfOrNull { box[1] - it[1] }
            Dir.RIGHT -> ink.filter { it[1] in y0..y1 && it[0] > centerX }.minOfOrNull { it[0] - box[2] }
            Dir.LEFT -> ink.filter { it[1] in y0..y1 && it[0] < centerX }.minOfOrNull { box[0] - it[0] }
        }?.coerceAtLeast(0.0)
    }

    /** Ink of a drawing in picture coordinates: line samples and fill outlines; container boxes as their edges. */
    private fun inkPoints(drawOp: DrawOp): List<DoubleArray> = when (drawOp) {
        is DrawOp.Symbol -> {
            val glyphShape = shape(drawOp.id)
            if (glyphShape == null) emptyList() else {
                val transform = total(drawOp)
                (glyphShape.strokePoints + glyphShape.fills.flatten()).map { doubleArrayOf(transform.x(it[0]), transform.y(it[1])) }
            }
        }
        is DrawOp.RoundRect -> rectEdge(drawOp.left, drawOp.top, drawOp.right, drawOp.bottom)
        is DrawOp.Cloud -> rectEdge(drawOp.left, drawOp.top, drawOp.right, drawOp.bottom)
    }

    /** Points along the edges of the box (l, t, r, b), for drawings that have no symbol (the li box, clouds). */
    private fun rectEdge(left: Double, top: Double, right: Double, bottom: Double, steps: Int = 24): List<DoubleArray> = buildList {
        for (step in 0..steps) {
            val edgeX = left + (right - left) * step / steps; val edgeY = top + (bottom - top) * step / steps
            add(doubleArrayOf(edgeX, top)); add(doubleArrayOf(edgeX, bottom)); add(doubleArrayOf(left, edgeY)); add(doubleArrayOf(right, edgeY))
        }
    }

    /** The full transform of [drawOp]: its viewBox into its cell, then its own transform. */
    private fun total(drawOp: DrawOp.Symbol): Affine {
        val symbol = glyphs.symbols.getValue(drawOp.id)
        return drawOp.transform * Affine.viewport(symbol.viewBoxX, symbol.viewBoxY, symbol.viewBoxWidth, symbol.viewBoxHeight, drawOp.x, drawOp.y, drawOp.width, drawOp.height)
    }

    /** The word (or name syllable) [drawOp] draws, or null for punctuation and containers, which are never shrunk. */
    private fun word(drawOp: DrawOp.Symbol): String? = when {
        drawOp.id.startsWith("tp-syl-") -> drawOp.id
        drawOp.id.startsWith("tp-wg-") && drawOp.id.removePrefix("tp-wg-") !in PUNCTUATION -> drawOp.id.removePrefix("tp-wg-")
        else -> null
    }

    /** A drawing's fill polygons in picture coordinates, with their bounding box. */
    private class Placed(val fills: List<List<DoubleArray>>, val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

    /** [drawOp]'s fills and bounds in picture coordinates; null if it draws nothing. */
    private fun place(drawOp: DrawOp): Placed? {
        val polys: List<List<DoubleArray>> = when (drawOp) {
            is DrawOp.RoundRect -> listOf(
                listOf(
                    doubleArrayOf(drawOp.left, drawOp.top), doubleArrayOf(drawOp.right, drawOp.top),
                    doubleArrayOf(drawOp.right, drawOp.bottom), doubleArrayOf(drawOp.left, drawOp.bottom),
                ),
            )
            is DrawOp.Cloud -> listOf(
                listOf(
                    doubleArrayOf(drawOp.left, drawOp.top), doubleArrayOf(drawOp.right, drawOp.top),
                    doubleArrayOf(drawOp.right, drawOp.bottom), doubleArrayOf(drawOp.left, drawOp.bottom),
                ),
            )
            is DrawOp.Symbol -> {
                val glyphShape = shape(drawOp.id) ?: return null
                val transform = total(drawOp)
                glyphShape.fills.map { poly -> poly.map { doubleArrayOf(transform.x(it[0]), transform.y(it[1])) } }
            }
        }
        if (polys.isEmpty()) return null
        var x0 = Double.MAX_VALUE; var y0 = Double.MAX_VALUE; var x1 = -Double.MAX_VALUE; var y1 = -Double.MAX_VALUE
        for (polygon in polys) for (point in polygon) { x0 = min(x0, point[0]); y0 = min(y0, point[1]); x1 = max(x1, point[0]); y1 = max(y1, point[1]) }
        return Placed(polys, x0, y0, x1, y1)
    }

    /** Occlusion (0..1) of every op; null for ops that aren't word/syllable glyphs. */
    fun measure(drawOps: List<DrawOp>): List<Double?> {
        val placed = drawOps.map { place(it) }
        return drawOps.mapIndexed { i, drawOp ->
            if (drawOp !is DrawOp.Symbol || word(drawOp) == null) return@mapIndexed null
            val glyphShape = shape(drawOp.id) ?: return@mapIndexed null
            if (glyphShape.strokePoints.isEmpty()) return@mapIndexed 0.0
            val transform = total(drawOp)
            var hidden = 0
            for (point in glyphShape.strokePoints) {
                val x = transform.x(point[0]); val y = transform.y(point[1])
                for (j in i + 1 until drawOps.size) {
                    val otherPlaced = placed[j] ?: continue
                    if (x < otherPlaced.minX || x > otherPlaced.maxX || y < otherPlaced.minY || y > otherPlaced.maxY) continue
                    if (otherPlaced.fills.any { inside(it, x, y) }) { hidden++; break }
                }
            }
            hidden.toDouble() / glyphShape.strokePoints.size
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
        picture: SsPicture,
        defaultLimit: Double = DEFAULT_LIMIT,
        limits: Map<String, Double> = emptyMap(),
        minScale: Double = 1.0 / 1.2,
        step: Double = 0.96,
        maxRounds: Int = 12,
    ): SsPicture {
        val drawOps = picture.drawOps.toMutableList()
        val factor = DoubleArray(drawOps.size) { 1.0 }
        repeat(maxRounds) {
            val occlusion = measure(drawOps)
            var changed = false
            for (i in drawOps.indices) {
                val drawOp = drawOps[i] as? DrawOp.Symbol ?: continue
                val occluded = occlusion[i] ?: continue
                val word = word(drawOp) ?: continue
                if (occluded <= (limits[word] ?: defaultLimit)) continue
                // shrink the covered glyph first; once it's back to its cell, shrink the glyphs covering it
                val target = if (factor[i] * step >= minScale - 1e-9) i else coveringGlyph(drawOps, i, factor, minScale, step)
                if (target != null && shrink(drawOps, factor, target, step)) changed = true
            }
            if (!changed) return picture.copy(drawOps = drawOps)
        }
        return picture.copy(drawOps = drawOps)
    }

    /** Shrinks glyph [i] by [step] about its center, and records it in [factor]; false if it isn't a glyph. */
    private fun shrink(drawOps: MutableList<DrawOp>, factor: DoubleArray, i: Int, step: Double): Boolean {
        val drawOp = drawOps[i] as? DrawOp.Symbol ?: return false
        val centerX = drawOp.x + drawOp.width / 2; val centerY = drawOp.y + drawOp.height / 2
        drawOps[i] = drawOp.copy(transform = drawOp.transform * Affine.scaleAbout(step, step, centerX, centerY))
        factor[i] *= step
        return true
    }

    /** The later-drawn word glyph that hides the most of glyph [i] and can still shrink. */
    private fun coveringGlyph(drawOps: List<DrawOp>, i: Int, factor: DoubleArray, minScale: Double, step: Double): Int? {
        val drawOp = drawOps[i] as DrawOp.Symbol
        val glyphShape = shape(drawOp.id) ?: return null
        val transform = total(drawOp)
        val counts = HashMap<Int, Int>()
        for (point in glyphShape.strokePoints) {
            val x = transform.x(point[0]); val y = transform.y(point[1])
            for (j in i + 1 until drawOps.size) {
                val other = drawOps[j] as? DrawOp.Symbol ?: continue
                if (word(other) == null || factor[j] * step < minScale - 1e-9) continue
                val otherPlaced = place(other) ?: continue
                if (x < otherPlaced.minX || x > otherPlaced.maxX || y < otherPlaced.minY || y > otherPlaced.maxY) continue
                if (otherPlaced.fills.any { inside(it, x, y) }) { counts[j] = (counts[j] ?: 0) + 1; break }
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
            var isInside = false
            var j = poly.size - 1
            for (i in poly.indices) {
                val xi = poly[i][0]; val yi = poly[i][1]; val xj = poly[j][0]; val yj = poly[j][1]
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) isInside = !isInside
                j = i
            }
            return isInside
        }

        /** Flattens an absolute M/L/C/Q/Z path into polylines (one per subpath). */
        fun flatten(pathData: String): List<List<DoubleArray>> {
            val tokens = PATH_TOKEN_RE.findAll(pathData).map { it.value }.toList()
            val out = ArrayList<List<DoubleArray>>()
            var currentPolygon = ArrayList<DoubleArray>()
            var command = 'M'; var i = 0
            var x = 0.0; var y = 0.0; var startX = 0.0; var startY = 0.0
            fun num() = tokens[i++].toDouble()
            while (i < tokens.size) {
                val token = tokens[i]
                if (token.length == 1 && token[0] in "MLCQZ") {
                    command = token[0]; i++
                    if (command == 'Z') { currentPolygon.add(doubleArrayOf(startX, startY)); x = startX; y = startY }
                    continue
                }
                when (command) {
                    'M' -> {
                        if (currentPolygon.size > 1) out += currentPolygon
                        currentPolygon = ArrayList(); x = num(); y = num(); startX = x; startY = y; currentPolygon.add(doubleArrayOf(x, y)); command = 'L'
                    }
                    'L' -> { x = num(); y = num(); currentPolygon.add(doubleArrayOf(x, y)) }
                    'C' -> {
                        val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num(); val x3 = num(); val y3 = num()
                        for (step in 1..8) {
                            val fraction = step / 8.0; val remaining = 1 - fraction
                            currentPolygon.add(doubleArrayOf(
                                remaining * remaining * remaining * x + 3 * remaining * remaining * fraction * x1 + 3 * remaining * fraction * fraction * x2 + fraction * fraction * fraction * x3,
                                remaining * remaining * remaining * y + 3 * remaining * remaining * fraction * y1 + 3 * remaining * fraction * fraction * y2 + fraction * fraction * fraction * y3,
                            ))
                        }
                        x = x3; y = y3
                    }
                    'Q' -> {
                        val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num()
                        for (step in 1..6) {
                            val fraction = step / 6.0; val remaining = 1 - fraction
                            currentPolygon.add(doubleArrayOf(remaining * remaining * x + 2 * remaining * fraction * x1 + fraction * fraction * x2, remaining * remaining * y + 2 * remaining * fraction * y1 + fraction * fraction * y2))
                        }
                        x = x2; y = y2
                    }
                    else -> i++
                }
            }
            if (currentPolygon.size > 1) out += currentPolygon
            return out
        }

        /** Points every [spacing] units along a polyline. */
        fun resample(points: List<DoubleArray>, spacing: Double): List<DoubleArray> {
            val out = ArrayList<DoubleArray>()
            var carry = 0.0
            for (index in 1 until points.size) {
                val fromX = points[index - 1][0]; val fromY = points[index - 1][1]; val toX = points[index][0]; val toY = points[index][1]
                val length = hypot(toX - fromX, toY - fromY)
                if (length < 1e-9) continue
                var distance = spacing - carry
                while (distance <= length) {
                    val fraction = distance / length
                    out.add(doubleArrayOf(fromX + (toX - fromX) * fraction, fromY + (toY - fromY) * fraction))
                    distance += spacing
                }
                carry = length - (distance - spacing)
            }
            if (out.isEmpty() && points.isNotEmpty()) out.add(points[0])
            return out
        }
    }
}

// Patterns compiled once, not on every call.
/** One SVG path command letter or number. */
private val PATH_TOKEN_RE = Regex("[MLCQZ]|-?\\d*\\.?\\d+(?:e-?\\d+)?")
