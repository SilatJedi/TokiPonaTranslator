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
    private val tokiPonaToEnglish = TokiPonaToEnglish()
    /** English -> toki pona. */
    private val englishToTokiPona = EnglishToTokiPona()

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
        ).forEach { (input, expected) -> assertEquals(expected, tokiPonaToEnglish.translate(input).output, input) }
    }

    @Test fun capitalizedFirstWordKnownOnlyToTheFrequencyListIsAName() {
        assertEquals("jan Ma li jan pona.", englishToTokiPona.translate("Mark is a good friend").output)
        assertEquals("jan Ma li jan pona.", englishToTokiPona.translate("Mark is a good friend.").output)
        // a word the app's own tables know is still a word at the start of a sentence
        assertEquals("moku li pona.", englishToTokiPona.translate("Food is good").output)
    }

    @Test fun anAdjectiveAlreadyInTheNounIsNotRepeated() {
        assertEquals("ona li jan pona.", englishToTokiPona.translate("she is a good friend").output)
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
        ).forEach { (input, expected) -> assertEquals(expected, englishToTokiPona.translate(input).output, input) }
    }

    @Test fun unknownWordsAreReported() {
        val result = englishToTokiPona.translate("I love xylophones")
        assertTrue("xylophones" in result.unknown)
    }

    @Test fun greetingsWithPetNamesAndSentences() {
        mapOf(
            "hello" to "toki!",
            "Hi" to "toki!",
            "hello honey" to "jan olin o, toki!",
            "Hi, how are you?" to "toki! sina pilin seme?",
            "hi Sarah" to "jan Sala o, toki!",
            "hello, I love you" to "toki! mi olin e sina.",
        ).forEach { (input, expected) -> assertEquals(expected, englishToTokiPona.translate(input).output, input) }
        assertTrue(englishToTokiPona.translate("hello honey").unknown.isEmpty())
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
        ).forEach { (english, toki) -> assertEquals(toki, englishToTokiPona.translate(english).output, english) }
        assertEquals("You smell bad.", tokiPonaToEnglish.translate("kon sina li ike").output)
        assertEquals("They don't smell bad.", tokiPonaToEnglish.translate("kon ona li ike ala").output)
        // kon with a non-smell predicate keeps its other meanings
        assertTrue("smell" !in tokiPonaToEnglish.translate("kon sina li pona").output)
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
        ).forEach { (english, toki) -> assertEquals(toki, englishToTokiPona.translate(english).output, english) }
    }

    // Patterns found by running published toki pona stories through the translator.
    // The sentences here are our own, written to show each pattern.

    @Test fun capitalizedDictionaryWordsAreNamesExceptAtTheStart() {
        assertEquals("Su sleeps.", tokiPonaToEnglish.translate("waso Su li lape.").output) // "su" is also a word (storybooks)
        assertEquals("Ku eats fruit.", tokiPonaToEnglish.translate("soweli Ku li moku e kili.").output)
        assertEquals("I love you.", tokiPonaToEnglish.translate("Mi olin e sina.").output) // sentence case, not a name
    }

    @Test fun kamaWithANounMeansBecome() {
        assertEquals("Kilu becomes Kijelu.", tokiPonaToEnglish.translate("soweli Kilu li kama soweli Kijelu.").output)
        assertEquals("Reptile Je becomes the reptile Jesa.", tokiPonaToEnglish.translate("akesi Je li kama akesi Jesa.").output)
        assertEquals("They can become a big group.", tokiPonaToEnglish.translate("ona li ken kama kulupu suli.").output)
        assertEquals("I want to become your friend.", tokiPonaToEnglish.translate("mi wile kama jan pona sina.").output)
        assertEquals("They come to be strong.", tokiPonaToEnglish.translate("ona li kama wawa.").output) // adjectives keep "come to be"
    }

    @Test fun timePhrasesWithLa() {
        assertEquals("Once, I eat.", tokiPonaToEnglish.translate("tenpo wan la mi moku.").output)
        assertEquals("For a long time, I eat.", tokiPonaToEnglish.translate("tenpo suli la mi moku.").output)
    }

    @Test fun tawaWithMannerWordsIsMovingNotAPlace() {
        assertEquals("They move fast.", tokiPonaToEnglish.translate("ona li tawa wawa.").output)
        assertEquals("I go home.", tokiPonaToEnglish.translate("mi tawa tomo.").output)
    }

    @Test fun anOrderToProtectYourselfIsReflexive() {
        assertEquals("Keep yourself!", tokiPonaToEnglish.translate("o awen e sina!").output)
    }

    @Test fun soweliSuliIsABigAnimal() {
        assertEquals("Big animal sleeps.", tokiPonaToEnglish.translate("soweli suli li lape.").output)
    }

    // Everyday message patterns, found by comparing a story with its author's own English translation

    @Test fun tasoOpeningASentenceIsBut() {
        assertEquals("But I want you.", tokiPonaToEnglish.translate("taso mi wile e sina.").output)
        assertEquals("But they are very small.", tokiPonaToEnglish.translate("taso ona li lili mute.").output)
    }

    @Test fun ponaTawaMeansLike() {
        assertEquals("I like you.", tokiPonaToEnglish.translate("sina pona tawa mi.").output)
        assertEquals("I like this food.", tokiPonaToEnglish.translate("moku ni li pona tawa mi.").output)
        assertEquals("I don't like this.", tokiPonaToEnglish.translate("ni li pona ala tawa mi.").output)
        assertEquals("They do not feel good.", tokiPonaToEnglish.translate("ona li pilin pona ala.").output) // "ala" at the end negates
    }

    @Test fun commonQuestions() {
        assertEquals("Okay?", tokiPonaToEnglish.translate("pona ala pona?").output)
        assertEquals("Why?", tokiPonaToEnglish.translate("ni li tan seme?").output)
    }

    @Test fun preverbsBeforeAPlace() {
        assertEquals("I can go to your house.", tokiPonaToEnglish.translate("mi ken tawa tomo sina.").output)
        assertEquals("I want to go to Kanata.", tokiPonaToEnglish.translate("mi wile tawa ma Kanata.").output)
        assertEquals("I want to be next to you.", tokiPonaToEnglish.translate("mi wile lon poka sina.").output)
        assertEquals("You can be like me.", tokiPonaToEnglish.translate("sina ken sama mi.").output)
        assertEquals("I stay at home.", tokiPonaToEnglish.translate("mi awen lon tomo.").output)
    }

    @Test fun feelingsTowardSomeone() {
        assertEquals("I feel bad toward you.", tokiPonaToEnglish.translate("mi pilin ike tawa sina.").output)
    }

    @Test fun aPlaceInsideTheSubject() {
        assertEquals("People in the academy are good.", tokiPonaToEnglish.translate("jan mute lon tomo sona li pona.").output)
    }

    @Test fun anApologyAfterAName() {
        assertEquals("Sala, I'm sorry. (literally: I messed up).", tokiPonaToEnglish.translate("jan Sala o, mi pakala.").output)
    }

    @Test fun unusualSpacesFromPastedTextAreOrdinarySpaces() {
        // punctuation space (U+2008), no-break space, zero-width space: common in text copied from web pages
        assertEquals("I'm sad.", tokiPonaToEnglish.translate("mi\u2008pilin\u2008ike.").output)
        assertEquals("I love you.", tokiPonaToEnglish.translate("mi\u00A0olin e\u2009sina.").output)
        assertEquals("I love you.", tokiPonaToEnglish.translate("mi olin\u200B e sina.").output)
        assertEquals("mi olin e sina.", englishToTokiPona.translate("I\u00A0love\u2008you.").output)
    }

    @Test fun stayingStartingAndSomething() {
        assertEquals("You stay good.", tokiPonaToEnglish.translate("sina awen pona.").output)
        assertEquals("They start to move.", tokiPonaToEnglish.translate("ona li open tawa.").output)
        assertEquals("I want something.", tokiPonaToEnglish.translate("mi wile e ijo.").output)
        assertEquals("This is a thing of the group.", tokiPonaToEnglish.translate("ni li ijo pi kulupu.").output)
        assertEquals("Later, I eat.", tokiPonaToEnglish.translate("kama la mi moku.").output)
    }
}
