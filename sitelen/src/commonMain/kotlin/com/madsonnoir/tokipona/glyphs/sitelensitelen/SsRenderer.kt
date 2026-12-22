package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.abs
import kotlin.math.max

/*
 * Kotlin port of the renderer in sitelen-sitelen-renderer by Olaf Janssen (MIT License).
 * Instead of writing nested SVG it resolves every glyph to one scale+translate transform,
 * producing a flat list of draw operations that Compose (or a test) can draw.
 */

/** x' = sx * x + tx, y' = sy * y + ty */
data class Affine(val scaleX: Double, val scaleY: Double, val translateX: Double, val translateY: Double) {
    /** this ∘ other: apply [other] first, then this. */
    operator fun times(other: Affine) = Affine(scaleX * other.scaleX, scaleY * other.scaleY, scaleX * other.translateX + translateX, scaleY * other.translateY + translateY)
    /** Maps an x coordinate. */
    fun x(value: Double) = scaleX * value + translateX
    /** Maps a y coordinate. */
    fun y(value: Double) = scaleY * value + translateY

    companion object {
        /** Maps viewBox ([viewX], [viewY], [viewWidth], [viewHeight]) onto the rect ([x], [y], [width], [height]), preserveAspectRatio="none". */
        fun viewport(viewX: Double, viewY: Double, viewWidth: Double, viewHeight: Double, x: Double, y: Double, width: Double, height: Double) =
            Affine(width / viewWidth, height / viewHeight, x - viewX * width / viewWidth, y - viewY * height / viewHeight)

        /** Uniform scale by (s0, s1) about (cx, cy). */
        fun scaleAbout(scaleX: Double, scaleY: Double, centerX: Double, centerY: Double) = Affine(scaleX, scaleY, centerX - scaleX * centerX, centerY - scaleY * centerY)
    }
}

/**
 * One shape in a finished drawing: a glyph, the li box, or a cloud. All coordinates are in the [SsPicture]'s viewBox.
 */
sealed class DrawOp {
    /** Draw sprite symbol [id], whose viewBox is mapped by [transform] into picture coordinates. */
    data class Symbol(val id: String, val x: Double, val y: Double, val width: Double, val height: Double, val transform: Affine) : DrawOp()
    /**
     * The "li" container, or the capsule around a spelled-out word: a plain rounded rectangle (already in picture
     * coordinates). [colorKey] says whose color fills it: [SsColorSet.LI_BOX], or [SsColorSet.CLOUD] for a capsule,
     * so a color picked for spelled-out words stays when switching between cloud and capsule.
     */
    data class RoundRect(
        val left: Double, val top: Double, val right: Double, val bottom: Double, val radiusX: Double, val radiusY: Double,
        val colorKey: String = SsColorSet.LI_BOX,
    ) : DrawOp()
    /** A cartoon-cloud container around a spelled-out word that has no glyph (picture coordinates). */
    data class Cloud(val left: Double, val top: Double, val right: Double, val bottom: Double) : DrawOp()
}

/** A finished sentence drawing: its shapes in drawing order, and the viewBox they are measured in. */
data class SsPicture(
    /** The shapes, in drawing order. */
    val drawOps: List<DrawOp>,
    /** Picture viewBox: draw ops are in these coordinates. */
    val viewX: Double, val viewY: Double, val viewWidth: Double, val viewHeight: Double,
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
        val drawOps = mutableListOf<DrawOp>()
        val xSize = compounds.maxOfOrNull { it.size.width } ?: 0.0
        val ySize = compounds.sumOf { it.size.height * xSize / it.size.width }
        val pictureWidth = xSize * 100; val pictureHeight = ySize * 100

        var yPosition = 0.0
        for (option in compounds) {
            val innerWidth = xSize * 100
            val innerHeight = option.size.height * xSize / option.size.width * 100
            val transform = Affine.viewport(0.0, 0.0, 100.0, 100.0, 0.0, yPosition, innerWidth, innerHeight)
            renderPart(option, transform, null, null, null, drawOps)
            yPosition += innerHeight
        }
        return SsPicture(
            drawOps,
            viewX = -(pictureWidth * scaleSkew - pictureWidth) / 2, viewY = -(pictureHeight * scale - pictureHeight) / 2,
            viewWidth = pictureWidth * scaleSkew, viewHeight = pictureHeight * scale,
        )
    }

    /** How [separator]'s container is drawn: itself, except that a spelled-out word's "cloud" is a "li" box when it's a capsule. */
    private fun shapeOf(separator: String?): String? = if (separator == "cloud" && config.capsules) "li" else separator

    private fun containerId(separator: String, ratio: Double): String = when {
        ratio > 1.5 -> "tp-c-$separator-wide"
        ratio < 0.667 -> "tp-c-$separator-tall"
        else -> "tp-c-$separator"
    }

    private fun drawSeparator(
        option: LOption, separator: String, transform: Affine, separatorScales: DoubleArray,
        boxX: Double, boxY: Double, boxWidth: Double, boxHeight: Double, radiusX: Double, radiusY: Double, drawOps: MutableList<DrawOp>,
    ) {
        val matrix = transform * Affine.scaleAbout(separatorScales[0], separatorScales[1], boxX + boxWidth / 2, boxY + boxHeight / 2)
        drawOps += when (shapeOf(separator)) {
            "li" -> {
                DrawOp.RoundRect(
                    matrix.x(boxX),
                    matrix.y(boxY),
                    matrix.x(boxX + boxWidth),
                    matrix.y(boxY + boxHeight),
                    radiusX * matrix.scaleX,
                    radiusY * matrix.scaleY,
                    colorKey = if (separator == "cloud") SsColorSet.CLOUD else SsColorSet.LI_BOX,
                )
            }
            "cloud" -> {
                DrawOp.Cloud(matrix.x(boxX), matrix.y(boxY), matrix.x(boxX + boxWidth), matrix.y(boxY + boxHeight))
            }
            else -> {
                DrawOp.Symbol(containerId(separator, option.ratio), boxX, boxY, boxWidth, boxHeight, matrix)
            }
        }
    }

    private fun renderPart(
        option: LOption,
        transform: Affine,
        position: SPos?,
        sizeParent: SSize?,
        sizeParentNormed: SSize?,
        drawOps: MutableList<DrawOp>,
        /** Inside a drawn container (li, e, lon, cartouche, cloud...): glyphs keep their original sizing. */
        boxed: Boolean = false,
    ) {
        val glyphScale = scale
        val childrenBoxed = boxed || option.separator != null
        val separatorScales = separatorScale(option, glyphScale)
        val containerScale = containerScale(option, glyphScale)
        var inner = transform

        if (position == null && option.separator != null) {
            val width = option.size.width * 100; val height = option.size.height * 100
            val maxSize = max(option.size.width, option.size.height)
            drawSeparator(
                option, option.separator, transform, separatorScales, 0.0, 0.0, width, height,
                15.0 / option.size.width * maxSize / separatorScales[0], 15.0 / option.size.height * maxSize / separatorScales[1], drawOps,
            )
        }

        if (position != null && sizeParent != null && sizeParentNormed != null) {
            val boxX = position.x * 100 / sizeParentNormed.width
            val boxY = position.y * 100 / sizeParentNormed.height
            val boxWidth = sizeParent.width * 100 / sizeParentNormed.width
            val boxHeight = sizeParent.height * 100 / sizeParentNormed.height
            val art = option.art
            val body = art?.let { ContainerArt.clear(it) }
            if (art != null && body != null) {
                // Decorated container: the art fills its own (enlarged) cell exactly, and the content sits
                // inside the clear body, inset so the 1.2x glyphs don't spill onto the decoration.
                // stretch the art a touch so its ink, not its (slightly larger) box, fills the cell
                val ink = ContainerArt.ink(art)
                val inkScaleX = boxWidth / (ink[2] - ink[0]); val inkScaleY = boxHeight / (ink[3] - ink[1])
                val dx = boxX - ink[0] * inkScaleX; val dy = boxY - ink[1] * inkScaleY
                drawOps += DrawOp.Symbol(art, dx, dy, inkScaleX, inkScaleY, transform)
                // The content is stretched to fill the clear area (each axis on its own). No extra padding:
                // the clear area already stops short of the decoration.
                val pad = overhang(glyphScale) * 100
                val bodyWidth = (body[2] - body[0]) * inkScaleX; val bodyHeight = (body[3] - body[1]) * inkScaleY
                val glyphX = 0.0; val glyphY = 0.0
                inner = transform * Affine.viewport(
                    -pad, -pad, 100 + 2 * pad, 100 + 2 * pad,
                    dx + body[0] * inkScaleX + glyphX, dy + body[1] * inkScaleY + glyphY, bodyWidth - 2 * glyphX, bodyHeight - 2 * glyphY,
                )
            } else if (option.separator != null) {
                val maxSize = max(sizeParent.width, sizeParent.height)
                drawSeparator(
                    option, option.separator, transform, separatorScales, boxX, boxY, boxWidth, boxHeight,
                    15.0 / sizeParentNormed.width * maxSize / separatorScales[0],
                    15.0 / sizeParentNormed.height * maxSize / separatorScales[1], drawOps,
                )
            }
            if (body == null) {
                val viewWidth = 100 * containerScale
                val viewX = separatorScales[2] - (viewWidth - 100) / 2
                val viewY = (if (option.type == LayoutType.PUNCTUATION) 20.0 else separatorScales[3]) - (viewWidth - 100) / 2
                inner = transform * Affine.viewport(viewX, viewY, viewWidth, viewWidth, boxX, boxY, boxWidth, boxHeight)
                // a cloud's puffs bulge inward: shrink its syllables a little so they get room above and below
                val stretchy = option.separator == "cloud" || option.separator == "li" ||
                    (option.separator == "cartouche" && config.stretchCartouches)
                if (stretchy) {
                    // height: shrink evenly so the syllables get padding above and below
                    val even = Affine.scaleAbout(config.cloudInset, config.cloudInset, boxX + boxWidth / 2, boxY + boxHeight / 2) *
                        Affine.viewport(viewX, viewY, viewWidth, viewWidth, boxX, boxY, boxWidth, boxHeight)
                    inner = if (config.stretchToFill) {
                        val isCloud = shapeOf(option.separator) == "cloud"
                        // Measure the padding the even shrink leaves on each side (glyphs' drawn edge to the
                        // container's inner edge), use the tighter one as the padding all round, then stretch
                        // the glyphs evenly to fill up to it.
                        val centerX = boxX + boxWidth / 2; val centerY = boxY + boxHeight / 2
                        val cloudWidth = boxWidth * separatorScales[0]; val cloudHeight = boxHeight * separatorScales[1]
                        val pictureScaleX = abs(transform.scaleX); val pictureScaleY = abs(transform.scaleY)           // box units -> picture units
                        // the container's clear inside, in box units
                        val innerLeft: Double; val innerTop: Double; val innerRight: Double; val innerBottom: Double
                        if (isCloud) {
                            val puffRadius = minOf(cloudWidth * pictureScaleX, cloudHeight * pictureScaleY) * 0.2      // puff radius, as cloudPuffs draws it
                            innerLeft = centerX - cloudWidth / 2 + puffRadius / pictureScaleX; innerRight = centerX + cloudWidth / 2 - puffRadius / pictureScaleX
                            innerTop = centerY - cloudHeight / 2 + puffRadius / pictureScaleY; innerBottom = centerY + cloudHeight / 2 - puffRadius / pictureScaleY
                        } else if (shapeOf(option.separator) == "li") {
                            // the li rectangle (or a capsule) is drawn in code: its inside is the box less a line's width
                            val edgeInset = minOf(cloudWidth * pictureScaleX, cloudHeight * pictureScaleY) * 0.03
                            innerLeft = centerX - cloudWidth / 2 + edgeInset / pictureScaleX; innerRight = centerX + cloudWidth / 2 - edgeInset / pictureScaleX
                            innerTop = centerY - cloudHeight / 2 + edgeInset / pictureScaleY; innerBottom = centerY + cloudHeight / 2 - edgeInset / pictureScaleY
                        } else {
                            // measured from the cartouche artwork (see CARTOUCHE_BODIES)
                            val body = CARTOUCHE_BODIES.getValue(containerId("cartouche", option.ratio))
                            innerLeft = centerX + (body[0] - 0.5) * cloudWidth; innerRight = centerX + (body[2] - 0.5) * cloudWidth
                            innerTop = centerY + (body[1] - 0.5) * cloudHeight; innerBottom = centerY + (body[3] - 0.5) * cloudHeight
                        }
                        val over = overhang(scale)                         // glyphs draw this far past their cell
                        val cellHeight = 100.0 / option.size.height; val cellWidth = 100.0 / option.size.width
                        val paddingY = (even.translateY - over * cellHeight * even.scaleY - innerTop) * pictureScaleY
                        val paddingX = (even.translateX - over * cellWidth * even.scaleX - innerLeft) * pictureScaleX
                        // never more than a set share of the short side, so a layout that starts out small
                        // still grows into its container
                        val short = minOf((innerRight - innerLeft) * pictureScaleX, (innerBottom - innerTop) * pictureScaleY)
                        val pad = minOf(paddingX, paddingY, config.containerPad * short).coerceAtLeast(0.0)
                        // fill both directions up to that padding (never shrinking below the even fit): a row
                        // is already at it top and bottom so it only widens, a column only grows taller
                        val usableWidth = (innerRight - innerLeft - 2 * pad / pictureScaleX) / (1 + 2 * over * cellWidth / 100)
                        val usableHeight = (innerBottom - innerTop - 2 * pad / pictureScaleY) / (1 + 2 * over * cellHeight / 100)
                        val fillScaleX = maxOf(usableWidth / 100, even.scaleX); val fillScaleY = maxOf(usableHeight / 100, even.scaleY)
                        transform * Affine(
                            fillScaleX, fillScaleY,
                            if (fillScaleX > even.scaleX) (innerLeft + innerRight) / 2 - 50 * fillScaleX else even.translateX,
                            if (fillScaleY > even.scaleY) (innerTop + innerBottom) / 2 - 50 * fillScaleY else even.translateY,
                        )
                    } else {
                        transform * even
                    }
                }
            }
        }

        val containers = mutableListOf<Triple<LOption, SPos, SSize>>()
        for (placed in option.state.units) {
            when (val unit = placed.unit) {
                is LUnit.Container -> containers += Triple(
                    LOption(unit.type, unit.separator, LState(unit.units, unit.contentSize ?: unit.size, emptyList()), unit.contentSize ?: unit.size, unit.art),
                    placed.position, placed.size,
                )
                else -> renderGlyph(placed, inner, option.size, glyphScale, drawOps, fill = config.fillCells && !childrenBoxed)
            }
        }
        for ((nested, nestedPosition, nestedSize) in containers.asReversed()) {
            renderPart(nested, inner, nestedPosition, nestedSize, option.size, drawOps, childrenBoxed)
        }
    }

    /**
     * Room a container keeps between its edge and its glyph cells, per side, as a share of a cell. This is
     * the 1.2x glyph allowance of the original renderer; it stays even when glyphs fill their cells
     * ([RenderConfig.fillCells]), so words keep their padding inside containers.
     */
    private fun overhang(glyphScale: Double) = (glyphScale - 1) / 2

    private fun renderGlyph(placed: Placed, transform: Affine, container: SSize, glyphScale: Double, drawOps: MutableList<DrawOp>, fill: Boolean) {
        val boxX = placed.position.x * 100 / container.width
        val boxY = placed.position.y * 100 / container.height
        val boxWidth = placed.size.width * 100 / container.width
        val boxHeight = placed.size.height * 100 / container.height
        val (id, isWord) = when (val unit = placed.unit) {
            is LUnit.Word -> "tp-wg-${unit.token}" to (unit.token !in PUNCTUATION_TOKENS)
            is LUnit.Syllable -> "tp-syl-${unit.token}" to true
            is LUnit.Container -> return
        }
        val ink = if (fill && isWord) inkBounds(id) else null
        if (ink == null) {
            drawOps += DrawOp.Symbol(id, boxX, boxY, boxWidth, boxHeight, transform * Affine.scaleAbout(glyphScale, glyphScale, boxX + boxWidth / 2, boxY + boxHeight / 2))
            return
        }
        // Stretch so the ink spans the cell; when ink and cell differ in shape, fill the tighter direction
        // and stretch the other at most maxGlyphStretch past proportion. Center the ink in the cell.
        val inkScaleX = 1 / (ink[2] - ink[0]); val inkScaleY = 1 / (ink[3] - ink[1])
        val even = minOf(inkScaleX, inkScaleY)
        val stretchX = minOf(inkScaleX, even * config.maxGlyphStretch); val stretchY = minOf(inkScaleY, even * config.maxGlyphStretch)
        val drawWidth = boxWidth * stretchX; val drawHeight = boxHeight * stretchY
        val dx = boxX + boxWidth / 2 - (ink[0] + ink[2]) / 2 * drawWidth
        val dy = boxY + boxHeight / 2 - (ink[1] + ink[3]) / 2 * drawHeight
        drawOps += DrawOp.Symbol(id, dx, dy, drawWidth, drawHeight, transform)
    }

    private fun near1(ratio: Double) = abs(ratio - 1.0) < 1e-6

    private fun separatorScale(option: LOption, base: Double): DoubleArray {
        val ratio = option.ratio
        val scales = doubleArrayOf(base * if (ratio < 0.667) 1.2 else 0.92, base * if (ratio < 0.667) 0.9 else 0.92, 0.0, 0.0)
        when (val separator = shapeOf(option.separator)) {
            "li" -> { scales[0] = base * if (ratio < 0.667) 1.2 else 0.88; scales[1] = base * if (ratio < 0.667) 0.9 else 0.88 }
            "o" -> when {
                near1(ratio) -> { scales[1] = base; scales[3] = -10.0 }
                ratio < 0.667 -> { scales[0] = base; scales[1] = base * 0.88; scales[3] = -15.0 }
                ratio > 1.5 -> { scales[1] = base; scales[2] = -15.0; scales[3] = -10.0 }
            }
            "e" -> when {
                near1(ratio) -> { scales[0] = base; scales[2] = 10.0 }
                ratio > 1.5 -> scales[2] = 5.0
            }
            "tawa" -> when {
                near1(ratio) -> { scales[0] = base * 0.9; scales[1] = base * 0.9; scales[2] = 5.0; scales[3] = -10.0 }
                ratio < 0.667 -> { scales[0] = base * 0.9; scales[3] = -10.0 }
                ratio > 1.5 -> scales[2] = 10.0
            }
            "poka", "sama", "kepeken", "tan", "lon" -> when {
                near1(ratio) -> {
                    scales[0] = base * 0.9; scales[1] = base * 1.1
                    scales[3] = if (separator == "sama" || separator == "lon") -15.0 else -20.0
                }
                ratio < 0.667 -> { scales[0] = base * 0.9; scales[3] = -10.0 }
                ratio > 1.5 -> scales[2] = 10.0
            }
        }
        return scales
    }

    private fun containerScale(option: LOption, base: Double): Double {
        var scale = if (option.separator != null) base * 1.1 else 1.02
        val ratio = option.ratio
        when (option.separator) {
            "e", "tawa" -> if (near1(ratio)) scale = base * 1.2
            "tan" -> when {
                ratio > 1.5 -> scale = base * 1.2
                near1(ratio) -> scale = base * 1.4
                ratio < 0.667 -> scale = base * 1.2
            }
            "kepeken" -> if (ratio !in 0.667..1.5) scale = base * 1.2
            "lon" -> if (near1(ratio)) scale = base * 1.3
        }
        return scale
    }
}

/**
 * Clear inside each cartouche outline as fractions of its artwork box (left, top, right, bottom),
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
    val width = right - left; val height = bottom - top
    val radius = minOf(width, height) * 0.2             // puff radius
    val innerLeft = left + radius; val it = top + radius; val innerRight = right - radius; val innerBottom = bottom - radius
    val puffs = mutableListOf<DoubleArray>()
    fun edge(x0: Double, y0: Double, x1: Double, y1: Double) {
        val length = kotlin.math.hypot(x1 - x0, y1 - y0)
        val count = maxOf(1, kotlin.math.round(length / (radius * 1.7)).toInt())
        for (i in 0 until count) {
            val fraction = i.toDouble() / count
            // alternate puff sizes a little so it reads as a cloud, not a gear
            val puffRadius = radius * (if (i % 2 == 0) 1.0 else 0.7)
            puffs += doubleArrayOf(x0 + (x1 - x0) * fraction, y0 + (y1 - y0) * fraction, puffRadius)
        }
    }
    edge(innerLeft, it, innerRight, it); edge(innerRight, it, innerRight, innerBottom); edge(innerRight, innerBottom, innerLeft, innerBottom); edge(innerLeft, innerBottom, innerLeft, it)
    return puffs
}
