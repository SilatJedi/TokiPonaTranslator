package com.madsonnoir.tokipona

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.geometry.Offset
import com.madsonnoir.tokipona.glyphs.ssLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.viewport
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPageLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.PALETTE
import com.madsonnoir.tokipona.glyphs.sitelensitelen.DrawOp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SettingsStore
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorMath
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSetStore
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * End-to-end checks of the translator screen, driven through the real UI and [TranslatorViewModel].
 * Run with `./gradlew :composeApp:desktopTest`.
 *
 * Not covered here (by nature): how smooth typing feels, Android rotation (needs an instrumented test on a
 * device), and whether the OS share sheet really opens.
 */
@OptIn(ExperimentalTestApi::class)
class AppUiTest {
    /**
     * Background work (translation, layout, export) runs on real threads, so wait in real time.
     * The v2 [runComposeUiTest] queues coroutines instead of running them at once, like the real app; every
     * check below waits with [ComposeUiTest.waitUntil], which keeps the queue moving while it waits.
     */
    private val timeout = 10_000L

    /** Stands in for the OS: nothing is really shared, and the developer's own settings are never touched. */
    private val platform = FakePlatform()

    /** Shows the app in [layout] with a fresh ViewModel on [platform]. */
    private fun ComposeUiTest.launch(
        platform: FakePlatform = this@AppUiTest.platform,
        layout: AppLayout = AppLayout.COMPACT, // fixed, so tests don't depend on the test window's size
    ): TranslatorViewModel {
        val viewModel = TranslatorViewModel(platform)
        setContent { App(viewModel, layout) }
        return viewModel
    }

    /** Replaces the input text. */
    private fun ComposeUiTest.type(text: String) = onNodeWithTag(UiTags.INPUT).performTextReplacement(text)

    /** Waits until the output shows [expected]. */
    private fun ComposeUiTest.awaitOutput(expected: String) =
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.OUTPUT) and hasText(expected)).fetchSemanticsNodes().isNotEmpty() }

    /**
     * Scrolls to this node when it sits in a scrolling container; picture mode doesn't scroll (everything is on
     * screen already), where performScrollTo would fail for want of a scrollable parent.
     */
    private fun SemanticsNodeInteraction.scrollToIfNeeded(): SemanticsNodeInteraction =
        try { performScrollTo() } catch (_: AssertionError) { this }

    /**
     * Opens picture mode's "Page settings" section if it is there and closed (compact layout with sitelen sitelen
     * showing); the wide layout always shows the settings, so there it does nothing.
     */
    private fun ComposeUiTest.showPageSettings() {
        val toggle = onAllNodes(hasTestTag(UiTags.PAGE_SETTINGS_TOGGLE)).fetchSemanticsNodes().isNotEmpty()
        val open = onAllNodes(hasTestTag(UiTags.FRAME_FIT)).fetchSemanticsNodes().isNotEmpty()
        if (toggle && !open) {
            onNodeWithTag(UiTags.PAGE_SETTINGS_TOGGLE).performClick()
            awaitTag(UiTags.FRAME_FIT)
        }
    }

    /** A page-settings control, opening the settings section first if needed. */
    private fun ComposeUiTest.setting(tag: String): SemanticsNodeInteraction {
        showPageSettings()
        return onNodeWithTag(tag)
    }

    /** Waits for the page settings (or picture mode's button for them), opens them, then waits for [tag]. */
    private fun ComposeUiTest.awaitSetting(tag: String) {
        waitUntil(timeoutMillis = timeout) {
            listOf(UiTags.PAGE_SETTINGS_TOGGLE, tag).any { onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty() }
        }
        showPageSettings()
        awaitTag(tag)
    }

    /** Waits until a node tagged [tag] exists. */
    private fun ComposeUiTest.awaitTag(tag: String) =
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun typingTranslatesAfterAPause() = runComposeUiTest {
        launch()
        onNodeWithTag(UiTags.INPUT).performTextInput("You smell bad.")
        awaitOutput("kon sina li ike.")
        onNodeWithTag(UiTags.OUTPUT).assertTextEquals("kon sina li ike.")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun onlyTheLastEditIsTranslated() = runComposeUiTest {
        val viewModel = launch()
        // several quick edits inside the debounce window: only the final text is translated
        type("I"); type("I love"); type("I love you.")
        awaitOutput("mi olin e sina.")
        assertEquals("mi olin e sina.", viewModel.state.value.result?.output)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun swapTurnsTheTranslationIntoTheInput() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.SWAP).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.input == "mi olin e sina." && viewModel.state.value.result?.output == "I love you." }
        assertEquals(Direction.TP_TO_EN, viewModel.state.value.effective)
        // swapping straight back restores the original English, not a translation of the translation
        onNodeWithTag(UiTags.SWAP).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.input == "I love you." && viewModel.state.value.result?.output == "mi olin e sina." }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun tokiPonaTypedOnTheEnglishSideIsDetected() = runComposeUiTest {
        launch()
        type("mi olin e sina")
        awaitTag(UiTags.AUTO_NOTE)
        onNodeWithTag(UiTags.AUTO_NOTE).assertTextContains("Looks like toki pona", substring = true)
        awaitOutput("I love you.")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun pastedGlyphsAreDecodedAndTranslated() = runComposeUiTest {
        launch()
        // "mi olin e sina" in UCSUR sitelen pona
        type("\uDB86\uDD34 \uDB86\uDD45 \uDB86\uDD09 \uDB86\uDD5E")
        awaitTag(UiTags.GLYPH_NOTE)
        onNodeWithTag(UiTags.GLYPH_NOTE).assertTextContains("mi olin e sina", substring = true)
        awaitOutput("I love you.")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun pickingALayoutFromTheGridChangesItAndEditingResetsIt() = runComposeUiTest {
        val viewModel = launch()
        type("jan Jame li olin e jan Anjela.")
        // toki pona typed on the English side is detected, so the output is the English
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        // Fit to message crops the page to the drawing, so the middle of the page is the sentence
        onNodeWithTag(UiTags.ssPage(0)).scrollToIfNeeded().performTouchInput { click(center) }
        awaitTag(UiTags.LAYOUT_PICKER)
        onNodeWithTag(UiTags.layout(1)).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.sitelenSitelenChoices.isNotEmpty() }
        assertEquals(1, viewModel.sitelenSitelenChoices[0 to 0])
        onNodeWithTag(UiTags.LAYOUT_PICKER).assertDoesNotExist() // picking closes the dialog

        type("mi moku.")
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.tokiPona.isNotBlank() && viewModel.state.value.tokiPona != "jan Jame li olin e jan Anjela." }
        // the choices reset when the text changes: just after the new text shows, so wait for it
        waitUntil(timeoutMillis = timeout) { viewModel.sitelenSitelenChoices.isEmpty() }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun copyPreparesThePictureOffTheMainThreadThenFinishes() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        // sitelen sitelen always has a picture (sitelen pona needs its font loaded first)
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.COPY).scrollToIfNeeded().assertIsEnabled().performClick()
        // while the picture is built, both buttons are disabled
        if (viewModel.state.value.exporting) onNodeWithTag(UiTags.SEND).assertIsNotEnabled()
        waitUntil(timeoutMillis = timeout) { !viewModel.state.value.exporting }
        onNodeWithTag(UiTags.COPY).assertIsEnabled()
        assertEquals("Copied image", viewModel.state.value.status)
        val copied = platform.sent.single()
        assertEquals(FakePlatform.Kind.COPIED_IMAGE, copied.kind)
        assertEquals(viewModel.messageToSend(), copied.text)
        assertTrue(copied.png!!.isPng(), "the clipboard gets a PNG")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun sendSharesTheGlyphPictureWithTheMessageAsItsCaption() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.SEND).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { platform.sent.isNotEmpty() && !viewModel.state.value.exporting }
        val shared = platform.sent.single()
        assertEquals(FakePlatform.Kind.IMAGE, shared.kind)
        assertEquals(viewModel.messageToSend(), shared.text)
        assertTrue(shared.png!!.isPng())
        assertEquals("Shared image", viewModel.state.value.status)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun sendInTheLatinViewSharesExactlyTheText() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).scrollToIfNeeded().performClick()
        onNodeWithTag(UiTags.SEND).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { platform.sent.isNotEmpty() && !viewModel.state.value.exporting }
        val shared = platform.sent.single()
        assertEquals(FakePlatform.Kind.TEXT, shared.kind)
        assertEquals("mi olin e sina.", shared.text)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun aFailingShareIsReportedNotACrash() = runComposeUiTest {
        val viewModel = launch(FakePlatform(failure = IllegalStateException("no share sheet")))
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.SEND).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.status.startsWith("Couldn't") }
        assertEquals("Couldn't share (IllegalStateException)", viewModel.state.value.status)
        onNodeWithTag(UiTags.SEND).assertIsEnabled()
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    /** Whether the bytes start with the PNG signature. */
    private fun ByteArray.isPng() = size > 8 && this[1] == 'P'.code.toByte() && this[2] == 'N'.code.toByte() && this[3] == 'G'.code.toByte()

    @Test
    fun frameAndCaptionChoicesSurviveARestart() = runComposeUiTest {
        launch()
        type("mi moku.")
        awaitOutput("I eat.") // detected as toki pona: the output is the English
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.FRAME_FULL)
        setting(UiTags.FRAME_FULL).scrollToIfNeeded().performClick()
        setting(UiTags.CAPTION_ENGLISH).scrollToIfNeeded().performClick()

        assertEquals("FULL_PAGE", platform.settings["ssFrame"])
        // a fresh ViewModel on the same settings store is what the app gets on its next launch
        val next = TranslatorViewModel(platform).state.value
        assertEquals(SsFrame.FULL_PAGE, next.frame)
        assertTrue(next.captionEnglish)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun theCapsuleCheckBoxSwitchesSpelledOutWordsToACloudAndIsRemembered() = runComposeUiTest {
        val viewModel = launch()
        type("mi moku e mulapisu.")
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.tokiPona == "mi moku e mulapisu." }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.sitelenSitelenDocument?.config?.capsules == true } // the default
        awaitSetting(UiTags.CAPSULES)
        setting(UiTags.CAPSULES).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.sitelenSitelenDocument?.config?.capsules == false }
        val drawOps = viewModel.state.value.sitelenSitelenDocument!!.paragraphs(emptyMap()).flatten().flatMap { it.picture.drawOps }
        assertTrue(drawOps.any { it is DrawOp.Cloud })

        assertEquals("false", platform.settings["ssCapsules"])
        assertEquals(false, TranslatorViewModel(platform).state.value.capsules) // kept for next time
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun pickingLayoutsOnALongTextStaysResponsive() = runComposeUiTest {
        val viewModel = launch()
        type(LONG_TOKI_PONA)
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.tokiPona == LONG_TOKI_PONA }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.sitelenSitelenDocument != null }
        awaitTag(UiTags.ssPage(0))
        // each pick redraws only that sentence (cached drawings), so it must land quickly
        repeat(3) { attempt ->
            val before = viewModel.sitelenSitelenChoices.toMap()
            val (target, key) = switchableSentenceCenter(viewModel)
            onNodeWithTag(UiTags.ssPage(0)).scrollToIfNeeded().performTouchInput { click(target(width.toFloat(), height.toFloat())) }
            awaitTag(UiTags.LAYOUT_PICKER)
            onNodeWithTag(UiTags.layout(((before[key] ?: 0) + 1) % 2)).performClick()
            waitUntil("pick ${attempt + 1} registered within 1 s", timeoutMillis = 1_000) { viewModel.sitelenSitelenChoices.toMap() != before }
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    /**
     * Where to tap on page 0 to hit a sentence that has other layouts: the center of the first such sentence,
     * worked out from the current layout (the page's scale depends on the window, so a fixed spot can miss).
     * Returns a function of the page node's width and height, in pixels, and the sentence's key.
     */
    private fun switchableSentenceCenter(viewModel: TranslatorViewModel): Pair<(Float, Float) -> Offset, Pair<Int, Int>> {
        val state = viewModel.state.value
        val page = ssLayout(state.sitelenSitelenDocument!!.paragraphs(viewModel.sitelenSitelenChoices.toMap()), state.paper, null, state.columnScale).first()
        val placement = page.placements.first { it.key != null && it.variantCount > 1 }
        val view = page.viewport(state.frame)
        val at = { width: Float, height: Float ->
            val scale = minOf(width / view.width, height / view.height).toFloat()
            Offset(((placement.x + placement.width / 2 - view.x) * scale).toFloat(), ((placement.y + placement.height / 2 - view.y) * scale).toFloat())
        }
        return at to placement.key!!
    }

    private companion object {
        /** Several lines of toki pona: enough sentences for multiple columns. */
        val LONG_TOKI_PONA = listOf(
            "jan Jame li olin e jan Anjela. mi wile moku e mulapisu. o pana e tenpo lili mi mute luka luka.",
            "sina moku kepeken ilo lon tomo. soweli lili li lape lon tomo mi. mi tawa tomo mani.",
            "tenpo pini la mi moku e kili lon tomo. jan pona mi li pona mute. kon sina li ike.",
        ).joinToString("\n")
    }

    @Test
    fun copyInTheLatinViewPutsExactlyTheTextOnTheClipboard() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).scrollToIfNeeded().performClick()
        onNodeWithTag(UiTags.COPY).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { platform.sent.isNotEmpty() && !viewModel.state.value.exporting }
        val copied = platform.sent.single()
        assertEquals(FakePlatform.Kind.COPIED_TEXT, copied.kind)
        assertEquals("mi olin e sina.", copied.text)
        assertEquals("Copied", viewModel.state.value.status)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun a4PaperReflowsThePageAndIsRemembered() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.FRAME_FULL)
        setting(UiTags.FRAME_FULL).scrollToIfNeeded().performClick() // the whole sheet, so its shape shows the paper
        awaitSetting(UiTags.PAPER_A4)
        val letter = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().size
        setting(UiTags.PAPER_A4).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) {
            val a4 = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().size
            a4.height.toFloat() / a4.width > letter.height.toFloat() / letter.width // A4 is a taller, narrower sheet
        }
        assertEquals(PaperSize.A4, viewModel.state.value.paper)
        assertEquals("A4", platform.settings["ssPaper"])
        assertEquals(PaperSize.A4, TranslatorViewModel(platform).state.value.paper) // remembered on the next launch
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun landscapeTurnsThePageAndKeepsThePaper() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.FRAME_FULL)
        setting(UiTags.FRAME_FULL).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.PAPER_A4)
        setting(UiTags.PAPER_A4).scrollToIfNeeded().performClick()
        setting(UiTags.LANDSCAPE).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) {
            val page = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().size
            page.width > page.height // the sheet is wider than tall
        }
        assertEquals(PaperSize.A4_LANDSCAPE, viewModel.state.value.paper)
        setting(UiTags.PAPER_LETTER).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.paper == PaperSize.LETTER_LANDSCAPE } // switching paper keeps the orientation
        assertEquals("LETTER_LANDSCAPE", platform.settings["ssPaper"])
        assertEquals(PaperSize.LETTER_LANDSCAPE, TranslatorViewModel(platform).state.value.paper)
        setting(UiTags.PORTRAIT).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.paper == PaperSize.LETTER }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun paperAndOrientationShowOnlyForFullPage() = runComposeUiTest {
        launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.FRAME_FIT)
        setting(UiTags.FRAME_FIT).scrollToIfNeeded().performClick()
        waitForIdle()
        setting(UiTags.PAPER_LETTER).assertDoesNotExist()
        setting(UiTags.PAPER_A4).assertDoesNotExist()
        setting(UiTags.PORTRAIT).assertDoesNotExist()
        setting(UiTags.LANDSCAPE).assertDoesNotExist()
        setting(UiTags.FRAME_FULL).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.PAPER_A4)
        setting(UiTags.PAPER_LETTER).assertExists()
        setting(UiTags.PORTRAIT).assertExists()
        setting(UiTags.LANDSCAPE).assertExists()
        setting(UiTags.FRAME_FIT).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) {
            listOf(UiTags.PAPER_A4, UiTags.LANDSCAPE).all { onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isEmpty() }
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun exampleFillsTheInputAndClearEmptiesIt() = runComposeUiTest {
        val viewModel = launch()
        awaitTag(UiTags.example(0))
        onNodeWithTag(UiTags.example(0)).performClick()
        awaitOutput("mi olin e sina.")
        assertEquals("I love you.", viewModel.state.value.input)
        onNodeWithTag(UiTags.example(0)).assertDoesNotExist() // examples only show on the empty screen
        onNodeWithTag(UiTags.CLEAR).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.input.isEmpty() }
        awaitTag(UiTags.example(0))
        onNodeWithTag(UiTags.CLEAR).assertDoesNotExist()
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun wordByWordIsFoldedAwayUntilAsked() = runComposeUiTest {
        launch()
        type("mi olin e sina.")
        awaitTag(UiTags.GLOSS_TOGGLE)
        onNodeWithTag(UiTags.GLOSS).assertDoesNotExist()
        onNodeWithTag(UiTags.GLOSS_TOGGLE).performClick()
        awaitTag(UiTags.GLOSS)
        onNodeWithTag(UiTags.GLOSS_TOGGLE).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.GLOSS)).fetchSemanticsNodes().isEmpty() }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun layoutPickerCancelKeepsThePickAndDefaultResetsIt() = runComposeUiTest {
        val viewModel = launch()
        type("jan Jame li olin e jan Anjela.")
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        fun openPicker() {
            onNodeWithTag(UiTags.ssPage(0)).scrollToIfNeeded().performTouchInput { click(center) }
            awaitTag(UiTags.LAYOUT_PICKER)
        }
        openPicker()
        onNodeWithTag(UiTags.layout(1)).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.sitelenSitelenChoices[0 to 0] == 1 }

        openPicker()
        onNodeWithTag(UiTags.LAYOUT_CANCEL).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.LAYOUT_PICKER)).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, viewModel.sitelenSitelenChoices[0 to 0], "cancel changes nothing")

        // switching views and back keeps the pick: only editing the text resets it
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).scrollToIfNeeded().performClick()
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        assertEquals(1, viewModel.sitelenSitelenChoices[0 to 0])

        openPicker()
        onNodeWithTag(UiTags.layout(0)).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.sitelenSitelenChoices.isEmpty() } // "Default" goes back to the engine's pick
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun longPressPreviewsALayoutCheckUsesItAndXGoesBack() = runComposeUiTest {
        val viewModel = launch()
        type("jan Jame li olin e jan Anjela.")
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.ssPage(0)).scrollToIfNeeded().performTouchInput { click(center) }
        awaitTag(UiTags.LAYOUT_PICKER)

        // X closes the preview only: back to the grid, nothing picked
        onNodeWithTag(UiTags.layout(1)).performTouchInput { longClick() }
        awaitTag(UiTags.LAYOUT_PREVIEW)
        onNodeWithTag(UiTags.PREVIEW_CANCEL).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.LAYOUT_PREVIEW)).fetchSemanticsNodes().isEmpty() }
        onNodeWithTag(UiTags.LAYOUT_PICKER).assertExists()
        assertTrue(viewModel.sitelenSitelenChoices.isEmpty())

        // the check uses the layout and closes both dialogs
        onNodeWithTag(UiTags.layout(1)).performTouchInput { longClick() }
        awaitTag(UiTags.LAYOUT_PREVIEW)
        onNodeWithTag(UiTags.PREVIEW_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.sitelenSitelenChoices[0 to 0] == 1 }
        waitUntil(timeoutMillis = timeout) {
            listOf(UiTags.LAYOUT_PREVIEW, UiTags.LAYOUT_PICKER).all { onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isEmpty() }
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun restingTheMouseOnALayoutOpensItsPreview() = runComposeUiTest {
        launch()
        type("jan Jame li olin e jan Anjela.")
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.ssPage(0)).scrollToIfNeeded().performTouchInput { click(center) }
        awaitTag(UiTags.LAYOUT_PICKER)
        onNodeWithTag(UiTags.layout(1)).performMouseInput { moveTo(center) }
        awaitTag(UiTags.LAYOUT_PREVIEW)
        onNodeWithTag(UiTags.PREVIEW_CANCEL).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.LAYOUT_PREVIEW)).fetchSemanticsNodes().isEmpty() }
        // with the mouse still resting there, the preview doesn't pop straight back up
        mainClock.advanceTimeBy(1_500)
        onNodeWithTag(UiTags.LAYOUT_PREVIEW).assertDoesNotExist()
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun wideLayoutPutsToolsOnTheLeftAndPicturesInTheRest() = runComposeUiTest {
        val viewModel = launch(layout = AppLayout.WIDE)
        awaitTag(UiTags.layoutRoot(AppLayout.WIDE))
        awaitTag(UiTags.example(0)) // the empty screen's examples sit in the tools panel
        onNodeWithTag(UiTags.TOOLS_PANEL).assertExists()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        awaitSetting(UiTags.FRAME_FULL)
        val tools = onNodeWithTag(UiTags.TOOLS_PANEL).fetchSemanticsNode().boundsInRoot
        val content = onNodeWithTag(UiTags.CONTENT_PANEL).fetchSemanticsNode().boundsInRoot
        val frameChip = setting(UiTags.FRAME_FULL).fetchSemanticsNode().boundsInRoot
        val send = onNodeWithTag(UiTags.SEND).fetchSemanticsNode().boundsInRoot
        val page = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().boundsInRoot
        val input = onNodeWithTag(UiTags.INPUT).fetchSemanticsNode().boundsInRoot
        assertTrue(tools.right <= content.left, "tools panel is left of the content")
        assertTrue(frameChip.right <= tools.right && send.right <= tools.right, "page settings and Send are in the tools panel")
        assertTrue(page.left >= content.left, "the pictures are in the content panel")
        assertTrue(input.bottom <= tools.top, "the text box is above both panels")
        assertTrue(input.width > tools.width, "the text box spans the window")
        // the page settings work from the tools panel
        setting(UiTags.FRAME_FULL).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.PAPER_A4)
        setting(UiTags.PAPER_A4).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.paper == PaperSize.A4 }
        // and each setting shows only once
        assertEquals(1, onAllNodes(hasTestTag(UiTags.FRAME_FULL)).fetchSemanticsNodes().size)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun wideLayoutCopiesThePicture() = runComposeUiTest {
        val viewModel = launch(layout = AppLayout.WIDE)
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.COPY).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { platform.sent.isNotEmpty() && !viewModel.state.value.exporting }
        val copied = platform.sent.single()
        assertEquals(FakePlatform.Kind.COPIED_IMAGE, copied.kind)
        assertTrue(copied.png!!.isPng())
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun wideLayoutFitsThePictureWithoutScrollingAndPagesThroughLongText() = runComposeUiTest {
        val viewModel = launch(layout = AppLayout.WIDE)
        type(LONG_TOKI_PONA)
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.tokiPona == LONG_TOKI_PONA }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        setting(UiTags.FRAME_FULL).scrollToIfNeeded().performClick() // a whole sheet: tall, so it must shrink to fit
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.frame == SsFrame.FULL_PAGE }
        waitForIdle()
        val content = onNodeWithTag(UiTags.CONTENT_PANEL).fetchSemanticsNode().boundsInRoot
        val page = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().boundsInRoot
        assertTrue(page.top >= content.top && page.bottom <= content.bottom, "the page fits the panel's height: $page in $content")
        assertTrue(page.left >= content.left && page.right <= content.right, "the page fits the panel's width")

        // more than one page: one at a time, with page buttons
        if (onAllNodes(hasTestTag(UiTags.PAGE_NEXT)).fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithTag(UiTags.PAGE_PREV).assertIsNotEnabled()
            onNodeWithTag(UiTags.PAGE_NEXT).performClick()
            awaitTag(UiTags.ssPage(1))
            onNodeWithTag(UiTags.ssPage(0)).assertDoesNotExist()
            onNodeWithTag(UiTags.PAGE_LABEL).assertTextContains("Page 2 of", substring = true)
            onNodeWithTag(UiTags.PAGE_PREV).performClick()
            awaitTag(UiTags.ssPage(0))
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun pictureModeFitsThePictureAndFoldsTheRest() = runComposeUiTest {
        val viewModel = launch()
        // toki pona in, so the translation has a word-by-word gloss to unfold
        type("mi olin e sina. sina jan pona mi.")
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.result?.gloss?.isNotBlank() == true }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.PICTURE_MODE)
        awaitTag(UiTags.ssPage(0))
        // the settings are folded away until asked for
        onNodeWithTag(UiTags.FRAME_FIT).assertDoesNotExist()
        onNodeWithTag(UiTags.PAGE_SETTINGS_TOGGLE).performClick()
        awaitTag(UiTags.FRAME_FIT)
        onNodeWithTag(UiTags.INCLUDE_LATIN).assertExists()
        onNodeWithTag(UiTags.PAGE_SETTINGS_TOGGLE).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.FRAME_FIT)).fetchSemanticsNodes().isEmpty() }
        // the page sits wholly on screen, above Send
        waitForIdle()
        val root = onNodeWithTag(UiTags.PICTURE_MODE).fetchSemanticsNode().boundsInRoot
        val page = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().boundsInRoot
        val send = onNodeWithTag(UiTags.SEND).fetchSemanticsNode().boundsInRoot
        assertTrue(page.top >= root.top && page.bottom <= send.top, "the page is fully visible above Send: $page, Send $send")
        // the translation unfolds and folds back
        onNodeWithTag(UiTags.RESULT_TOGGLE).performClick()
        awaitTag(UiTags.GLOSS_TOGGLE)
        onNodeWithTag(UiTags.RESULT_TOGGLE).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.GLOSS_TOGGLE)).fetchSemanticsNodes().isEmpty() }
        // back to Latin: the normal scrolling column
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.PICTURE_MODE)).fetchSemanticsNodes().isEmpty() }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun viewerShowsThePictureFullScreenWithZoomAndPages() = runComposeUiTest {
        val viewModel = launch()
        type(LONG_TOKI_PONA)
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.tokiPona == LONG_TOKI_PONA }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.FRAME_FULL)
        setting(UiTags.FRAME_FULL).performClick() // whole sheets, so a long text spans pages
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.frame == SsFrame.FULL_PAGE }
        awaitTag(UiTags.VIEWER_OPEN)
        onNodeWithTag(UiTags.VIEWER_OPEN).performClick()
        awaitTag(UiTags.VIEWER)
        awaitTag(UiTags.viewerPage(0))
        val screen = onNodeWithTag(UiTags.VIEWER).fetchSemanticsNode().boundsInRoot
        val page = onNodeWithTag(UiTags.viewerPage(0)).fetchSemanticsNode().boundsInRoot
        assertTrue(page.top >= screen.top && page.bottom <= screen.bottom && page.right <= screen.right, "the page fits the screen")
        assertTrue(page.height > screen.height * 0.5f, "and uses most of it")
        // zoom in and back out
        onNodeWithTag(UiTags.VIEWER_ZOOM_OUT).assertIsNotEnabled()
        onNodeWithTag(UiTags.VIEWER_ZOOM_IN).performClick()
        onNodeWithTag(UiTags.VIEWER_ZOOM_OUT).assertIsEnabled().performClick()
        onNodeWithTag(UiTags.VIEWER_ZOOM_OUT).assertIsNotEnabled()
        // pages, when there is more than one
        if (onAllNodes(hasTestTag(UiTags.VIEWER_NEXT)).fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithTag(UiTags.VIEWER_NEXT).performClick()
            awaitTag(UiTags.viewerPage(1))
        }
        onNodeWithTag(UiTags.VIEWER_CLOSE).performClick()
        waitUntil(timeoutMillis = timeout) { onAllNodes(hasTestTag(UiTags.VIEWER)).fetchSemanticsNodes().isEmpty() }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun everyColumnWidthPositionChangesTheColumnsAndResets() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.COLUMN_WIDTH)
        setting(UiTags.COLUMN_WIDTH_VALUE).assertTextEquals("4 columns · 1.65 in") // Letter portrait default
        onNodeWithTag(UiTags.COLUMN_WIDTH_RESET).assertDoesNotExist()
        val choices = SsPageLayout.columnChoices(PaperSize.LETTER)
        // each slider position gives a different number of columns
        val seen = mutableSetOf<Int>()
        for (position in 0..(choices.last - choices.first)) {
            setting(UiTags.COLUMN_WIDTH).scrollToIfNeeded().performSemanticsAction(SemanticsActions.SetProgress) { it(position.toFloat()) }
            waitForIdle()
            seen += SsPageLayout.columnsFor(PaperSize.LETTER, SsPageLayout.targetColumnWidth(PaperSize.LETTER, viewModel.state.value.columnScale.toDouble()))
        }
        assertEquals(choices.toSet(), seen, "every position is a different column count")
        assertTrue(platform.settings["ssColumnScale"] != null, "the width is saved")
        onNodeWithTag(UiTags.COLUMN_WIDTH_RESET).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.columnScale == 1f }
        onNodeWithTag(UiTags.COLUMN_WIDTH_VALUE).assertTextEquals("4 columns · 1.65 in")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun lineThicknessSliderStepsSavesAndResets() = runComposeUiTest {
        val viewModel = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitSetting(UiTags.STROKE_WIDTH)
        setting(UiTags.STROKE_WIDTH_VALUE).assertTextEquals("100%")
        onNodeWithTag(UiTags.STROKE_WIDTH_RESET).assertDoesNotExist()
        setting(UiTags.STROKE_WIDTH).scrollToIfNeeded().performSemanticsAction(SemanticsActions.SetProgress) { it(0.52f) }
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.strokeScale == 0.5f } // snapped to a 10% step
        onNodeWithTag(UiTags.STROKE_WIDTH_VALUE).assertTextEquals("50%")
        setting(UiTags.STROKE_WIDTH).performSemanticsAction(SemanticsActions.SetProgress) { it(1.5f) }
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.strokeScale == 1.5f }
        assertEquals("1.5", platform.settings["ssStrokeScale"])
        assertEquals(1.5f, TranslatorViewModel(platform).state.value.strokeScale) // remembered on the next launch
        // the picture sent is drawn with the thicker lines too
        onNodeWithTag(UiTags.COPY).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { platform.sent.isNotEmpty() && !viewModel.state.value.exporting }
        onNodeWithTag(UiTags.STROKE_WIDTH_RESET).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.strokeScale == 1f }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun narrowWritingControlUsesShortLabels() = runComposeUiTest {
        val viewModel = TranslatorViewModel(platform)
        var narrow by mutableStateOf(true)
        setContent { Box(Modifier.width(if (narrow) 320.dp else 700.dp)) { App(viewModel, AppLayout.COMPACT) } }
        type("I love you.")
        awaitOutput("mi olin e sina.")
        awaitTag(UiTags.style(GlyphStyle.SITELEN_PONA))
        // narrow: "pona" and "sitelen" instead of two cut-off "sitelen…"; Latin keeps its name
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_PONA)).assertTextEquals("Pona")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).assertTextEquals("Sitelen")
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).assertTextEquals("Latin")
        for (style in GlyphStyle.entries) onNodeWithTag(UiTags.style(style)).assertContentDescriptionContains(style.label)
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_PONA)).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.glyphStyle == GlyphStyle.SITELEN_PONA }
        // wide enough: the full names come back
        narrow = false
        waitUntil(timeoutMillis = timeout) {
            onAllNodes(hasTestTag(UiTags.style(GlyphStyle.SITELEN_PONA)) and hasText("Sitelen Pona")).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).assertTextEquals("Sitelen Sitelen")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun titleCaseCapitalizesWordsButNotJoiningWords() {
        assertEquals("Sitelen Pona", titleCase("sitelen pona"))
        assertEquals("Fit to Message", titleCase("Fit to message"))
        assertEquals("To the End", titleCase("to the end")) // the first word is always capitalized
        assertEquals("A4", titleCase("A4"))
    }

    @Test
    fun withoutAShareSheetOnlyCopyIsOffered() = runComposeUiTest {
        val desktopLike = FakePlatform(canShare = false)
        val viewModel = launch(platform = desktopLike)
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.COPY)
        onNodeWithTag(UiTags.SEND).assertDoesNotExist() // Send would only repeat Copy
        onNodeWithTag(UiTags.COPY).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { desktopLike.sent.isNotEmpty() && !viewModel.state.value.exporting }
        assertEquals(FakePlatform.Kind.COPIED_IMAGE, desktopLike.sent.single().kind)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun withAShareSheetSendIsOffered() = runComposeUiTest {
        launch(platform = FakePlatform(canShare = true))
        type("I love you.")
        awaitOutput("mi olin e sina.")
        awaitTag(UiTags.SEND)
        onNodeWithTag(UiTags.COPY).assertExists()
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    /** The color sets kept in [platform]'s settings, as the app keeps them. */
    private fun colorStore(platform: FakePlatform = this.platform) = SsColorSetStore(object : SettingsStore {
        override fun load(key: String) = platform.settings[key]
        override fun save(key: String, value: String) { platform.settings[key] = value }
    })

    /** Types "I love you.", waits for "mi olin e sina." and switches to sitelen sitelen. */
    private fun ComposeUiTest.showSitelenSitelen(viewModel: TranslatorViewModel) {
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.sitelenSitelenDocument != null }
    }

    @Test
    fun aColorSetPickedFromTheDropdownColorsThePictureAndIsRemembered() = runComposeUiTest {
        // a saved set with red poured into every area of mi, olin and sina
        val red = 0xFFE53935
        val glyphs = com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs.parse(java.io.File(System.getProperty("app.resources"), "sitelen_sitelen.txt").readText())
        var set = SsColorSet("Red")
        for (word in listOf("mi", "olin", "sina")) for (row in 0 until 40) for (column in 0 until 40) {
            set = set.pour(glyphs.bucket, "tp-wg-$word", (column + 0.5) / 40, (row + 0.5) / 40, red) // one fill per area
        }
        val id = colorStore().save(set)

        val viewModel = launch()
        showSitelenSitelen(viewModel)
        awaitSetting(UiTags.COLOR_SET_MENU)
        setting(UiTags.COLOR_SET_MENU).scrollToIfNeeded().assertTextContains("Black and white", substring = true)
        setting(UiTags.COLOR_SET_MENU).performClick()
        awaitTag(UiTags.colorSetItem(id))
        onNodeWithTag(UiTags.colorSetItem(id)).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colorSetId == id }
        setting(UiTags.COLOR_SET_MENU).assertTextContains("Red", substring = true)
        assertEquals(id, platform.settings["ssColorSet"])
        assertEquals(id, TranslatorViewModel(platform).state.value.colorSetId) // remembered on the next launch

        // the picture that's copied is drawn in the set's colors
        onNodeWithTag(UiTags.COPY).scrollToIfNeeded().performClick()
        waitUntil(timeoutMillis = timeout) { platform.sent.isNotEmpty() && !viewModel.state.value.exporting }
        val image = ImageIO.read(ByteArrayInputStream(platform.sent.single().png!!))
        var redPixels = 0
        for (x in 0 until image.width step 2) for (y in 0 until image.height step 2) {
            val rgb = image.getRGB(x, y)
            if ((rgb shr 16 and 0xFF) > 200 && (rgb shr 8 and 0xFF) < 90 && (rgb and 0xFF) < 90) redPixels++
        }
        assertTrue(redPixels > 100, "the copied picture should have red regions, found $redPixels red pixels")

        // back to black and white
        setting(UiTags.COLOR_SET_MENU).performClick()
        awaitTag(UiTags.colorSetItem(null))
        onNodeWithTag(UiTags.colorSetItem(null)).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colorSetId == null }
        assertEquals("", platform.settings["ssColorSet"])
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun theColorEditorMakesPaintsRenamesCopiesAndDeletesSets() = runComposeUiTest {
        val viewModel = launch()
        showSitelenSitelen(viewModel)
        awaitSetting(UiTags.COLOR_EDIT)
        setting(UiTags.COLOR_EDIT).scrollToIfNeeded().performClick()
        awaitTag(UiTags.COLOR_EDITOR)
        onNodeWithTag(UiTags.COLOR_RENAME).assertIsNotEnabled() // black and white can't be painted or renamed

        // a new set, named in the dialog, is put in use
        onNodeWithTag(UiTags.COLOR_NEW).performClick()
        awaitTag(UiTags.COLOR_NAME_FIELD)
        onNodeWithTag(UiTags.COLOR_NAME_FIELD).performTextReplacement("Spring")
        onNodeWithTag(UiTags.COLOR_DIALOG_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.name == "Spring" }
        val id = viewModel.state.value.colorSetId!!

        // the grid starts with the Words heading; searching a group's name shows only that group
        awaitTag(UiTags.COLOR_SEARCH)
        awaitTag(UiTags.colorGroup("WORDS"))
        onNodeWithTag(UiTags.COLOR_SEARCH).performTextReplacement("punctuation")
        awaitTag(UiTags.colorGroup("PUNCTUATION"))
        onNodeWithTag(UiTags.colorGroup("WORDS")).assertDoesNotExist()
        awaitTag(UiTags.colorGlyph("tp-wg-period"))
        // "la" is a mark between clauses, so it's under Punctuation, not Words (its label says so, and search finds it there)
        onNodeWithTag(UiTags.COLOR_SEARCH).performTextReplacement("la (punctuation")
        awaitTag(UiTags.colorGlyph("tp-wg-la"))
        onNodeWithTag(UiTags.colorGroup("PUNCTUATION")).assertExists()
        onNodeWithTag(UiTags.colorGroup("WORDS")).assertDoesNotExist()
        assertTrue(
            onNodeWithTag(UiTags.colorGlyph("tp-wg-la")).fetchSemanticsNode().positionInRoot.y >
                onNodeWithTag(UiTags.colorGroup("PUNCTUATION")).fetchSemanticsNode().positionInRoot.y,
            "la is listed under the Punctuation heading",
        )

        // the check boxes: all on to start; unchecking Word hides the words, checking it again brings them back
        onNodeWithTag(UiTags.COLOR_SEARCH).performTextReplacement("")
        awaitTag(UiTags.colorGroup("WORDS"))
        onNodeWithTag(UiTags.colorFilter("WORDS")).assertIsOn()
        onNodeWithTag(UiTags.colorFilter("WORDS")).performClick()
        onNodeWithTag(UiTags.colorFilter("WORDS")).assertIsOff()
        onNodeWithTag(UiTags.colorGroup("WORDS")).assertDoesNotExist()
        awaitTag(UiTags.colorGroup("SYLLABLES")) // the next group moves up to the top
        onNodeWithTag(UiTags.colorFilter("WORDS")).performClick()
        awaitTag(UiTags.colorGroup("WORDS"))
        // with only Punctuation checked, only marks show
        for (kind in listOf("WORDS", "SYLLABLES", "CONTAINERS")) onNodeWithTag(UiTags.colorFilter(kind)).performClick()
        awaitTag(UiTags.colorGroup("PUNCTUATION"))
        onNodeWithTag(UiTags.colorGroup("WORDS")).assertDoesNotExist()
        onNodeWithTag(UiTags.colorGroup("SYLLABLES")).assertDoesNotExist()
        onNodeWithTag(UiTags.colorGroup("CONTAINERS")).assertDoesNotExist()
        for (kind in listOf("WORDS", "SYLLABLES", "CONTAINERS")) onNodeWithTag(UiTags.colorFilter(kind)).performClick()

        // find the cartouche, pick the first color and tap the middle of the large glyph: the bucket fills it
        onNodeWithTag(UiTags.COLOR_SEARCH).performTextReplacement("cartouche")
        awaitTag(UiTags.colorGlyph("tp-c-cartouche"))
        onNodeWithTag(UiTags.colorGlyph("tp-c-cartouche")).performClick()
        onNodeWithTag(UiTags.colorSwatch(0)).performClick()
        onNodeWithTag(UiTags.COLOR_CANVAS).performTouchInput { click(center) }
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.fillsFor("tp-c-cartouche")?.map { it.color } == listOf(PALETTE[0]) }
        assertEquals(listOf(PALETTE[0]), colorStore().all().single { it.id == id }.set.fillsFor("tp-c-cartouche").map { it.color }) // saved at once
        // pouring another color in the same area replaces the first
        onNodeWithTag(UiTags.colorSwatch(1)).performClick()
        onNodeWithTag(UiTags.COLOR_CANVAS).performTouchInput { click(center) }
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.fillsFor("tp-c-cartouche")?.map { it.color } == listOf(PALETTE[1]) }
        // tapping outside the glyph (the corner of the canvas) pours nothing
        onNodeWithTag(UiTags.COLOR_CANVAS).performTouchInput { click(Offset(2f, 2f)) }
        waitForIdle()
        assertEquals(1, viewModel.state.value.colors?.fillsFor("tp-c-cartouche")?.size)

        // a copy keeps the colors and is put in use
        onNodeWithTag(UiTags.COLOR_DUPLICATE).performClick()
        awaitTag(UiTags.COLOR_NAME_FIELD)
        onNodeWithTag(UiTags.COLOR_NAME_FIELD).assertTextContains("Spring copy", substring = true)
        onNodeWithTag(UiTags.COLOR_DIALOG_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colorSets.size == 2 }
        val copyId = viewModel.state.value.colorSetId!!
        assertTrue(copyId != id)
        assertEquals(listOf(PALETTE[1]), viewModel.state.value.colors?.fillsFor("tp-c-cartouche-wide")?.map { it.color }) // tall and wide versions share it

        // the eraser empties the area back to white, in the copy only
        onNodeWithTag(UiTags.COLOR_ERASER).performClick()
        onNodeWithTag(UiTags.COLOR_CANVAS).performTouchInput { click(center) }
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.fillsFor("tp-c-cartouche")?.isEmpty() == true }
        assertEquals(listOf(PALETTE[1]), viewModel.state.value.colorSets.single { it.id == id }.set.fillsFor("tp-c-cartouche").map { it.color })

        // rename the copy
        onNodeWithTag(UiTags.COLOR_RENAME).performClick()
        awaitTag(UiTags.COLOR_NAME_FIELD)
        onNodeWithTag(UiTags.COLOR_NAME_FIELD).performTextReplacement("Summer")
        onNodeWithTag(UiTags.COLOR_DIALOG_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.name == "Summer" }

        // delete it: the other set stays, and sitelen sitelen goes back to black and white
        onNodeWithTag(UiTags.COLOR_DELETE).performClick()
        awaitTag(UiTags.COLOR_DIALOG_OK)
        onNodeWithTag(UiTags.COLOR_DIALOG_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colorSets.size == 1 }
        assertEquals(null, viewModel.state.value.colorSetId)
        assertEquals(listOf("Spring"), TranslatorViewModel(platform).state.value.colorSets.map { it.set.name }) // kept for next time

        // back to the translator
        onNodeWithTag(UiTags.COLOR_EDITOR_BACK).performClick()
        awaitTag(UiTags.layoutRoot(AppLayout.COMPACT))
        onNodeWithTag(UiTags.COLOR_EDITOR).assertDoesNotExist()
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun customColorsAreMadeWithThePickerAndTheCloudCanBePainted() = runComposeUiTest {
        val viewModel = launch()
        showSitelenSitelen(viewModel)
        viewModel.onColorEditorOpen(true)
        awaitTag(UiTags.COLOR_NEW)
        viewModel.createColorSet("Custom")
        awaitTag(UiTags.COLOR_CUSTOM_ADD)

        // the picker: type a hex code, use it; it joins the palette, is remembered, and is the color in use
        onNodeWithTag(UiTags.COLOR_CUSTOM_ADD).performClick()
        awaitTag(UiTags.COLOR_HEX_FIELD)
        onNodeWithTag(UiTags.COLOR_HEX_FIELD).performTextReplacement("#123456")
        onNodeWithTag(UiTags.COLOR_PICKER_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.customColors == listOf(0xFF123456) }
        assertEquals("#123456", platform.settings["colorCustom"])
        assertEquals(listOf(0xFF123456), TranslatorViewModel(platform).state.value.customColors) // kept for next time
        awaitTag(UiTags.customSwatch(0))

        // the cloud: one area, filled by a tap anywhere inside it, with the custom color
        onNodeWithTag(UiTags.COLOR_SEARCH).performTextReplacement("cloud")
        awaitTag(UiTags.colorGlyph(SsColorSet.CLOUD))
        onNodeWithTag(UiTags.colorGlyph(SsColorSet.CLOUD)).performClick()
        onNodeWithTag(UiTags.COLOR_CANVAS).performTouchInput { click(center) }
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.wholeFill(SsColorSet.CLOUD) == 0xFF123456 }
        // Clear glyph empties it again
        onNodeWithTag(UiTags.COLOR_CLEAR_GLYPH).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.colors?.wholeFill(SsColorSet.CLOUD) == null }

        // dragging on the picker's square changes the color away from where it started
        onNodeWithTag(UiTags.COLOR_CUSTOM_ADD).performClick()
        awaitTag(UiTags.COLOR_PICKER_SQUARE)
        onNodeWithTag(UiTags.COLOR_PICKER_HUE).performTouchInput { click(Offset(width * 0.66f, centerY)) } // a blue hue
        // the very corner (full color, full brightness) must take a tap, rounded clip or not
        onNodeWithTag(UiTags.COLOR_PICKER_SQUARE).performTouchInput { click(Offset(width - 1f, 1f)) }
        onNodeWithTag(UiTags.COLOR_PICKER_OK).performClick()
        waitUntil(timeoutMillis = timeout) { viewModel.state.value.customColors.size == 2 }
        val picked = viewModel.state.value.customColors.first()
        assertTrue((picked and 0xFF) > 200 && (picked shr 16 and 0xFF) < 80, "expected a bright blue, got ${SsColorMath.toHex(picked)}")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun helpOpensFromTheTopBarAndUnderTheActionsAndWalksThroughTopics() = runComposeUiTest {
        val viewModel = launch()
        // before anything is typed, the top bar's help button is there
        onNodeWithTag(UiTags.HELP_TOP).performClick()
        awaitTag(UiTags.HELP_SCREEN)
        for (topic in com.madsonnoir.tokipona.help.HELP_TOPICS.take(3)) awaitTag(UiTags.helpTopic(topic.id))
        // a topic opens on its own page; back goes to the list, then to the translator
        onNodeWithTag(UiTags.helpTopic("translate")).performClick()
        awaitTag(UiTags.helpPage("translate"))
        assertEquals("translate", viewModel.state.value.helpTopic)
        onNodeWithTag(UiTags.HELP_BACK).performClick()
        awaitTag(UiTags.helpTopic("translate"))
        onNodeWithTag(UiTags.helpPage("translate")).assertDoesNotExist()
        onNodeWithTag(UiTags.HELP_BACK).performClick()
        awaitTag(UiTags.INPUT)
        onNodeWithTag(UiTags.HELP_SCREEN).assertDoesNotExist()

        // the Help button under the actions, in every writing
        type("I love you.")
        awaitOutput("mi olin e sina.")
        for (style in GlyphStyle.entries) {
            onNodeWithTag(UiTags.style(style)).scrollToIfNeeded().performClick()
            awaitTag(UiTags.HELP_BUTTON)
        }
        onNodeWithTag(UiTags.HELP_BUTTON).scrollToIfNeeded().performClick()
        awaitTag(UiTags.HELP_SCREEN)
        assertEquals(null, viewModel.state.value.helpTopic) // it opens at the list of topics
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun everyHelpPictureNameIsUsedAndEveryTopicHasSteps() {
        val topics = com.madsonnoir.tokipona.help.HELP_TOPICS
        val used = topics.flatMap { topic -> topic.steps.mapNotNull { it.image } }
        assertEquals(com.madsonnoir.tokipona.help.HelpImages.ALL.toSet(), used.toSet()) // the generator makes exactly these
        assertEquals(topics.size, topics.map { it.id }.toSet().size)
        assertTrue(topics.all { it.steps.isNotEmpty() && it.title.isNotBlank() && it.summary.isNotBlank() })
    }
}
