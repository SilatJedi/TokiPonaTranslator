package com.madsonnoir.tokipona.glyphs.sitelensitelen

/**
 * Every visual tuning knob of the sitelen sitelen renderer in one place. Pass a different config to
 * compare looks side by side (or, later, to back user settings); [DEFAULT] is the app's look.
 */
data class RenderConfig(
    /** How much of a cloud its syllables fill before stretching; the rest is padding inside the puffs. */
    val cloudInset: Double = 0.8,
    /** Stretch glyphs in clouds (and li boxes) to fill their container up to the padding. */
    val stretchToFill: Boolean = true,
    /** Give name cartouches the same pad-and-fill treatment. */
    val stretchCartouches: Boolean = true,
    /** Most padding a cloud, cartouche or li box keeps around its glyphs, as a share of its short side. */
    val containerPad: Double = 0.06,
    /** Share of a glyph's line work that may be hidden by what's drawn over it before it's shrunk. */
    val occlusionLimit: Double = 0.20,
    /** Per-word occlusion overrides, e.g. "sina" to 0.25. */
    val occlusionLimits: Map<String, Double> = emptyMap(),
    /** Line width = drawing width / this (1/100 of the width). */
    val strokeDivisor: Double = 100.0,
    /** Thinnest line drawn, in pixels, so tiny previews stay legible. */
    val minStrokePx: Float = 2.4f,
    /** Cloud outline weight relative to the glyph lines inside it. */
    val cloudStrokeFactor: Float = 1.2f,
    /**
     * Size each freestanding glyph by its measured ink so it fills its cell and touches its neighbors,
     * instead of a fixed 1.2x allowance for the empty margins in its artwork. Glyphs inside a container
     * (li, e, lon, cartouche, cloud...) keep the original sizing, so they keep their padding.
     */
    val fillCells: Boolean = true,
    /** When filling, how far a glyph may be stretched out of proportion (1.3 = 30%). */
    val maxGlyphStretch: Double = 1.3,
    /** After layout, stretch individual glyphs that have a gap toward the neighbor across it. */
    val closeGaps: Boolean = true,
    /** Most a glyph may be stretched in one direction to close a gap (1.3 = 30%). */
    val maxGapStretch: Double = 1.3,
    /**
     * Draw the container of a spelled-out word (one with no glyph) as a capsule, sitelen sitelen's convention for it:
     * a rounded box like li's. False draws a cartoon cloud. The app passes the user's choice.
     */
    val capsules: Boolean = false,
    /** Fill colors for the glyphs' white regions, or null for black and white. Used when drawing only, never by layout. */
    val colors: SsColorSet? = null,
) {
    /** This look with lines [scale] times as thick (kept between [MIN_STROKE_SCALE] and [MAX_STROKE_SCALE]). */
    fun withStrokeScale(scale: Double): RenderConfig {
        val factor = scale.coerceIn(MIN_STROKE_SCALE, MAX_STROKE_SCALE)
        return copy(strokeDivisor = strokeDivisor / factor, minStrokePx = (minStrokePx * factor).toFloat())
    }

    companion object {
        /** The settings the app uses. */
        val DEFAULT = RenderConfig()
        /** Thinnest line-thickness setting, as a share of the default. */
        const val MIN_STROKE_SCALE = 0.5
        /** Thickest line-thickness setting, as a share of the default. */
        const val MAX_STROKE_SCALE = 1.5
    }
}
