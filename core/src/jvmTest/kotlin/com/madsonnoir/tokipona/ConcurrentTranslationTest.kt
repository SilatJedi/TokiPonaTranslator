package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/** The ViewModel no longer serializes translations, so one instance must be safe to use from several threads. */
class ConcurrentTranslationTest {
    init { TestDictionary.install() }


    @Test
    fun oneInstanceGivesTheSameResultsFromManyThreads() {
        val englishToTokiPona = EnglishToTokiPona()
        val tokiPonaToEnglish = TokiPonaToEnglish()
        val expected = StatelessTranslatorTest.ENGLISH.associateWith { EnglishToTokiPona().translate(it).output } +
            StatelessTranslatorTest.TOKI_PONA.associateWith { TokiPonaToEnglish().translate(it).output }
        val pool = Executors.newFixedThreadPool(8)
        val jobs = (1..400).map { i ->
            pool.submit<Pair<String, String>> {
                if (i % 2 == 0) StatelessTranslatorTest.ENGLISH.random().let { it to englishToTokiPona.translate(it).output }
                else StatelessTranslatorTest.TOKI_PONA.random().let { it to tokiPonaToEnglish.translate(it).output }
            }
        }
        val results = jobs.map { it.get() }
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.SECONDS)
        results.forEach { (input, output) -> assertEquals(expected[input], output, input) }
    }
}
