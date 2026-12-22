package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.math.roundToLong

/**
 * One bucket fill: [color] (0xAARRGGBB) poured at ([x], [y]), given as fractions (0..1) of the glyph's viewBox
 * so it lands in the same place whatever size the glyph is drawn. It colors the enclosed white area around that
 * point (see [SsBucket]).
 */
data class SsFill(val x: Double, val y: Double, val color: Long)

/**
 * A named set of fill colors for sitelen sitelen, made with a paint bucket.
 *
 * [fills] maps a color key ([colorKey]: the glyph's id, with a container's tall and wide versions sharing the base
 * container's key) to the fills poured into that glyph, oldest first. An area with no fill stays white; lines and
 * black parts always stay ink.
 *
 * [shapeFills] holds fills from the first version of the format, which colored a whole white shape (by its number
 * among the glyph's white-filled paths) rather than an enclosed area. [SsBucket.migrate] turns them into fills.
 */
data class SsColorSet(
    val name: String,
    val fills: Map<String, List<SsFill>> = emptyMap(),
    val shapeFills: Map<String, Map<Int, Long>> = emptyMap(),
) {
    /** The fills poured into [symbolId] (its container family's, for a container), oldest first. */
    fun fillsFor(symbolId: String): List<SsFill> = fills[colorKey(symbolId)].orEmpty()

    /**
     * Pours [color] at ([x], [y]) (fractions of the viewBox) into [symbolId], like a paint bucket: the enclosed area
     * there takes the color, replacing any fill already in it. A null [color] erases the area back to white.
     * Pouring on a line, a black part or outside the glyph changes nothing. The [CLOUD] and the li box ([LI_BOX])
     * are one area each: a pour anywhere fills the whole inside.
     */
    fun pour(bucket: SsBucket, symbolId: String, x: Double, y: Double, color: Long?): SsColorSet {
        if (symbolId == CLOUD) {
            return copy(fills = if (color == null) fills - CLOUD else fills + (CLOUD to listOf(SsFill(0.5, 0.5, color))))
        }
        val area = bucket.areaAt(symbolId, x, y) ?: return this
        val key = colorKey(symbolId)
        val kept = fills[key].orEmpty().filter { bucket.areaAt(symbolId, it.x, it.y) != area }
        val updated = if (color == null) kept else kept + SsFill(round(x), round(y), color)
        return copy(fills = if (updated.isEmpty()) fills - key else fills + (key to updated))
    }

    /**
     * The one color inside [symbolId] when it's drawn as a single shape, not from its glyph art: the [CLOUD], or
     * the [LI_BOX] (the li container, drawn in code as a rounded box; any fill poured into the li glyph colors it).
     * Null for white.
     */
    fun wholeFill(symbolId: String): Long? = fillsFor(symbolId).lastOrNull()?.color

    /** This set with every fill of [symbolId] removed. */
    fun withoutFills(symbolId: String): SsColorSet = copy(fills = fills - colorKey(symbolId), shapeFills = shapeFills - colorKey(symbolId))

    /**
     * The set as text, one glyph per line, each fill as `x,y=AARRGGBB` (x and y as fractions of the viewBox):
     * ```
     * # sitelen sitelen colors 2
     * name=Spring
     * tp-wg-jan|0.5,0.21=FFF2C14E|0.48,0.7=FF4E9AF2
     * ```
     */
    fun encode(): String = buildString {
        append(HEADER).append('\n')
        append("name=").append(name.replace('\n', ' ').replace('\r', ' ')).append('\n')
        for ((key, list) in fills.entries.sortedBy { it.key }) {
            if (list.isEmpty()) continue
            append(key)
            for (fill in list) append('|').append(number(fill.x)).append(',').append(number(fill.y)).append('=').append(hex(fill.color))
            append('\n')
        }
        // shape fills not yet migrated are kept as they were written (sorted with common code: toSortedMap is JVM-only)
        for ((key, regions) in shapeFills.entries.sortedBy { it.key }) {
            if (regions.isEmpty()) continue
            append(SHAPE_PREFIX).append(key)
            for ((region, color) in regions.entries.sortedBy { it.key }) append('|').append(region).append('=').append(hex(color))
            append('\n')
        }
    }

    companion object {
        /** First line of an encoded set (the format version). */
        const val HEADER = "# sitelen sitelen colors 2"
        /** First line of a set in the first format (whole white shapes, by number). */
        const val HEADER_V1 = "# sitelen sitelen colors 1"
        /** Marks a line of version 1 shape fills kept in a version 2 set. */
        private const val SHAPE_PREFIX = "shapes:"

        /**
         * The color key of the container around a spelled-out word, drawn as a cloud or a capsule (see
         * [RenderConfig.capsules]). It has no glyph art: the renderer draws it. Saved color sets use this name.
         */
        const val CLOUD = "cloud"
        /** The color key of the li container, which pictures draw as a plain rounded box rather than its glyph. */
        const val LI_BOX = "tp-c-li"

        /** The color key for [symbolId]: containers' tall and wide versions share the base container's colors. */
        fun colorKey(symbolId: String): String =
            if (symbolId.startsWith("tp-c-")) symbolId.removeSuffix("-tall").removeSuffix("-wide") else symbolId

        /** Whether [text] starts like an encoded set (either version). */
        fun looksLikeSet(text: String) = text.startsWith(HEADER) || text.startsWith(HEADER_V1)

        /** Reads a set written by [encode], or by the first version of the format. Lines it can't read are skipped. */
        fun decode(text: String): SsColorSet {
            val version1 = text.startsWith(HEADER_V1)
            var name = ""
            val fills = LinkedHashMap<String, List<SsFill>>()
            val shapes = LinkedHashMap<String, Map<Int, Long>>()
            for (line in text.lineSequence()) {
                if (line.isBlank() || line.startsWith("#")) continue
                if (line.startsWith("name=")) { name = line.removePrefix("name="); continue }
                val parts = line.split('|')
                if (version1 || parts[0].startsWith(SHAPE_PREFIX)) {
                    val regions = LinkedHashMap<Int, Long>()
                    for (part in parts.drop(1)) {
                        val region = part.substringBefore('=').toIntOrNull() ?: continue
                        regions[region] = part.substringAfter('=', "").toLongOrNull(16) ?: continue
                    }
                    val key = parts[0].removePrefix(SHAPE_PREFIX)
                    if (key.isNotEmpty() && regions.isNotEmpty()) shapes[key] = regions
                } else {
                    val list = parts.drop(1).mapNotNull { part ->
                        val x = part.substringBefore(',').toDoubleOrNull() ?: return@mapNotNull null
                        val y = part.substringAfter(',').substringBefore('=').toDoubleOrNull() ?: return@mapNotNull null
                        val color = part.substringAfter('=', "").toLongOrNull(16) ?: return@mapNotNull null
                        SsFill(x, y, color)
                    }
                    if (parts[0].isNotEmpty() && list.isNotEmpty()) fills[parts[0]] = list
                }
            }
            return SsColorSet(name, fills, shapes)
        }

        /** [color] as 8 hex digits, AARRGGBB. */
        private fun hex(color: Long): String = (color and 0xFFFFFFFFL).toString(16).uppercase().padStart(8, '0')

        /** [value] rounded to 4 decimals (a pour point needs no more). */
        private fun round(value: Double): Double = (value * 10_000).roundToLong() / 10_000.0

        /** [value] written briefly: "0.5", not "0.5000". */
        private fun number(value: Double): String = round(value).toString().removeSuffix(".0")
    }
}

/**
 * This set with its whole-shape fills (first format) turned into bucket fills: each one is poured at a point inside
 * that shape that still shows white. Shapes that no longer show are dropped.
 */
fun SsColorSet.migrate(glyphs: SsGlyphs, bucket: SsBucket): SsColorSet {
    if (shapeFills.isEmpty()) return this
    var set = copy(shapeFills = emptyMap())
    for ((key, regions) in shapeFills) {
        val shapes = glyphs.fillRegions(key)
        for ((region, color) in regions) {
            val element = shapes.getOrNull(region) ?: continue
            val (x, y) = bucket.pointInShape(key, element) ?: continue
            set = set.pour(bucket, key, x, y, color)
        }
    }
    return set
}

/** The element index of each white-filled shape of [symbolId], in drawing order. */
fun SsGlyphs.fillRegions(symbolId: String): List<Int> =
    symbols[symbolId]?.elements.orEmpty().withIndex().filter { it.value.fillWhite }.map { it.index }

/** Somewhere to keep small text settings (the app's settings store; a map in tests). */
interface SettingsStore {
    /** The saved value, or null if none. */
    fun load(key: String): String?
    /** Saves [value] under [key]. */
    fun save(key: String, value: String)
}

/**
 * Keeps any number of [SsColorSet]s in a [SettingsStore]. Each set is saved under its own id, split into
 * parts of at most [PART_LENGTH] characters (some stores, like Java preferences, cap a value at 8 KB);
 * the list of ids is kept under [KEY_IDS].
 */
class SsColorSetStore(private val settings: SettingsStore) {

    /** A saved set and its id. */
    data class Entry(val id: String, val set: SsColorSet)

    /** Every saved set, in the order they were created. */
    fun all(): List<Entry> = ids().mapNotNull { id -> read(id)?.let { Entry(id, it) } }

    /** Saves [set] under [id], or under a new id when [id] is null; returns the id. */
    fun save(set: SsColorSet, id: String? = null): String {
        val ids = ids()
        val key = id ?: newId(ids)
        val text = set.encode()
        val parts = text.chunked(PART_LENGTH).ifEmpty { listOf("") }
        parts.forEachIndexed { i, part -> settings.save("$PREFIX$key.$i", part) }
        settings.save("$PREFIX$key.parts", "${parts.size}")
        if (key !in ids) settings.save(KEY_IDS, (ids + key).joinToString(","))
        return key
    }

    /** Removes the set [id] (its parts are emptied: the store has no delete). */
    fun delete(id: String) {
        val count = settings.load("$PREFIX$id.parts")?.toIntOrNull() ?: 0
        for (i in 0 until count) settings.save("$PREFIX$id.$i", "")
        settings.save("$PREFIX$id.parts", "0")
        settings.save(KEY_IDS, (ids() - id).joinToString(","))
    }

    /** The saved ids. */
    private fun ids(): List<String> = settings.load(KEY_IDS).orEmpty().split(',').filter { it.isNotBlank() }

    /** The set saved under [id], or null if it's missing. */
    private fun read(id: String): SsColorSet? {
        val count = settings.load("$PREFIX$id.parts")?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val text = (0 until count).joinToString("") { settings.load("$PREFIX$id.$it").orEmpty() }
        return if (SsColorSet.looksLikeSet(text)) SsColorSet.decode(text) else null
    }

    /** An id not in [ids]: "c" and the next number. */
    private fun newId(ids: List<String>): String = "c" + ((ids.mapNotNull { it.removePrefix("c").toIntOrNull() }.maxOrNull() ?: 0) + 1)

    companion object {
        /** Where the list of set ids is kept. */
        const val KEY_IDS = "colorSets"
        /** Prefix of each set's keys. */
        private const val PREFIX = "colorSet."
        /** Longest part saved under one key. */
        const val PART_LENGTH = 2000
    }
}

/** Color conversions for the color picker: hue, saturation and value (HSV) to and from 0xAARRGGBB, and hex text. */
object SsColorMath {
    /** The opaque color with [hue] (0 until 360 degrees), [saturation] and [value] (0..1). */
    fun fromHsv(hue: Double, saturation: Double, value: Double): Long {
        val h = ((hue % 360) + 360) % 360 / 60
        val s = saturation.coerceIn(0.0, 1.0); val v = value.coerceIn(0.0, 1.0)
        val c = v * s
        val x = c * (1 - kotlin.math.abs(h % 2 - 1))
        val (r, g, b) = when (h.toInt()) {
            0 -> Triple(c, x, 0.0); 1 -> Triple(x, c, 0.0); 2 -> Triple(0.0, c, x)
            3 -> Triple(0.0, x, c); 4 -> Triple(x, 0.0, c); else -> Triple(c, 0.0, x)
        }
        val m = v - c
        fun channel(part: Double) = kotlin.math.round((part + m) * 255).toLong().coerceIn(0L, 255L)
        return 0xFF000000L or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }

    /** [color]'s hue (0 until 360), saturation and value (0..1). A gray has hue 0. */
    fun toHsv(color: Long): DoubleArray {
        val r = (color shr 16 and 0xFF) / 255.0; val g = (color shr 8 and 0xFF) / 255.0; val b = (color and 0xFF) / 255.0
        val max = maxOf(r, g, b); val min = minOf(r, g, b); val delta = max - min
        val hue = when {
            delta == 0.0 -> 0.0
            max == r -> 60 * (((g - b) / delta) % 6)
            max == g -> 60 * ((b - r) / delta + 2)
            else -> 60 * ((r - g) / delta + 4)
        }
        return doubleArrayOf((hue + 360) % 360, if (max == 0.0) 0.0 else delta / max, max)
    }

    /** [color] as "#RRGGBB". */
    fun toHex(color: Long): String = "#" + (color and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')

    /** The opaque color written as "#RRGGBB", "RRGGBB", "#RGB" or "RGB" (any case), or null if it isn't one. */
    fun parseHex(text: String): Long? {
        val digits = text.trim().removePrefix("#")
        if (digits.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
        val full = when (digits.length) {
            6 -> digits
            3 -> digits.map { "$it$it" }.joinToString("")
            else -> return null
        }
        return 0xFF000000L or full.toLong(16)
    }
}

/** The groups the coloring screen sorts glyphs into, in the order it shows them; [title] is the heading. */
enum class SsGlyphGroup(val title: String) {
    WORDS("Words"),
    SYLLABLES("Syllables"),
    CONTAINERS("Containers"),
    PUNCTUATION("Punctuation"),
}

/**
 * The group [symbolId] is shown under: word glyphs, syllable glyphs (for names and spelled-out words), containers
 * (including the [SsColorSet.CLOUD]), or punctuation marks, which are word glyphs the parser treats as punctuation
 * ([PUNCTUATION_TOKENS]: the period, comma and so on, and la, drawn as a mark between clauses). Null for anything else.
 */
fun ssGlyphGroup(symbolId: String): SsGlyphGroup? = when {
    symbolId == SsColorSet.CLOUD || symbolId.startsWith("tp-c-") -> SsGlyphGroup.CONTAINERS
    symbolId.startsWith("tp-syl-") -> SsGlyphGroup.SYLLABLES
    symbolId.startsWith("tp-wg-") ->
        if (symbolId.removePrefix("tp-wg-") in PUNCTUATION_TOKENS) SsGlyphGroup.PUNCTUATION else SsGlyphGroup.WORDS
    else -> null
}
