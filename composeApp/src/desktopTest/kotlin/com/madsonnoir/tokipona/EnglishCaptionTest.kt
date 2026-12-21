package com.madsonnoir.tokipona

import kotlin.test.Test
import kotlin.test.assertEquals

/** Which toki pona sentence each English caption goes under ([englishBySentence]). */
class EnglishCaptionTest {
    @Test fun oneEnglishSentenceToOneTokiPonaSentence() {
        val map = englishBySentence(listOf("mi olin e sina." to "I love you."))
        assertEquals("I love you.", map[captionKey("mi olin e sina.")])
    }

    @Test fun englishThatBecameSeveralSentencesGoesUnderTheLast() {
        val map = englishBySentence(listOf("mi pilin pona. mi moku." to "I am happy and I eat."))
        assertEquals("", map[captionKey("mi pilin pona.")])
        assertEquals("I am happy and I eat.", map[captionKey("mi moku.")])
    }

    @Test fun eachEnglishSentenceKeepsItsOwnGroup() {
        val map = englishBySentence(
            listOf(
                "mi pilin pona. mi moku." to "I am happy and I eat.",
                "sina pona." to "You are good.",
            ),
        )
        assertEquals("", map[captionKey("mi pilin pona.")])
        assertEquals("I am happy and I eat.", map[captionKey("mi moku.")])
        assertEquals("You are good.", map[captionKey("sina pona.")])
    }

    @Test fun aRepeatedSentenceKeepsItsFirstEnglish() {
        val map = englishBySentence(
            listOf(
                "mi moku." to "I eat.",
                "mi pilin pona. mi moku." to "I am happy and I eat.",
            ),
        )
        assertEquals("I eat.", map[captionKey("mi moku.")]) // seen first on its own
        assertEquals("", map[captionKey("mi pilin pona.")])
    }

    @Test fun anEmptyCaptionIsFilledWhenTheSentenceLaterEndsAGroup() {
        val map = englishBySentence(
            listOf(
                "mi moku. sina pona." to "I eat, you are good.",
                "mi pilin pona. mi moku." to "I am happy and I eat.",
            ),
        )
        assertEquals("I am happy and I eat.", map[captionKey("mi moku.")])
        assertEquals("I eat, you are good.", map[captionKey("sina pona.")])
    }
}
