package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.AppFiles
import com.madsonnoir.tokipona.TestDictionary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Guards hand edits to the dictionary files: a typo should fail here, not mistranslate quietly. */
class DictionaryTest {
    init { TestDictionary.install() }

    /** The dictionary folder. */
    private val directory = AppFiles.file("dictionary")

    @Test
    fun everyListedFileExistsAndNoOtherFilesAreIgnored() {
        assertEquals(Dictionary.FILES.sorted(), directory.list()!!.filter { it.endsWith(".txt") }.sorted())
    }

    @Test
    fun everyTokiPonaWordHasFiveFields() {
        val bad = Dictionary.lines("toki-pona-words.txt").filter { it.count { character -> character == '|' } != 4 }
        assertTrue(bad.isEmpty(), "Lines need word|noun|modifier|verb|intransitive: $bad")
    }

    @Test
    fun pairFilesHaveOnlyKeyValueLinesAndNoRepeatedKeys() {
        val pairFiles = Dictionary.FILES.filter { it.startsWith("tokipona-org-") || it == "compound-overrides.txt" }
        for (file in pairFiles) checkPairs(file, Dictionary.lines(file))
        for (section in PAIR_SECTIONS) checkPairs("english-words.txt [$section]", Dictionary.lines("english-words.txt", section))
    }

    @Test
    fun wordSetsHaveOneEntryPerLine() {
        for (section in WORD_SECTIONS) {
            val lines = Dictionary.lines("english-words.txt", section)
            assertTrue(lines.isNotEmpty(), "[$section] is empty")
            assertTrue(lines.none { '=' in it }, "[$section] is a word list, not pairs: ${lines.filter { '=' in it }}")
        }
    }

    @Test
    fun englishWordsHasExactlyTheExpectedSections() {
        val sections = Dictionary.lines("english-words.txt").filter { it.startsWith("[") }.map { it.trim('[', ']') }
        assertEquals((PAIR_SECTIONS + WORD_SECTIONS).sorted(), sections.sorted())
    }

    @Test
    fun translatorsCanBeCreatedBeforeTheDictionaryLoads() {
        // the app creates its translators at start-up and loads the dictionary in the background
        Dictionary.unloadForTests()
        try {
            TokiPonaToEnglish()
            EnglishToTokiPona()
        } finally {
            TestDictionary.install()
        }
        assertEquals("I love you.", TokiPonaToEnglish().translate("mi olin e sina").output)
    }

    /** Checks "key = value" [lines] in [where] are well-formed and have no repeated keys. */
    private fun checkPairs(where: String, lines: List<String>) {
        assertTrue(lines.isNotEmpty(), "$where is empty")
        val notPairs = lines.filter { '=' !in it || it.startsWith("=") }
        assertTrue(notPairs.isEmpty(), "$where: lines need key=value: $notPairs")
        val repeated = lines.groupBy { it.substringBefore('=') }.filterValues { it.size > 1 }.keys
        assertTrue(repeated.isEmpty(), "$where: repeated keys (only the last one counts): $repeated")
    }

    companion object {
        /** Sections of "key = value" pairs. */
        val PAIR_SECTIONS = listOf(
            "sentence-idioms", "greetings", "pronouns", "possessives", "wh", "time-words", "verbs",
            "feeling-adjectives", "adjectives", "nouns", "prepositions", "modals",
        )
        /** Sections that are plain word lists. */
        val WORD_SECTIONS = listOf("vocatives", "drop-words", "auxiliaries", "copulas", "place-hints")
    }
}
