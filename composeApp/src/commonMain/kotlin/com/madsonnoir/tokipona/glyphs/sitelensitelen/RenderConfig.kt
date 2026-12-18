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
) {
    companion object {
        val DEFAULT = RenderConfig()
    }
}
