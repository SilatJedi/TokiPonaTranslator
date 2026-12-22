package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.TestDictionary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Each stage of [EnglishToTokiPona] on its own. */
class EnglishStagesTest {
    init { TestDictionary.install() }


    @Test
    fun normalizerExpandsContractionsAndMarksPossessives() {
        assertEquals("I am sure you are tired", EnglishNormalizer.expandContractions("I'm sure you're tired"))
        assertEquals("Sarah 's icecream", EnglishNormalizer.expandContractions("Sarah's ice cream"))
    }

    @Test
    fun rewritesTurnSenseVerbsIntoPlainSentences() {
        val look = SentenceRewrites.senseRewrite("you look tired")!!
        assertEquals("you are tired", look.text)
        assertTrue(look.looking)
        val smell = SentenceRewrites.senseRewrite("you smell bad")!!
        assertEquals("your scent is bad", smell.text)
        assertEquals(false, smell.looking)
        assertNull(SentenceRewrites.senseRewrite("do you look at me"))
    }

    @Test
    fun taggerTagsWordsAndCollectsUnknowns() {
        val unknown = mutableListOf<String>()
        val items = EnglishTagger(emptyMap()).tag("i love glorbs", unknown)
        assertEquals(listOf(K.PRON, K.VERB, K.UNKNOWN), items.map { it.kind })
        assertEquals(listOf("mi", "olin", "[glorbs]"), items.map { it.tokiPona })
        assertEquals(listOf("glorbs"), unknown)
    }

    @Test
    fun taggerMakesNamesAndHonoursCustomOnes() {
        assertEquals("Sala", EnglishTagger(emptyMap()).tokiponize("Sarah"))
        assertEquals("Sela", EnglishTagger(mapOf("sarah" to "Sela")).tokiponize("Sarah"))
    }

    @Test
    fun builderMakesClausesFromTaggedWords() {
        val tagger = EnglishTagger(emptyMap())
        fun build(sentence: String, question: Boolean = false) = ClauseBuilder.clause(tagger.tag(sentence, mutableListOf()), question)
        assertEquals("mi olin e sina", build("i love you"))
        assertEquals("soweli li moku e moku", build("the dog eats food"))
        assertEquals("sina olin ala olin e mi", build("do you love me", question = true))
    }

    @Test
    fun vocabularyCountsAndStems() {
        assertEquals("tu", EnglishVocabulary.number(2))
        assertEquals("luka tu", EnglishVocabulary.number(7))
        assertEquals("mute", EnglishVocabulary.number(20))
        assertTrue("eat" in EnglishVocabulary.stems("eating"))
    }

    @Test
    fun normalizeSpacesKeepsLineBreaksAndPlainText() {
        assertEquals("mi olin\ne sina", normalizeSpaces("mi\u2008olin\ne\u00A0sina"))
        assertEquals("plain text", normalizeSpaces("plain text"))
        assertEquals("ab", normalizeSpaces("a\u200Bb"))
    }
}
