package com.madsonnoir.tokipona.core

import kotlin.concurrent.Volatile

/**
 * The translators' word data. It lives in text files under `composeResources/files/dictionary/`, so a word
 * can be added or fixed without touching code (the snapshot tests show what the edit changed).
 *
 * Load it once before translating: the app calls [load] at start-up, tests call [install] with the files
 * read from disk. File format: one entry per line, `#` starts a comment, blank lines are ignored;
 * `english-words.txt` is split into sections, each headed by its name in square brackets.
 */
object Dictionary {
    /** Where the files live among the app's resources. */
    const val DIR = "files/dictionary/"

    /** Every dictionary file, by name; [load] and [install] need all of them. */
    val FILES = listOf(
        "toki-pona-words.txt",
        "compound-overrides.txt",
        "tokipona-org-compounds.txt",
        "tokipona-org-la-phrases.txt",
        "tokipona-org-sentences.txt",
        "tokipona-org-english.txt",
        "english-words.txt",
    )

    /**
     * The loaded files' text by name; null until [load] or [install]. Volatile, so every thread sees the loaded value.
     */
    @Volatile
    private var files: Map<String, String>? = null

    /** Whether the files are loaded; translating before this is an error. */
    val isLoaded: Boolean get() = files != null

    /** Reads every file with [read] (given a path such as `files/dictionary/english-words.txt`). Loads once. */
    suspend fun load(read: suspend (path: String) -> ByteArray) {
        if (files == null) install(FILES.associateWith { read(DIR + it).decodeToString() })
    }

    /** Installs the files' text, keyed by file name. */
    fun install(texts: Map<String, String>) {
        val missing = FILES.filter { it !in texts }
        require(missing.isEmpty()) { "Dictionary files missing: $missing" }
        files = texts
    }

    /** Tests only: forget the loaded files, to check what happens before the app has loaded them. */
    internal fun unloadForTests() {
        files = null
    }

    /** The data lines of [file] (or of one [section] of it): comments and blank lines removed. */
    internal fun lines(file: String, section: String? = null): List<String> {
        val all = text(file).lines().map { it.trimEnd('\r') }.filter { it.isNotBlank() && !it.startsWith("#") }
        if (section == null) return all
        val start = all.indexOf("[$section]")
        require(start >= 0) { "No [$section] in $file" }
        return all.drop(start + 1).takeWhile { !it.startsWith("[") }
    }

    /** `key=value` lines as a map, in file order; a later duplicate wins. */
    internal fun pairs(file: String, section: String? = null): Map<String, String> =
        lines(file, section).filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }

    /** One word per line. */
    internal fun words(file: String, section: String): Set<String> = lines(file, section).toSet()

    /** The text of [file]; fails with a clear message if the dictionary isn't loaded yet. */
    private fun text(file: String): String = files?.get(file)
        ?: error("Dictionary not loaded: call Dictionary.load (app) or Dictionary.install (tests) before translating")
}
