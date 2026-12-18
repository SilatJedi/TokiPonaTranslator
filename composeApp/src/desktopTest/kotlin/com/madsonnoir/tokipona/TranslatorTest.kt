package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import com.madsonnoir.tokipona.glyphs.SitelenPona
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TranslatorTest {
    init { TestDictionary.install() }

    private val tp = TokiPonaToEnglish()
    private val en = EnglishToTokiPona()

    @Test fun tokiPonaToEnglish() {
        mapOf(
            "mi olin e sina" to "I love you.",
            "jan pona mi li pona mute" to "My friend is very good.",
            "sina wile ala wile moku?" to "Do you want to eat?",
            "ona li lon tomo" to "They are at home.",
            "mi moku ala e kili" to "I do not eat fruit.",
            "ni li seme?" to "What is this?",
            "meli olin mi li pona lukin" to "My wife is beautiful.",
            "jan Ana o, sina pona" to "Ana, you are good.",
        ).forEach { (input, expected) -> assertEquals(expected, tp.translate(input).output, input) }
    }

    @Test fun englishToTokiPona() {
        mapOf(
            "I love you" to "mi olin e sina.",
            "I like music" to "kalama musi li pona tawa mi.",
            "Do you want to eat?" to "sina wile ala wile moku?",
            "Sarah is my friend" to "jan Sala li jan pona mi.",
            "I will see you tomorrow" to "tenpo suno kama la mi lukin e sina.",
            "Where are you?" to "sina lon seme?",
            "Let's go home" to "mi mute o tawa tomo.",
            "She is not happy" to "ona li pilin pona ala.",
            "Good morning, my love" to "jan olin o, suno pona!",
            "I have 3 dogs" to "mi jo e soweli tu wan.",
        ).forEach { (input, expected) -> assertEquals(expected, en.translate(input).output, input) }
    }

    @Test fun unknownWordsAreReported() {
        val r = en.translate("I love xylophones")
        assertTrue("xylophones" in r.unknown)
    }

    @Test fun glyphsRoundTrip() {
        val latin = "mi olin e sina, jan Sala."
        val glyphs = SitelenPona.encode(latin)
        assertTrue(SitelenPona.containsGlyphs(glyphs))
        assertEquals(latin, SitelenPona.decode(glyphs))
    }

    @Test fun greetingsWithPetNamesAndSentences() {
        mapOf(
            "hello" to "toki!",
            "Hi" to "toki!",
            "hello honey" to "jan olin o, toki!",
            "Hi, how are you?" to "toki! sina pilin seme?",
            "hi Sarah" to "jan Sala o, toki!",
            "hello, I love you" to "toki! mi olin e sina.",
        ).forEach { (input, expected) -> assertEquals(expected, en.translate(input).output, input) }
        assertTrue(en.translate("hello honey").unknown.isEmpty())
    }

    @Test fun languageGuess() {
        assertTrue(com.madsonnoir.tokipona.core.LanguageGuess.looksLikeEnglish("hello"))
        assertTrue(com.madsonnoir.tokipona.core.LanguageGuess.looksLikeTokiPona("jan Sala o, sina pona"))
        assertTrue(!com.madsonnoir.tokipona.core.LanguageGuess.looksLikeEnglish("mi olin e sina"))
    }

    @Test
    fun senseVerbsUseANoun() {
        // English sense verbs become "the smell of X is ...", and back
        mapOf(
            "You smell bad." to "kon sina li ike.",
            "It smells like fish." to "kon ona li sama kala.",
            "The dog stinks." to "kon soweli li ike.",
            "I smell coffee." to "mi pilin e kon pi telo wawa.",
            "This tastes sweet." to "pilin uta ni li suwi.",
        ).forEach { (english, toki) -> assertEquals(toki, en.translate(english).output, english) }
        assertEquals("You smell bad.", tp.translate("kon sina li ike").output)
        assertEquals("They don't smell bad.", tp.translate("kon ona li ike ala").output)
        // kon with a non-smell predicate keeps its other meanings
        assertTrue("smell" !in tp.translate("kon sina li pona").output)
    }

    @Test
    fun everydayPhrasesAndTimes() {
        mapOf(
            "You look tired." to "sina wile lape lukin.",
            "You look beautiful." to "sina pona lukin.",
            "That sounds good." to "pona!",
            "I'm sorry." to "mi pakala.",
            "Do you smell that?" to "sina kon ala kon e ni?",
            "Your perfume smells sweet." to "kon pi telo kon sina li suwi.",
            "I want ice cream." to "mi wile e ko lete suwi.",
            "I will see you this week." to "tenpo esun ni la mi lukin e sina.",
            "Next year we will travel." to "tenpo sike kama la mi mute li tawa.",
            "Call me this afternoon." to "tenpo suno monsi ni la o toki tawa mi.",
        ).forEach { (english, toki) -> assertEquals(toki, en.translate(english).output, english) }
    }
}
