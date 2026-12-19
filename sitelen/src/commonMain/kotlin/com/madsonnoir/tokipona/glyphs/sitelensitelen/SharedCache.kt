package com.madsonnoir.tokipona.glyphs.sitelensitelen

import kotlin.concurrent.Volatile

/**
 * A small cache that's safe to share between the main thread (drawing) and background threads (layout,
 * export). The map is immutable and swapped whole on each write, so reads never see it half-built and
 * need no lock. Two threads writing at once can drop one entry; it's just computed again next time.
 * When it reaches [maxSize] entries it starts over, so memory stays bounded on long documents.
 */
class SharedCache<K, V>(private val maxSize: Int = 4096) {
    /** The current entries; replaced whole on every write. */
    @Volatile
    private var map: Map<K, V> = emptyMap()

    /** The cached value for [key] (null is a valid cached value), computing and storing it if missing. */
    fun getOrPut(key: K, compute: () -> V): V {
        val current = map
        @Suppress("UNCHECKED_CAST")
        if (key in current) return current[key] as V
        val value = compute()
        val latest = map
        map = (if (latest.size >= maxSize) emptyMap() else latest) + (key to value)
        return value
    }

    /** How many entries are cached. */
    val size: Int get() = map.size
}
