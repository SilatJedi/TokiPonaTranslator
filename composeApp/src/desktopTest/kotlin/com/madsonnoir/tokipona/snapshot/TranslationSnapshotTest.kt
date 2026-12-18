package com.madsonnoir.tokipona.snapshot

import com.madsonnoir.tokipona.TestDictionary
import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import java.io.File
import kotlin.test.Test

/** Every corpus line translated both ways: any change to any translation shows up in review. */
class TranslationSnapshotTest {
    init { TestDictionary.install() }

    @Test
    fun corpusTranslationsAreUnchanged() {
        val en = EnglishToTokiPona()
        val tp = TokiPonaToEnglish()
        val text = File("src/desktopTest/snapshots/translation-corpus.txt").readLines().filter { it.isNotBlank() }
            .joinToString("\n") { line -> "> $line\n  tp: ${en.translate(line).output}\n  en: ${tp.translate(line).output}" }
        Snapshots.check("translations.txt", text + "\n")
    }
}
