package com.madsonnoir.tokipona

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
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
import androidx.compose.ui.geometry.Offset
import com.madsonnoir.tokipona.glyphs.ssLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.viewport
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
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
    private val timeoutMs = 10_000L

    /** Stands in for the OS: nothing is really shared, and the developer's own settings are never touched. */
    private val platform = FakePlatform()

    /** Shows the app with a fresh ViewModel on [platform]. */
    private fun ComposeUiTest.launch(platform: FakePlatform = this@AppUiTest.platform): TranslatorViewModel {
        val vm = TranslatorViewModel(platform)
        setContent { App(vm) }
        return vm
    }

    /** Replaces the input text. */
    private fun ComposeUiTest.type(text: String) = onNodeWithTag(UiTags.INPUT).performTextReplacement(text)

    /** Waits until the output shows [expected]. */
    private fun ComposeUiTest.awaitOutput(expected: String) =
        waitUntil(timeoutMillis = timeoutMs) { onAllNodes(hasTestTag(UiTags.OUTPUT) and hasText(expected)).fetchSemanticsNodes().isNotEmpty() }

    /** Waits until a node tagged [tag] exists. */
    private fun ComposeUiTest.awaitTag(tag: String) =
        waitUntil(timeoutMillis = timeoutMs) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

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
        val vm = launch()
        // several quick edits inside the debounce window: only the final text is translated
        type("I"); type("I love"); type("I love you.")
        awaitOutput("mi olin e sina.")
        assertEquals("mi olin e sina.", vm.state.value.result?.output)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun swapTurnsTheTranslationIntoTheInput() = runComposeUiTest {
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.SWAP).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.input == "mi olin e sina." && vm.state.value.result?.output == "I love you." }
        assertEquals(Direction.TP_TO_EN, vm.state.value.effective)
        // swapping straight back restores the original English, not a translation of the translation
        onNodeWithTag(UiTags.SWAP).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.input == "I love you." && vm.state.value.result?.output == "mi olin e sina." }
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
        val vm = launch()
        type("jan Jame li olin e jan Anjela.")
        // toki pona typed on the English side is detected, so the output is the English
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        // Fit to message crops the page to the drawing, so the middle of the page is the sentence
        onNodeWithTag(UiTags.ssPage(0)).performScrollTo().performTouchInput { click(center) }
        awaitTag(UiTags.LAYOUT_PICKER)
        onNodeWithTag(UiTags.layout(1)).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.ssChoices.isNotEmpty() }
        assertEquals(1, vm.ssChoices[0 to 0])
        onNodeWithTag(UiTags.LAYOUT_PICKER).assertDoesNotExist() // picking closes the dialog

        type("mi moku.")
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.tokiPona.isNotBlank() && vm.state.value.tokiPona != "jan Jame li olin e jan Anjela." }
        assertTrue(vm.ssChoices.isEmpty(), "choices reset when the text changes")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun copyPreparesThePictureOffTheMainThreadThenFinishes() = runComposeUiTest {
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        // sitelen sitelen always has a picture (sitelen pona needs its font loaded first)
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.COPY).performScrollTo().assertIsEnabled().performClick()
        // while the picture is built, both buttons are disabled
        if (vm.state.value.exporting) onNodeWithTag(UiTags.SEND).assertIsNotEnabled()
        waitUntil(timeoutMillis = timeoutMs) { !vm.state.value.exporting }
        onNodeWithTag(UiTags.COPY).assertIsEnabled()
        assertEquals("Copied image", vm.state.value.status)
        val copied = platform.sent.single()
        assertEquals(FakePlatform.Kind.COPIED_IMAGE, copied.kind)
        assertEquals(vm.messageToSend(), copied.text)
        assertTrue(copied.png!!.isPng(), "the clipboard gets a PNG")
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun sendSharesTheGlyphPictureWithTheMessageAsItsCaption() = runComposeUiTest {
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.SEND).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { platform.sent.isNotEmpty() && !vm.state.value.exporting }
        val shared = platform.sent.single()
        assertEquals(FakePlatform.Kind.IMAGE, shared.kind)
        assertEquals(vm.messageToSend(), shared.text)
        assertTrue(shared.png!!.isPng())
        assertEquals("Shared image", vm.state.value.status)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun sendInTheLatinViewSharesExactlyTheText() = runComposeUiTest {
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).performScrollTo().performClick()
        onNodeWithTag(UiTags.SEND).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { platform.sent.isNotEmpty() && !vm.state.value.exporting }
        val shared = platform.sent.single()
        assertEquals(FakePlatform.Kind.TEXT, shared.kind)
        assertEquals("mi olin e sina.", shared.text)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun aFailingShareIsReportedNotACrash() = runComposeUiTest {
        val vm = launch(FakePlatform(failure = IllegalStateException("no share sheet")))
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.SEND).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.status.startsWith("Couldn't") }
        assertEquals("Couldn't share (IllegalStateException)", vm.state.value.status)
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
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.FRAME_FULL)
        onNodeWithTag(UiTags.FRAME_FULL).performScrollTo().performClick()
        onNodeWithTag(UiTags.CAPTION_ENGLISH).performScrollTo().performClick()

        assertEquals("FULL_PAGE", platform.settings["ssFrame"])
        // a fresh ViewModel on the same settings store is what the app gets on its next launch
        val next = TranslatorViewModel(platform).state.value
        assertEquals(SsFrame.FULL_PAGE, next.frame)
        assertTrue(next.captionEnglish)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun pickingLayoutsOnALongTextStaysResponsive() = runComposeUiTest {
        val vm = launch()
        type(LONG_TOKI_PONA)
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.tokiPona == LONG_TOKI_PONA }
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.ssDoc != null }
        awaitTag(UiTags.ssPage(0))
        // each pick redraws only that sentence (cached drawings), so it must land quickly
        repeat(3) { n ->
            val before = vm.ssChoices.toMap()
            val (target, key) = switchableSentenceCenter(vm)
            onNodeWithTag(UiTags.ssPage(0)).performScrollTo().performTouchInput { click(target(width.toFloat(), height.toFloat())) }
            awaitTag(UiTags.LAYOUT_PICKER)
            onNodeWithTag(UiTags.layout(((before[key] ?: 0) + 1) % 2)).performClick()
            waitUntil("pick ${n + 1} registered within 1 s", timeoutMillis = 1_000) { vm.ssChoices.toMap() != before }
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    /**
     * Where to tap on page 0 to hit a sentence that has other layouts: the center of the first such sentence,
     * worked out from the current layout (the page's scale depends on the window, so a fixed spot can miss).
     * Returns a function of the page node's width and height, in pixels, and the sentence's key.
     */
    private fun switchableSentenceCenter(vm: TranslatorViewModel): Pair<(Float, Float) -> Offset, Pair<Int, Int>> {
        val s = vm.state.value
        val page = ssLayout(s.ssDoc!!.paragraphs(vm.ssChoices.toMap()), s.paper, null).first()
        val p = page.placements.first { it.key != null && it.variantCount > 1 }
        val view = page.viewport(s.frame)
        val at = { w: Float, h: Float ->
            val k = minOf(w / view.w, h / view.h).toFloat()
            Offset(((p.x + p.w / 2 - view.x) * k).toFloat(), ((p.y + p.h / 2 - view.y) * k).toFloat())
        }
        return at to p.key!!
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
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).performScrollTo().performClick()
        onNodeWithTag(UiTags.COPY).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { platform.sent.isNotEmpty() && !vm.state.value.exporting }
        val copied = platform.sent.single()
        assertEquals(FakePlatform.Kind.COPIED_TEXT, copied.kind)
        assertEquals("mi olin e sina.", copied.text)
        assertEquals("Copied", vm.state.value.status)
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun a4PaperReflowsThePageAndIsRemembered() = runComposeUiTest {
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.FRAME_FULL)
        onNodeWithTag(UiTags.FRAME_FULL).performScrollTo().performClick() // the whole sheet, so its shape shows the paper
        awaitTag(UiTags.PAPER_A4)
        val letter = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().size
        onNodeWithTag(UiTags.PAPER_A4).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) {
            val a4 = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().size
            a4.height.toFloat() / a4.width > letter.height.toFloat() / letter.width // A4 is a taller, narrower sheet
        }
        assertEquals(PaperSize.A4, vm.state.value.paper)
        assertEquals("A4", platform.settings["ssPaper"])
        assertEquals(PaperSize.A4, TranslatorViewModel(platform).state.value.paper) // remembered on the next launch
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun landscapeTurnsThePageAndKeepsThePaper() = runComposeUiTest {
        val vm = launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.FRAME_FULL)
        onNodeWithTag(UiTags.FRAME_FULL).performScrollTo().performClick()
        awaitTag(UiTags.PAPER_A4)
        onNodeWithTag(UiTags.PAPER_A4).performScrollTo().performClick()
        onNodeWithTag(UiTags.LANDSCAPE).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) {
            val page = onNodeWithTag(UiTags.ssPage(0)).fetchSemanticsNode().size
            page.width > page.height // the sheet is wider than tall
        }
        assertEquals(PaperSize.A4_LANDSCAPE, vm.state.value.paper)
        onNodeWithTag(UiTags.PAPER_LETTER).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.paper == PaperSize.LETTER_LANDSCAPE } // switching paper keeps the orientation
        assertEquals("LETTER_LANDSCAPE", platform.settings["ssPaper"])
        assertEquals(PaperSize.LETTER_LANDSCAPE, TranslatorViewModel(platform).state.value.paper)
        onNodeWithTag(UiTags.PORTRAIT).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.paper == PaperSize.LETTER }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun paperAndOrientationShowOnlyForFullPage() = runComposeUiTest {
        launch()
        type("I love you.")
        awaitOutput("mi olin e sina.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.FRAME_FIT)
        onNodeWithTag(UiTags.FRAME_FIT).performScrollTo().performClick()
        waitForIdle()
        onNodeWithTag(UiTags.PAPER_LETTER).assertDoesNotExist()
        onNodeWithTag(UiTags.PAPER_A4).assertDoesNotExist()
        onNodeWithTag(UiTags.PORTRAIT).assertDoesNotExist()
        onNodeWithTag(UiTags.LANDSCAPE).assertDoesNotExist()
        onNodeWithTag(UiTags.FRAME_FULL).performScrollTo().performClick()
        awaitTag(UiTags.PAPER_A4)
        onNodeWithTag(UiTags.PAPER_LETTER).assertExists()
        onNodeWithTag(UiTags.PORTRAIT).assertExists()
        onNodeWithTag(UiTags.LANDSCAPE).assertExists()
        onNodeWithTag(UiTags.FRAME_FIT).performScrollTo().performClick()
        waitUntil(timeoutMillis = timeoutMs) {
            listOf(UiTags.PAPER_A4, UiTags.LANDSCAPE).all { onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isEmpty() }
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun exampleFillsTheInputAndClearEmptiesIt() = runComposeUiTest {
        val vm = launch()
        awaitTag(UiTags.example(0))
        onNodeWithTag(UiTags.example(0)).performClick()
        awaitOutput("mi olin e sina.")
        assertEquals("I love you.", vm.state.value.input)
        onNodeWithTag(UiTags.example(0)).assertDoesNotExist() // examples only show on the empty screen
        onNodeWithTag(UiTags.CLEAR).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.state.value.input.isEmpty() }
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
        waitUntil(timeoutMillis = timeoutMs) { onAllNodes(hasTestTag(UiTags.GLOSS)).fetchSemanticsNodes().isEmpty() }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun layoutPickerCancelKeepsThePickAndDefaultResetsIt() = runComposeUiTest {
        val vm = launch()
        type("jan Jame li olin e jan Anjela.")
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        fun openPicker() {
            onNodeWithTag(UiTags.ssPage(0)).performScrollTo().performTouchInput { click(center) }
            awaitTag(UiTags.LAYOUT_PICKER)
        }
        openPicker()
        onNodeWithTag(UiTags.layout(1)).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.ssChoices[0 to 0] == 1 }

        openPicker()
        onNodeWithTag(UiTags.LAYOUT_CANCEL).performClick()
        waitUntil(timeoutMillis = timeoutMs) { onAllNodes(hasTestTag(UiTags.LAYOUT_PICKER)).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, vm.ssChoices[0 to 0], "cancel changes nothing")

        // switching views and back keeps the pick: only editing the text resets it
        onNodeWithTag(UiTags.style(GlyphStyle.LATIN)).performScrollTo().performClick()
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        assertEquals(1, vm.ssChoices[0 to 0])

        openPicker()
        onNodeWithTag(UiTags.layout(0)).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.ssChoices.isEmpty() } // "Default" goes back to the engine's pick
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun longPressPreviewsALayoutCheckUsesItAndXGoesBack() = runComposeUiTest {
        val vm = launch()
        type("jan Jame li olin e jan Anjela.")
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.ssPage(0)).performScrollTo().performTouchInput { click(center) }
        awaitTag(UiTags.LAYOUT_PICKER)

        // X closes the preview only: back to the grid, nothing picked
        onNodeWithTag(UiTags.layout(1)).performTouchInput { longClick() }
        awaitTag(UiTags.LAYOUT_PREVIEW)
        onNodeWithTag(UiTags.PREVIEW_CANCEL).performClick()
        waitUntil(timeoutMillis = timeoutMs) { onAllNodes(hasTestTag(UiTags.LAYOUT_PREVIEW)).fetchSemanticsNodes().isEmpty() }
        onNodeWithTag(UiTags.LAYOUT_PICKER).assertExists()
        assertTrue(vm.ssChoices.isEmpty())

        // the check uses the layout and closes both dialogs
        onNodeWithTag(UiTags.layout(1)).performTouchInput { longClick() }
        awaitTag(UiTags.LAYOUT_PREVIEW)
        onNodeWithTag(UiTags.PREVIEW_OK).performClick()
        waitUntil(timeoutMillis = timeoutMs) { vm.ssChoices[0 to 0] == 1 }
        waitUntil(timeoutMillis = timeoutMs) {
            listOf(UiTags.LAYOUT_PREVIEW, UiTags.LAYOUT_PICKER).all { onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isEmpty() }
        }
        waitForIdle() // let any running animation or layout finish before the test ends
    }

    @Test
    fun restingTheMouseOnALayoutOpensItsPreview() = runComposeUiTest {
        launch()
        type("jan Jame li olin e jan Anjela.")
        awaitOutput("Jame loves Anjela.")
        onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).performScrollTo().performClick()
        awaitTag(UiTags.ssPage(0))
        onNodeWithTag(UiTags.ssPage(0)).performScrollTo().performTouchInput { click(center) }
        awaitTag(UiTags.LAYOUT_PICKER)
        onNodeWithTag(UiTags.layout(1)).performMouseInput { moveTo(center) }
        awaitTag(UiTags.LAYOUT_PREVIEW)
        onNodeWithTag(UiTags.PREVIEW_CANCEL).performClick()
        waitUntil(timeoutMillis = timeoutMs) { onAllNodes(hasTestTag(UiTags.LAYOUT_PREVIEW)).fetchSemanticsNodes().isEmpty() }
        // with the mouse still resting there, the preview doesn't pop straight back up
        mainClock.advanceTimeBy(1_500)
        onNodeWithTag(UiTags.LAYOUT_PREVIEW).assertDoesNotExist()
        waitForIdle() // let any running animation or layout finish before the test ends
    }
}
