package com.madsonnoir.tokipona

import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** End-to-end translations in both directions. */
class TranslatorTest {
    init { TestDictionary.install() }

    /** toki pona -> English. */
    private val tp = TokiPonaToEnglish()
    /** English -> toki pona. */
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

    @Test fun capitalizedFirstWordKnownOnlyToTheFrequencyListIsAName() {
        assertEquals("jan Ma li jan pona.", en.translate("Mark is a good friend").output)
        assertEquals("jan Ma li jan pona.", en.translate("Mark is a good friend.").output)
        // a word the app's own tables know is still a word at the start of a sentence
        assertEquals("moku li pona.", en.translate("Food is good").output)
    }

    @Test fun anAdjectiveAlreadyInTheNounIsNotRepeated() {
        assertEquals("ona li jan pona.", en.translate("she is a good friend").output)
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

    // Patterns found by running published toki pona stories through the translator.
    // The sentences here are our own, written to show each pattern.

    @Test fun capitalizedDictionaryWordsAreNamesExceptAtTheStart() {
        assertEquals("Su sleeps.", tp.translate("waso Su li lape.").output) // "su" is also a word (storybooks)
        assertEquals("Ku eats fruit.", tp.translate("soweli Ku li moku e kili.").output)
        assertEquals("I love you.", tp.translate("Mi olin e sina.").output) // sentence case, not a name
    }

    @Test fun kamaWithANounMeansBecome() {
        assertEquals("Kilu becomes Kijelu.", tp.translate("soweli Kilu li kama soweli Kijelu.").output)
        assertEquals("Reptile Je becomes the reptile Jesa.", tp.translate("akesi Je li kama akesi Jesa.").output)
        assertEquals("They can become a big group.", tp.translate("ona li ken kama kulupu suli.").output)
        assertEquals("I want to become your friend.", tp.translate("mi wile kama jan pona sina.").output)
        assertEquals("They come to be strong.", tp.translate("ona li kama wawa.").output) // adjectives keep "come to be"
    }

    @Test fun timePhrasesWithLa() {
        assertEquals("Once, I eat.", tp.translate("tenpo wan la mi moku.").output)
        assertEquals("For a long time, I eat.", tp.translate("tenpo suli la mi moku.").output)
    }

    @Test fun tawaWithMannerWordsIsMovingNotAPlace() {
        assertEquals("They move fast.", tp.translate("ona li tawa wawa.").output)
        assertEquals("I go home.", tp.translate("mi tawa tomo.").output)
    }

    @Test fun anOrderToProtectYourselfIsReflexive() {
        assertEquals("Keep yourself!", tp.translate("o awen e sina!").output)
    }

    @Test fun soweliSuliIsABigAnimal() {
        assertEquals("Big animal sleeps.", tp.translate("soweli suli li lape.").output)
    }

    // Everyday message patterns, found by comparing a story with its author's own English translation

    @Test fun tasoOpeningASentenceIsBut() {
        assertEquals("But I want you.", tp.translate("taso mi wile e sina.").output)
        assertEquals("But they are very small.", tp.translate("taso ona li lili mute.").output)
    }

    @Test fun ponaTawaMeansLike() {
        assertEquals("I like you.", tp.translate("sina pona tawa mi.").output)
        assertEquals("I like this food.", tp.translate("moku ni li pona tawa mi.").output)
        assertEquals("I don't like this.", tp.translate("ni li pona ala tawa mi.").output)
        assertEquals("They do not feel good.", tp.translate("ona li pilin pona ala.").output) // "ala" at the end negates
    }

    @Test fun commonQuestions() {
        assertEquals("Okay?", tp.translate("pona ala pona?").output)
        assertEquals("Why?", tp.translate("ni li tan seme?").output)
    }

    @Test fun preverbsBeforeAPlace() {
        assertEquals("I can go to your house.", tp.translate("mi ken tawa tomo sina.").output)
        assertEquals("I want to go to Kanata.", tp.translate("mi wile tawa ma Kanata.").output)
        assertEquals("I want to be next to you.", tp.translate("mi wile lon poka sina.").output)
        assertEquals("You can be like me.", tp.translate("sina ken sama mi.").output)
        assertEquals("I stay at home.", tp.translate("mi awen lon tomo.").output)
    }

    @Test fun feelingsTowardSomeone() {
        assertEquals("I feel bad toward you.", tp.translate("mi pilin ike tawa sina.").output)
    }

    @Test fun aPlaceInsideTheSubject() {
        assertEquals("People in the academy are good.", tp.translate("jan mute lon tomo sona li pona.").output)
    }

    @Test fun anApologyAfterAName() {
        assertEquals("Sala, I'm sorry. (literally: I messed up).", tp.translate("jan Sala o, mi pakala.").output)
    }

    @Test fun unusualSpacesFromPastedTextAreOrdinarySpaces() {
        // punctuation space (U+2008), no-break space, zero-width space: common in text copied from web pages
        assertEquals("I'm sad.", tp.translate("mi\u2008pilin\u2008ike.").output)
        assertEquals("I love you.", tp.translate("mi\u00A0olin e\u2009sina.").output)
        assertEquals("I love you.", tp.translate("mi olin\u200B e sina.").output)
        assertEquals("mi olin e sina.", en.translate("I\u00A0love\u2008you.").output)
    }

    @Test fun stayingStartingAndSomething() {
        assertEquals("You stay good.", tp.translate("sina awen pona.").output)
        assertEquals("They start to move.", tp.translate("ona li open tawa.").output)
        assertEquals("I want something.", tp.translate("mi wile e ijo.").output)
        assertEquals("This is a thing of the group.", tp.translate("ni li ijo pi kulupu.").output)
        assertEquals("Later, I eat.", tp.translate("kama la mi moku.").output)
    }
}
