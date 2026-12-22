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
        val englishToTokiPona = EnglishToTokiPona()
        val tokiPonaToEnglish = TokiPonaToEnglish()
        val text = File("src/jvmTest/snapshots/translation-corpus.txt").readLines().filter { it.isNotBlank() }
            .joinToString("\n") { line -> "> $line\n  tp: ${englishToTokiPona.translate(line).output}\n  en: ${tokiPonaToEnglish.translate(line).output}" }
        Snapshots.check("translations.txt", text + "\n")
    }
}
