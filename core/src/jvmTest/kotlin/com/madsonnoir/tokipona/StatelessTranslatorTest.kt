package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import kotlin.test.Test
import kotlin.test.assertEquals

/** One translator instance is reused for every call, so nothing may carry over from one call to the next. */
class StatelessTranslatorTest {
    init { TestDictionary.install() }


    @Test
    fun aLooksSentenceDoesNotAddLukinToTheNextOne() {
        val shared = EnglishToTokiPona()
        shared.translate("you look tired")
        assertEquals(EnglishToTokiPona().translate("you are tired").output, shared.translate("you are tired").output)
    }

    @Test
    fun englishResultsDoNotDependOnEarlierCalls() {
        val shared = EnglishToTokiPona()
        ENGLISH.forEach { shared.translate(it) } // warm up with everything first
        ENGLISH.forEach { assertEquals(EnglishToTokiPona().translate(it), shared.translate(it), it) }
    }

    @Test
    fun namesFromOneCallDoNotKeepCapitalsInTheNext() {
        val shared = TokiPonaToEnglish()
        TOKI_PONA.forEach { shared.translate(it) }
        TOKI_PONA.forEach { assertEquals(TokiPonaToEnglish().translate(it), shared.translate(it), it) }
    }

    companion object {
        /** English inputs that exercise the translator's cached state. */
        val ENGLISH = listOf(
            "you look tired", "you smell bad. you are nice", "she looks happy today",
            "the food tastes good", "I feel the sound of rain", "I will see you next week", "hello honey, how are you?",
        )
        /** toki pona inputs that exercise it. */
        val TOKI_PONA = listOf(
            "jan Sonja li pona. sina pona", "mi lukin e jan Lisa. ona li pona", "Lisa o, sina pona",
            "tenpo kama la mi lukin e sina", "mi olin e sina",
        )
    }
}
