package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Bucket fill for sitelen sitelen glyphs, like the paint bucket in a paint program: a fill covers the white area
 * enclosed by lines around the point it was poured at, and stops at every line.
 *
 * Each glyph is drawn once onto a grid of [RESOLUTION] cells across its longer side, the way it looks on screen:
 * its paths in drawing order, white fills as white, black fills and lines as ink (lines a little thinner than they
 * are ever drawn, so an area never reaches past a line that shows). The white cells are then split into enclosed
 * areas (4-connected). Everything is computed once per glyph and cached; it's safe to use from any thread.
 */
class SsBucket(private val glyphs: SsGlyphs) {

    /** A glyph's grid: per cell, the enclosed area it belongs to (0 or more), [INK] or [OUTSIDE]. */
    private class Raster(
        val columns: Int,
        val rows: Int,
        /** Glyph units per cell. */
        val cell: Double,
        val originX: Double,
        val originY: Double,
        val viewWidth: Double,
        val viewHeight: Double,
        /** Area number per cell (row-major), or [INK] / [OUTSIDE]. */
        val areas: IntArray,
        /** How many areas there are. */
        val areaCount: Int,
    ) {
        /** The cell under ([x], [y]) given as fractions (0..1) of the glyph's viewBox, or null off the grid. */
        fun cellAt(x: Double, y: Double): Int? {
            val column = floor((x * viewWidth) / cell).toInt()
            val row = floor((y * viewHeight) / cell).toInt()
            return if (column in 0 until columns && row in 0 until rows) row * columns + column else null
        }
    }

    /** Grids by glyph id (null for an unknown glyph). */
    private val rasters = SharedCache<String, Raster?>(512)

    /** Drawing rectangles by glyph id and area. */
    private val shapes = SharedCache<Pair<String, Int>, List<DoubleArray>>(2048)

    /** The grid for [symbolId], drawn on first use. */
    private fun raster(symbolId: String): Raster? = rasters.getOrPut(symbolId) { draw(symbolId) }

    /**
     * The enclosed area of [symbolId] at ([x], [y]), given as fractions (0..1) of the glyph's viewBox; null on a
     * line, a black part, or outside the glyph (there's nothing to fill there).
     */
    fun areaAt(symbolId: String, x: Double, y: Double): Int? {
        val raster = raster(symbolId) ?: return null
        val cell = raster.cellAt(x, y) ?: return null
        return raster.areas[cell].takeIf { it >= 0 }
    }

    /** How many enclosed areas [symbolId] has. */
    fun areaCount(symbolId: String): Int = raster(symbolId)?.areaCount ?: 0

    /**
     * Where to paint area [area] of [symbolId]: rectangles (left, top, right, bottom in the glyph's own viewBox
     * units). They cover the area and reach a little under the lines around it, so no white shows between the
     * color and a line; draw them clipped to the glyph's white shapes, before the lines.
     */
    fun shape(symbolId: String, area: Int): List<DoubleArray> = shapes.getOrPut(symbolId to area) {
        val raster = raster(symbolId) ?: return@getOrPut emptyList()
        if (area !in 0 until raster.areaCount) return@getOrPut emptyList()
        val inside = BooleanArray(raster.areas.size) { raster.areas[it] == area }
        // grow into the ink around the area (only ink: never into a neighboring area), so the color tucks under
        // the line drawn on top of it
        var frontier = inside.indices.filter { inside[it] }
        repeat(INK_OVERLAP_CELLS) {
            val next = ArrayList<Int>()
            for (index in frontier) {
                val column = index % raster.columns
                val row = index / raster.columns
                for ((dx, dy) in NEIGHBORS) {
                    val c = column + dx; val r = row + dy
                    if (c !in 0 until raster.columns || r !in 0 until raster.rows) continue
                    val neighbor = r * raster.columns + c
                    if (!inside[neighbor] && raster.areas[neighbor] == INK) { inside[neighbor] = true; next += neighbor }
                }
            }
            frontier = next
        }
        // one rectangle per run of cells in a row
        val rectangles = ArrayList<DoubleArray>()
        for (row in 0 until raster.rows) {
            var column = 0
            while (column < raster.columns) {
                if (!inside[row * raster.columns + column]) { column++; continue }
                val start = column
                while (column < raster.columns && inside[row * raster.columns + column]) column++
                rectangles += doubleArrayOf(
                    raster.originX + start * raster.cell, raster.originY + row * raster.cell,
                    raster.originX + column * raster.cell, raster.originY + (row + 1) * raster.cell,
                )
            }
        }
        rectangles
    }

    /**
     * A point inside the white shape [elementIndex] of [symbolId] that is still white once the glyph is drawn
     * (as fractions of the viewBox), for turning a fill of a whole shape into a pour point; null if none shows.
     * Prefers the cell farthest from the shape's edges and lines.
     */
    fun pointInShape(symbolId: String, elementIndex: Int): Pair<Double, Double>? {
        val raster = raster(symbolId) ?: return null
        val element = glyphs.symbols[symbolId]?.elements?.getOrNull(elementIndex) ?: return null
        val polygons = SsOcclusion.flatten(element.pathData)
        var best: Int? = null
        var bestDistance = -1
        for (index in raster.areas.indices) {
            if (raster.areas[index] < 0) continue
            val x = raster.originX + (index % raster.columns + 0.5) * raster.cell
            val y = raster.originY + (index / raster.columns + 0.5) * raster.cell
            if (!insideNonZero(polygons, x, y)) continue
            val distance = distanceToNonArea(raster, index)
            if (distance > bestDistance) { best = index; bestDistance = distance }
        }
        val index = best ?: return null
        return ((index % raster.columns + 0.5) * raster.cell / raster.viewWidth) to ((index / raster.columns + 0.5) * raster.cell / raster.viewHeight)
    }

    /** Cells from [index] to the nearest cell that isn't white (checked along rows and columns, up to 64). */
    private fun distanceToNonArea(raster: Raster, index: Int): Int {
        val column = index % raster.columns; val row = index / raster.columns
        for (step in 1..64) {
            for ((dx, dy) in NEIGHBORS) {
                val c = column + dx * step; val r = row + dy * step
                if (c !in 0 until raster.columns || r !in 0 until raster.rows || raster.areas[r * raster.columns + c] < 0) return step
            }
        }
        return 64
    }

    /** Draws [symbolId] onto a grid and splits its white into enclosed areas. */
    private fun draw(symbolId: String): Raster? {
        val symbol = glyphs.symbols[symbolId] ?: return null
        val cell = max(symbol.viewBoxWidth, symbol.viewBoxHeight) / RESOLUTION
        val columns = max(1, ceil(symbol.viewBoxWidth / cell).toInt())
        val rows = max(1, ceil(symbol.viewBoxHeight / cell).toInt())
        val paint = IntArray(columns * rows) { OUTSIDE }
        val halfLine = max(symbol.viewBoxWidth, symbol.viewBoxHeight) * LINE_SHARE / 2
        fun centerX(column: Int) = symbol.viewBoxX + (column + 0.5) * cell
        fun centerY(row: Int) = symbol.viewBoxY + (row + 0.5) * cell

        for (element in symbol.elements) {
            val polygons = SsOcclusion.flatten(element.pathData)
            if (element.fillWhite || element.fillBlack) {
                val value = if (element.fillBlack) INK else WHITE
                fillNonZero(polygons, rows, columns, ::centerX, ::centerY) { paint[it] = value }
            }
            if (element.stroke) {
                for (polygon in polygons) for (i in 1 until polygon.size) {
                    val ax = polygon[i - 1][0]; val ay = polygon[i - 1][1]; val bx = polygon[i][0]; val by = polygon[i][1]
                    val left = floor((min(ax, bx) - halfLine - symbol.viewBoxX) / cell).toInt().coerceAtLeast(0)
                    val right = ceil((max(ax, bx) + halfLine - symbol.viewBoxX) / cell).toInt().coerceAtMost(columns - 1)
                    val top = floor((min(ay, by) - halfLine - symbol.viewBoxY) / cell).toInt().coerceAtLeast(0)
                    val bottom = ceil((max(ay, by) + halfLine - symbol.viewBoxY) / cell).toInt().coerceAtMost(rows - 1)
                    for (row in top..bottom) for (column in left..right) {
                        if (distanceToSegment(centerX(column), centerY(row), ax, ay, bx, by) <= halfLine) paint[row * columns + column] = INK
                    }
                }
            }
        }

        // number the enclosed white areas
        val areas = IntArray(paint.size) { if (paint[it] == WHITE) UNLABELED else paint[it] }
        var count = 0
        val stack = IntArray(paint.size)
        for (start in areas.indices) {
            if (areas[start] != UNLABELED) continue
            var size = 0
            stack[size++] = start; areas[start] = count
            while (size > 0) {
                val index = stack[--size]
                val column = index % columns; val row = index / columns
                for ((dx, dy) in NEIGHBORS) {
                    val c = column + dx; val r = row + dy
                    if (c !in 0 until columns || r !in 0 until rows) continue
                    val neighbor = r * columns + c
                    if (areas[neighbor] == UNLABELED) { areas[neighbor] = count; stack[size++] = neighbor }
                }
            }
            count++
        }
        return Raster(columns, rows, cell, symbol.viewBoxX, symbol.viewBoxY, symbol.viewBoxWidth, symbol.viewBoxHeight, areas, count)
    }

    companion object {
        /** Grid cells across a glyph's longer side. */
        const val RESOLUTION = 320
        /** Line width used to separate areas, as a share of the glyph's longer side: thinner than lines ever draw. */
        const val LINE_SHARE = 0.008
        /** How many cells a fill reaches under the lines around it. */
        private const val INK_OVERLAP_CELLS = 4

        /** A line or black part. */
        private const val INK = -1
        /** Not covered by the glyph. */
        private const val OUTSIDE = -2
        /** White, before areas are numbered. */
        private const val WHITE = -3
        /** White, not numbered yet. */
        private const val UNLABELED = -4

        /** The four neighbors of a cell. */
        private val NEIGHBORS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        /** Calls [set] for every cell whose center is inside [polygons] (nonzero rule, like the drawing). */
        private inline fun fillNonZero(
            polygons: List<List<DoubleArray>>,
            rows: Int,
            columns: Int,
            centerX: (Int) -> Double,
            centerY: (Int) -> Double,
            set: (Int) -> Unit,
        ) {
            val crossings = ArrayList<Pair<Double, Int>>()
            for (row in 0 until rows) {
                val y = centerY(row)
                crossings.clear()
                for (polygon in polygons) {
                    // a subpath is filled as if closed
                    for (i in polygon.indices) {
                        val a = polygon[i]; val b = polygon[(i + 1) % polygon.size]
                        if ((a[1] <= y) != (b[1] <= y)) {
                            val x = a[0] + (y - a[1]) / (b[1] - a[1]) * (b[0] - a[0])
                            crossings += x to (if (b[1] > a[1]) 1 else -1)
                        }
                    }
                }
                if (crossings.isEmpty()) continue
                crossings.sortBy { it.first }
                var winding = 0
                var k = 0
                for (column in 0 until columns) {
                    val x = centerX(column)
                    while (k < crossings.size && crossings[k].first <= x) { winding += crossings[k].second; k++ }
                    if (winding != 0) set(row * columns + column)
                }
            }
        }

        /** Whether ([x], [y]) is inside [polygons] by the nonzero rule. */
        private fun insideNonZero(polygons: List<List<DoubleArray>>, x: Double, y: Double): Boolean {
            var winding = 0
            for (polygon in polygons) for (i in polygon.indices) {
                val a = polygon[i]; val b = polygon[(i + 1) % polygon.size]
                if ((a[1] <= y) != (b[1] <= y)) {
                    val crossX = a[0] + (y - a[1]) / (b[1] - a[1]) * (b[0] - a[0])
                    if (crossX > x) winding += if (b[1] > a[1]) 1 else -1
                }
            }
            return winding != 0
        }

        /** Distance from ([px], [py]) to the segment from ([ax], [ay]) to ([bx], [by]). */
        private fun distanceToSegment(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
            val dx = bx - ax; val dy = by - ay
            val lengthSquared = dx * dx + dy * dy
            val t = if (lengthSquared == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0.0, 1.0)
            return hypot(px - (ax + t * dx), py - (ay + t * dy))
        }
    }
}
