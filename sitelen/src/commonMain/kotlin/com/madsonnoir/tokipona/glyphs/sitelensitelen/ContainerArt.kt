package com.madsonnoir.tokipona.glyphs.sitelensitelen

/**
 * Where content may go inside each decorated container, so decorations (the kepeken hand and cuff,
 * the lon bump, the o eye, the tawa wing, the e fingers...) get their own room in the layout instead
 * of being drawn over neighboring words, and the word inside never covers them.
 *
 * Each body is the largest rectangle of the variant's content shape (square, tall 1:2, wide 2:1) that
 * fits clear of the container's decoration, as fractions of the art box (left, top, right, bottom),
 * measured from the glyph sprite. Matching the shape keeps containers from ballooning around their content.
 */
object ContainerArt {
    /** Containers drawn with decorated art instead of a plain box. */
    val DECORATED = setOf("e", "o", "pi", "kepeken", "lon", "tan", "tawa", "sama", "poka")

    /** Art id -> its content body as fractions of the art box (left, top, right, bottom). */
    private val BODIES: Map<String, DoubleArray> = mapOf(
        "tp-c-e" to doubleArrayOf(0.103, 0.158, 0.811, 0.867),
        "tp-c-e-tall" to doubleArrayOf(0.133, 0.05, 0.794, 0.964),
        "tp-c-e-wide" to doubleArrayOf(0.05, 0.14, 0.883, 0.865),
        "tp-c-kepeken" to doubleArrayOf(0.261, 0.65, 0.739, 0.975),
        "tp-c-kepeken-tall" to doubleArrayOf(0.277, 0.511, 0.717, 0.975),
        "tp-c-kepeken-wide" to doubleArrayOf(0.039, 0.269, 0.517, 0.731),
        "tp-c-lon" to doubleArrayOf(0.067, 0.331, 0.547, 0.811),
        "tp-c-lon-tall" to doubleArrayOf(0.121, 0.206, 0.908, 0.967),
        "tp-c-lon-wide" to doubleArrayOf(0.067, 0.177, 0.844, 0.884),
        "tp-c-o" to doubleArrayOf(0.13, 0.206, 0.899, 0.947),
        "tp-c-o-tall" to doubleArrayOf(0.161, 0.258, 0.897, 0.969),
        "tp-c-o-wide" to doubleArrayOf(0.264, 0.204, 0.964, 0.901),
        "tp-c-pi" to doubleArrayOf(0.064, 0.051, 0.928, 0.937),
        "tp-c-pi-tall" to doubleArrayOf(0.082, 0.078, 0.907, 0.911),
        "tp-c-pi-wide" to doubleArrayOf(0.031, 0.208, 0.969, 0.792),
        "tp-c-poka" to doubleArrayOf(0.122, 0.369, 0.902, 0.922),
        "tp-c-poka-tall" to doubleArrayOf(0.153, 0.261, 0.859, 0.956),
        "tp-c-poka-wide" to doubleArrayOf(0.061, 0.147, 0.756, 0.853),
        "tp-c-sama" to doubleArrayOf(0.121, 0.267, 0.906, 0.914),
        "tp-c-sama-tall" to doubleArrayOf(0.149, 0.167, 0.872, 0.95),
        "tp-c-sama-wide" to doubleArrayOf(0.067, 0.154, 0.85, 0.877),
        "tp-c-tan" to doubleArrayOf(0.122, 0.364, 0.91, 0.922),
        "tp-c-tan-tall" to doubleArrayOf(0.153, 0.256, 0.869, 0.956),
        "tp-c-tan-wide" to doubleArrayOf(0.058, 0.153, 0.758, 0.869),
        "tp-c-tawa" to doubleArrayOf(0.117, 0.191, 0.75, 0.906),
        "tp-c-tawa-tall" to doubleArrayOf(0.17, 0.3, 0.847, 0.961),
        "tp-c-tawa-wide" to doubleArrayOf(0.075, 0.179, 0.869, 0.913),
    )

    /**
     * The largest clear rectangle inside each container's outline (any shape), measured from the sprite.
     * Content is drawn filling this; [BODIES] still decides the container's size, so it doesn't balloon.
     */
    private val CLEAR: Map<String, DoubleArray> = mapOf(
        "tp-c-e" to doubleArrayOf(0.142, 0.121, 0.796, 0.91),
        "tp-c-e-tall" to doubleArrayOf(0.086, 0.073, 0.825, 0.942),
        "tp-c-e-wide" to doubleArrayOf(0.072, 0.087, 0.868, 0.953),
        "tp-c-kepeken" to doubleArrayOf(0.086, 0.647, 0.857, 0.945),
        "tp-c-kepeken-tall" to doubleArrayOf(0.077, 0.505, 0.866, 0.935),
        "tp-c-kepeken-wide" to doubleArrayOf(0.077, 0.158, 0.523, 0.952),
        "tp-c-lon" to doubleArrayOf(0.105, 0.204, 0.484, 0.883),
        "tp-c-lon-tall" to doubleArrayOf(0.029, 0.199, 0.908, 0.929),
        "tp-c-lon-wide" to doubleArrayOf(0.097, 0.049, 0.801, 0.944),
        "tp-c-o" to doubleArrayOf(0.042, 0.201, 0.988, 0.905),
        "tp-c-o-tall" to doubleArrayOf(0.087, 0.252, 0.969, 0.926),
        "tp-c-o-wide" to doubleArrayOf(0.26, 0.143, 0.924, 0.986),
        "tp-c-pi" to doubleArrayOf(0.062, 0.043, 0.937, 0.937),
        "tp-c-pi-tall" to doubleArrayOf(0.064, 0.084, 0.936, 0.895),
        "tp-c-pi-wide" to doubleArrayOf(0.082, 0.073, 0.91, 0.927),
        "tp-c-poka" to doubleArrayOf(0.096, 0.367, 0.933, 0.902),
        "tp-c-poka-tall" to doubleArrayOf(0.074, 0.254, 0.955, 0.908),
        "tp-c-poka-wide" to doubleArrayOf(0.106, 0.074, 0.76, 0.955),
        "tp-c-sama" to doubleArrayOf(0.123, 0.265, 0.906, 0.914),
        "tp-c-sama-tall" to doubleArrayOf(0.099, 0.191, 0.93, 0.927),
        "tp-c-sama-wide" to doubleArrayOf(0.089, 0.099, 0.824, 0.93),
        "tp-c-tan" to doubleArrayOf(0.099, 0.361, 0.93, 0.904),
        "tp-c-tan-tall" to doubleArrayOf(0.094, 0.252, 0.935, 0.93),
        "tp-c-tan-wide" to doubleArrayOf(0.084, 0.094, 0.762, 0.935),
        "tp-c-tawa" to doubleArrayOf(0.133, 0.167, 0.733, 0.93),
        "tp-c-tawa-tall" to doubleArrayOf(0.077, 0.28, 0.952, 0.912),
        "tp-c-tawa-wide" to doubleArrayOf(0.089, 0.109, 0.836, 0.951),
    )

    /**
     * Where each artwork's outline paths reach, as fractions of its box (left, top, right, bottom), measured
     * on the path geometry. The art is drawn so its outlines sit on the cell's edges, so stacked containers
     * meet. Gaps left by decorations (a box whose bump, not its body, reaches the edge) are closed per glyph
     * afterward by [SsOcclusion.closeGaps].
     */
    private val INK: Map<String, DoubleArray> = mapOf(
        "tp-c-e" to doubleArrayOf(0.047, 0.047, 0.982, 0.982),
        "tp-c-e-tall" to doubleArrayOf(0.038, 0.026, 0.987, 0.988),
        "tp-c-e-wide" to doubleArrayOf(0.022, 0.038, 0.999, 1.000),
        "tp-c-kepeken" to doubleArrayOf(0.040, 0.027, 0.984, 0.989),
        "tp-c-kepeken-tall" to doubleArrayOf(0.040, 0.021, 0.984, 0.991),
        "tp-c-kepeken-wide" to doubleArrayOf(0.020, 0.040, 0.992, 0.984),
        "tp-c-lon" to doubleArrayOf(0.044, 0.044, 0.983, 0.983),
        "tp-c-lon-wide" to doubleArrayOf(0.023, 0.000, 1.000, 0.992),
        "tp-c-o" to doubleArrayOf(0.013, 0.000, 1.000, 0.961),
        "tp-c-o-tall" to doubleArrayOf(0.055, 0.013, 1.000, 1.000),
        "tp-c-o-wide" to doubleArrayOf(0.023, 0.113, 1.000, 1.000),
        "tp-c-poka" to doubleArrayOf(0.043, 0.031, 0.983, 0.987),
        "tp-c-poka-tall" to doubleArrayOf(0.043, 0.021, 0.983, 0.991),
        "tp-c-poka-wide" to doubleArrayOf(0.021, 0.043, 0.991, 0.983),
        "tp-c-sama" to doubleArrayOf(0.043, 0.036, 0.983, 0.984),
        "tp-c-sama-tall" to doubleArrayOf(0.043, 0.024, 0.983, 0.990),
        "tp-c-sama-wide" to doubleArrayOf(0.024, 0.043, 0.990, 0.983),
        "tp-c-tan" to doubleArrayOf(0.043, 0.031, 0.983, 0.988),
        "tp-c-tan-tall" to doubleArrayOf(0.043, 0.021, 0.983, 0.991),
        "tp-c-tan-wide" to doubleArrayOf(0.021, 0.043, 0.991, 0.983),
        "tp-c-tawa" to doubleArrayOf(0.066, 0.000, 1.000, 1.000),
        "tp-c-tawa-tall" to doubleArrayOf(0.043, 0.021, 0.983, 0.991),
        "tp-c-tawa-wide" to doubleArrayOf(0.022, 0.000, 1.000, 1.000),
    )

    /**
     * How far the art's outline reaches, as viewBox fractions (left, top, right, bottom); used to place the art so its lines meet the cell edge.
     */
    fun ink(id: String): DoubleArray = INK[id] ?: doubleArrayOf(0.0, 0.0, 1.0, 1.0)

    /** Where content is drawn inside the art: the largest clear area, falling back to the sizing body. */
    fun clear(id: String): DoubleArray? = CLEAR[id] ?: BODIES[id]

    /** Art id for a separator, picked by the shape of its content (as the original renderer does). */
    fun idFor(separator: String, content: SSize): String {
        val ratio = content.ratio
        return when {
            ratio > 1.5 -> "tp-c-$separator-wide"
            ratio < 0.667 -> "tp-c-$separator-tall"
            else -> "tp-c-$separator"
        }
    }

    /**
     * The art's main body as viewBox fractions, used to size the container around its content; null if [id] isn't decorated art.
     */
    fun body(id: String): DoubleArray? = BODIES[id]

    /** Outer size the container needs so its content fits exactly in the clear body. */
    fun outerSize(id: String, content: SSize): SSize {
        val body = BODIES[id] ?: return content
        return SSize(content.width / (body[2] - body[0]), content.height / (body[3] - body[1]))
    }
}
