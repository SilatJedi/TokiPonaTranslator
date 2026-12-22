package com.madsonnoir.tokipona.witness

import com.madsonnoir.tokipona.glyphs.PALETTE
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.madsonnoir.tokipona.App
import com.madsonnoir.tokipona.TranslatorViewModel
import com.madsonnoir.tokipona.loadSetting
import com.madsonnoir.tokipona.saveSetting
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Witness Tests: the real app, driven automatically at human speed while you watch and judge.
 * For what an assertion can't see: smoothness, flicker, freezes, how a redraw looks.
 *
 *   ./gradlew :composeApp:witness               cases you haven't passed yet (new or failed)
 *   ./gradlew :composeApp:witness -Pall=true    every case
 *   ./gradlew :composeApp:witness -Pcase=typing one case (by id)
 *
 * Passed cases are recorded in composeApp/witness-ledger.txt (kept in git). When a case or the work it
 * checks changes, bump its [WitnessCase.version] and it comes up again. Reports go to build/witness/.
 */
fun main(args: Array<String>) {
    val only = args.getOrNull(0)?.takeIf { it.isNotBlank() }
    val all = args.getOrNull(1) == "true"
    val ledger = Ledger(File(System.getProperty("witness.ledger") ?: "witness-ledger.txt"))
    val cases = when {
        only != null -> WITNESS_CASES.filter { it.id == only }
        all -> WITNESS_CASES
        else -> WITNESS_CASES.filter { !ledger.hasPassed(it) }
    }
    if (only != null) require(cases.isNotEmpty()) { "No witness case '$only'. Ids: ${WITNESS_CASES.joinToString { it.id }}" }
    if (cases.isEmpty()) {
        println("Every witness case has passed; nothing new to watch. Use -Pall=true to run them all again.")
        return
    }
    val skipped = WITNESS_CASES.size - cases.size
    println("Witness: running ${cases.size} case(s)" + if (skipped > 0) ", skipping $skipped already passed" else "")
    // cases change settings for real (frame, captions); put the developer's own back afterward
    val saved = SETTING_KEYS.associateWith { loadSetting(it) }
    Runtime.getRuntime().addShutdownHook(Thread { saved.forEach { (key, value) -> saveSetting(key, value ?: "") } })
    SETTING_KEYS.forEach { saveSetting(it, "") }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Witness Tests: Toki Pona Translator",
            state = rememberWindowState(width = 1100.dp, height = 900.dp),
        ) { WitnessHarness(cases, ledger, skipped, onDone = ::exitApplication) }
    }
}

/**
 * Which cases have passed, and at which version: one `id=version` line each. A case runs again when it
 * isn't listed, or is listed at an older version than the code's.
 */
private class Ledger(private val file: File) {
    /** Case id -> the version it last passed at. */
    private val passed = LinkedHashMap<String, Int>().apply {
        if (file.exists()) file.readLines().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
            .forEach { put(it.substringBefore('=').trim(), it.substringAfter('=').trim().toIntOrNull() ?: 0) }
    }

    /** Whether [case] has passed at its current version. */
    fun hasPassed(case: WitnessCase) = passed[case.id] == case.version

    /** A pass records the case at its current version; a fail clears it so it runs next time. */
    fun record(case: WitnessCase, pass: Boolean) {
        if (pass) passed[case.id] = case.version else passed.remove(case.id)
        file.parentFile?.mkdirs()
        file.writeText(
            "# Witness Tests that have passed, as id=version. Delete a line (or bump the case's version)\n" +
                "# to watch it again. Updated automatically by ./gradlew :composeApp:witness\n" +
                passed.entries.joinToString("") { "${it.key}=${it.value}\n" },
        )
    }
}

/** The settings the harness resets before each case. */
private val SETTING_KEYS = listOf("ssFrame", "ssPaper", "ssColumnScale", "ssStrokeScale", "ssCapsules", "capLatin", "capPona", "capEnglish", "ssColorSet", "colorSets", "colorCustom")

// ------------------------------------------------------------------ cases

/** One thing to watch: a script that drives the app, and what a pass looks like. */
class WitnessCase(
    /** Stable id used in the ledger. */
    val id: String,
    /** Short name shown while it runs. */
    val title: String,
    /** What to watch for to judge a pass. */
    val watchFor: List<String>,
    /** Bump when the case or the behavior it checks changes, so a past pass no longer counts. */
    val version: Int = 1,
    /** Drives the app. */
    val script: suspend WitnessScope.() -> Unit,
)

/** What a script can do: drive the ViewModel like a user would, and narrate. */
class WitnessScope(val viewModel: TranslatorViewModel, private val narrate: (String) -> Unit) {
    /** Shows [step] as the current narration. */
    fun say(step: String) = narrate(step)
    /** Waits [milliseconds] so the watcher can see. */
    suspend fun pause(milliseconds: Long) = delay(milliseconds)

    /** Types one character at a time, [charactersPerSecond] characters per second, like a person on a keyboard. */
    suspend fun type(text: String, charactersPerSecond: Int = 14, append: Boolean = false) {
        var current = if (append) viewModel.state.value.input else ""
        if (!append) viewModel.onInputChange("")
        for (character in text) {
            current += character
            viewModel.onInputChange(current)
            delay(1000L / charactersPerSecond)
        }
    }

    /** Pastes all at once. */
    fun paste(text: String) = viewModel.onInputChange(text)

    /** Waits until [condition] holds, or [timeoutMillis] passes. */
    suspend fun waitFor(timeoutMillis: Long = 10_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMillis
        while (!condition() && System.currentTimeMillis() < end) delay(50)
    }

    /** Waits until a translation is shown. */
    suspend fun waitForTranslation() = waitFor { viewModel.state.value.result != null }
}

/** A few paragraphs of toki pona for the long-text cases. */
private val LONG_TOKI_PONA = listOf(
    "jan Jame li olin e jan Anjela. mi wile moku e mulapisu. o pana e tenpo lili mi mute luka luka.",
    "sina moku kepeken ilo lon tomo. soweli lili li lape lon tomo mi. mi tawa tomo mani.",
    "tenpo pini la mi moku e kili lon tomo. jan pona mi li pona mute. kon sina li ike.",
    "jan pi kama sona li lukin e sitelen tawa. mi pilin pona tan sina. tenpo suno kama la mi kama.",
).joinToString("\n")

/** A few paragraphs of English for the long-text cases. */
private const val LONG_ENGLISH =
    "My love, I made you a new app. It turns English into toki pona and draws it as pictures. " +
        "We can send little glyph messages to each other. Tonight I will cook dinner for you. " +
        "Next week we will go to the mountain. I miss you when you are at work. You look beautiful today."

/** Every Witness case, in run order. */
val WITNESS_CASES: List<WitnessCase> = listOf(
    WitnessCase(
        "copyOnly", "Desktop offers Copy only",
        listOf(
            "There's no Send button on desktop: Copy fills the row, as the main (filled) button.",
            "Copy puts the picture on the clipboard; paste it into a chat or document to check.",
            "The note under it says glyphs are copied as a picture.",
        ),
    ) {
        type("I love you.", charactersPerSecond = 30); waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1500)
        say("Press Copy, then paste somewhere"); pause(10000)
    },
    WitnessCase(
        "writingLabels", "Writing control in a narrow window",
        listOf(
            "Narrow: the buttons read Latin, Pona and Sitelen; wide: Latin, Sitelen Pona, Sitelen Sitelen.",
            "Every segmented button is capitalized (Fit to Message, Full Page, Letter, A4, Portrait, Landscape).",
            "Nothing reads 'sitelen…' cut off; the buttons still switch the writing.",
            "Widening the window brings the names back.",
        ),
        version = 3,
    ) {
        type("I love you.", charactersPerSecond = 30); waitForTranslation()
        say("Make the window narrow (like a phone)"); pause(6000)
        say("Tap sitelen pona, then sitelen sitelen"); pause(6000)
        say("Widen the window again"); pause(5000)
    },
    WitnessCase(
        "lineThickness", "Line thickness setting",
        listOf(
            "Line thickness starts at 100%; Thin goes to 50%, Thick to 150%, in 10% steps, every step visible.",
            "The pages, the layout picker's thumbnails and preview, and the full-screen viewer all follow it.",
            "Copied (or sent) pictures use the same thickness; 'Default' goes back to 100%.",
        ),
    ) {
        type("I love you. You are my good friend.", charactersPerSecond = 30); waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1500)
        say("Thin lines (50%)"); viewModel.onStrokeScaleChange(0.5f); pause(2000)
        say("Thick lines (150%)"); viewModel.onStrokeScaleChange(1.5f); pause(2000)
        say("Open the layout picker and the full-screen viewer: same thickness"); pause(10000)
        say("Try the slider, then Default"); pause(8000)
        viewModel.onStrokeScaleChange(1f)
    },
    WitnessCase(
        "columnWidth", "Column width setting",
        listOf(
            "Portrait pages look as before: four columns at the original width (100%).",
            "Landscape fits more columns of about that width instead of stretching four.",
            "Full page: the margins look the same (0.5 in) on all four sides, on Letter and A4, portrait and landscape, at any width.",
            "The Column width slider makes columns thinner (more of them) or wider (fewer), in 10% steps.",
            "'Default' puts it back to 100%; the setting is remembered.",
        ),
        version = 2,
    ) {
        paste(LONG_TOKI_PONA); waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }
        viewModel.onFrameChange(SsFrame.FULL_PAGE); viewModel.onPaperChange(PaperSize.LETTER); pause(2000)
        say("Letter landscape: same column width, more columns"); viewModel.onPaperChange(PaperSize.LETTER_LANDSCAPE); pause(2500)
        say("Thinner columns (70%)"); viewModel.onColumnScaleChange(0.7f); pause(2000)
        say("Wider columns (140%)"); viewModel.onColumnScaleChange(1.4f); pause(2000)
        say("A4 landscape, then A4 portrait: same margins"); viewModel.onPaperChange(PaperSize.A4_LANDSCAPE); pause(2000)
        viewModel.onPaperChange(PaperSize.A4); pause(2000)
        say("Now try the slider yourself, then 'Default'"); pause(8000)
        viewModel.onColumnScaleChange(1f); viewModel.onPaperChange(PaperSize.LETTER); viewModel.onFrameChange(SsFrame.FIT); pause(1000)
    },
    WitnessCase(
        "pictureMode", "Picture mode and the full-screen viewer",
        listOf(
            "Narrow window, sitelen sitelen: nothing scrolls; the picture fills the space above Copy, whole.",
            "The text box is one line until clicked, then grows while typing.",
            "The translation is one line; tapping it unfolds the whole card, and the arrow folds it back.",
            "'Page settings' opens the frame, paper, caption and Latin options; the picture shrinks to make room.",
            "The full-screen button shows the page fitted to the window; + / - zoom, drag pans when zoomed; arrows change page.",
            "Tapping a sentence in the viewer (not zoomed) opens the layout picker over it.",
        ),
    ) {
        say("Make the window narrow, like a phone"); pause(5000)
        type("I love you. You are my good friend.", charactersPerSecond = 30)
        waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1500)
        say("Click the text box, unfold the translation, open Page settings"); pause(10000)
        say("Open full screen (top right of the picture); zoom, pan, page, tap a sentence"); pause(15000)
        say("A long text in full screen"); paste(LONG_TOKI_PONA); waitForTranslation(); pause(8000)
    },
    WitnessCase(
        "wideLayout", "Wide layout for tablets and big landscape windows",
        listOf(
            "With the window large and landscape: text box across the top, tools on the left, translation and pictures on the right.",
            "Writing, page settings, Copy and Include Latin are all in the left panel, each shown once.",
            "Each panel scrolls on its own; the pictures use the remaining width.",
            "Making the window narrow, small or tall switches to the single column; widening switches back, keeping everything.",
            "The whole picture is always visible without scrolling, in Fit and Full page, at any window size.",
            "A long text shows one page at a time with arrow buttons and 'Page n of m'.",
        ),
        version = 2,
    ) {
        say("Make the window large and landscape (e.g. maximize it)"); pause(5000)
        type("I love you. You are my good friend.", charactersPerSecond = 30)
        waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1500)
        say("Full page from the tools panel: the whole sheet fits"); viewModel.onFrameChange(SsFrame.FULL_PAGE); pause(2500)
        say("A long text: page through it with the arrows")
        paste(LONG_TOKI_PONA + "\n" + LONG_TOKI_PONA); waitForTranslation(); pause(8000)
        say("Now resize: narrow, then tall, then wide again"); pause(12000)
        viewModel.onFrameChange(SsFrame.FIT); pause(1000)
    },
    WitnessCase(
        "layoutPicker", "Choosing a sentence's layout from a grid",
        listOf(
            "Tapping a sentence opens 'Choose a layout' with the sentence text and a grid of thumbnails.",
            "The current layout has a check and a colored border; 'Default' is first.",
            "Thumbnails fill in as they scroll into view; the grid scrolls smoothly.",
            "Tapping a thumbnail closes the dialog and the page shows that layout; Cancel changes nothing.",
            "Picks survive switching views; editing the text resets them.",
            "Every thumbnail fits inside its box, centered, nothing cut off or spilling out.",
            "Resting the mouse on a thumbnail opens a large preview after a moment; red X goes back, green check uses it.",
            "After X, the preview doesn't reopen until the mouse leaves and comes back.",
        ),
        version = 2,
    ) {
        type("jan Jame li olin e jan Anjela. mi wile moku e kili.", charactersPerSecond = 30)
        waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1000)
        say("Tap a sentence, scroll the grid, and pick a layout"); pause(8000)
        say("Open it again; rest the mouse on a layout, try X, then the check"); pause(12000)
        say("Tap it again: your pick is checked. Press Cancel"); pause(6000)
        say("Switching views keeps the pick"); viewModel.onGlyphStyleChange(GlyphStyle.LATIN); pause(1200)
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN); pause(2000)
        say("Editing the text resets it"); type(" sina pona.", charactersPerSecond = 14, append = true); pause(2500)
    },
    WitnessCase(
        "redesign", "Modern layout: language bar, input card, result card, writing card, actions",
        listOf(
            "Empty screen shows 'Try one' example chips; tapping one fills the box and translates.",
            "The language bar has a round swap button between the two languages.",
            "The clear (X) button empties the box and the examples come back.",
            "The translation sits in a tinted card; 'Show word by word' unfolds the gloss smoothly.",
            "Latin / sitelen pona / sitelen sitelen is a segmented control; page settings are labeled groups.",
            "Copy fills the button row (desktop has no share sheet, so no Send); the status shows with a check mark. Works in light and dark themes.",
        ),
    ) {
        say("Empty screen with examples"); pause(2000)
        say("Tap an example"); viewModel.onInputChange("I love you."); waitForTranslation(); pause(2000)
        say("Clear"); viewModel.onInputChange(""); pause(1500)
        say("Type toki pona"); type("sina pona mute. mi olin e sina."); waitForTranslation(); pause(1500)
        say("Open 'Show word by word' yourself, then close it"); pause(4000)
        say("sitelen pona"); viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_PONA); pause(1500)
        say("sitelen sitelen"); viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1500)
        say("Full page shows paper settings"); viewModel.onFrameChange(SsFrame.FULL_PAGE); pause(2000)
        say("Back to fit"); viewModel.onFrameChange(SsFrame.FIT); pause(1500)
        say("Copy"); viewModel.requestExport(copy = true); pause(2000)
    },
    WitnessCase(
        "typing", "Typing stays smooth",
        listOf(
            "Every typed letter appears right away; the text box never lags behind.",
            "The translation updates only in pauses between bursts, not on every letter.",
            "The animated bar on the left never stutters or stops.",
        ),
    ) {
        say("Typing a long paragraph at a fast, steady speed…")
        type(LONG_ENGLISH, charactersPerSecond = 22)
        say("Done typing. The translation should settle within a moment.")
        pause(2000)
    },
    WitnessCase(
        "debounce", "Translation waits for a pause",
        listOf(
            "While a word is being typed, the translation doesn't change.",
            "About 150 ms after each pause, the translation catches up.",
        ),
    ) {
        for (chunk in listOf("I love you", " and our cat", ". We eat fish", " tonight.")) {
            say("Typing \"${chunk.trim()}\"… then pausing")
            type(chunk, charactersPerSecond = 10, append = true)
            pause(1500)
        }
    },
    WitnessCase(
        "swap", "Swap round trip",
        listOf(
            "After swapping, the toki pona moves into the text box and English appears below.",
            "Swapping back returns to English → toki pona without odd intermediate states.",
        ),
    ) {
        say("Typing an English sentence")
        type("I will see you this week.")
        waitForTranslation(); pause(1200)
        say("Swapping direction")
        viewModel.onSwapDirection(); pause(2000)
        say("Swapping back")
        viewModel.onSwapDirection(); pause(2000)
    },
    WitnessCase(
        "detect", "Language auto-detect and glyph paste",
        listOf(
            "Typing toki pona on the English side shows \"Looks like toki pona…\" and translates to English.",
            "Pasting sitelen pona glyphs shows \"Glyph message detected, read as: mi olin e sina\".",
        ),
    ) {
        say("Typing toki pona while the toggle says English")
        type("soweli mi li pona", charactersPerSecond = 12)
        pause(2000)
        say("Pasting a sitelen pona glyph message")
        paste("\uDB86\uDD34 \uDB86\uDD45 \uDB86\uDD09 \uDB86\uDD5E")
        pause(2500)
    },
    WitnessCase(
        "layouts", "sitelen sitelen: cycling layouts",
        listOf(
            "Each layout change redraws only the sentence, without flicker or a blank frame.",
            "The page reflows smoothly; other sentences don't jump around unexpectedly.",
            "Editing the text resets every sentence to its default layout.",
        ),
    ) {
        say("Typing two sentences")
        type("jan Jame li olin e jan Anjela. mi wile moku e mulapisu.", charactersPerSecond = 30)
        waitForTranslation()
        say("Switching to sitelen sitelen")
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1200)
        val count = viewModel.state.value.sitelenSitelenDocument?.variantCount(0 to 0) ?: 1
        for (variant in 1 until minOf(count, 6)) {
            say("First sentence: layout ${variant + 1} of $count")
            viewModel.sitelenSitelenChoices[0 to 0] = variant
            pause(900)
        }
        say("Editing the text: layouts should reset")
        type(" sina pona.", charactersPerSecond = 14, append = true)
        pause(2000)
    },
    WitnessCase(
        "options", "Frame, paper, orientation and caption toggles",
        listOf(
            "Fit to message crops tightly; Full page shows the whole sheet. Letter / A4 and Portrait / Landscape chips appear only with Full page.",
            "A4 makes the full page slightly taller and narrower than Letter; the drawings re-flow to fit.",
            "Landscape turns the sheet sideways (wider than tall) for both Letter and A4; Portrait turns it back.",
            "Captions appear and disappear under each sentence, centered, without overlapping the drawing.",
            "English captions show the original English you typed.",
            "When one English sentence became several toki pona sentences, its English shows under the last of them.",
        ),
        version = 6,
    ) {
        type("I love you. You smell bad.", charactersPerSecond = 30)
        waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1000)
        say("Full Page"); viewModel.onFrameChange(SsFrame.FULL_PAGE); pause(1500)
        say("A4 paper"); viewModel.onPaperChange(PaperSize.A4); pause(1500)
        say("A4 landscape"); viewModel.onPaperChange(PaperSize.A4_LANDSCAPE); pause(1500)
        say("Letter landscape"); viewModel.onPaperChange(PaperSize.LETTER_LANDSCAPE); pause(1500)
        say("Letter portrait"); viewModel.onPaperChange(PaperSize.LETTER); pause(1500)
        say("Fit to Message"); viewModel.onFrameChange(SsFrame.FIT); pause(1500)
        say("Latin captions"); viewModel.onCaptionsChange(latin = true, pona = false, english = false); pause(1500)
        say("+ sitelen pona captions"); viewModel.onCaptionsChange(latin = true, pona = true, english = false); pause(1500)
        say("+ English captions"); viewModel.onCaptionsChange(latin = true, pona = true, english = true); pause(2000)
        say("Captions off"); viewModel.onCaptionsChange(latin = false, pona = false, english = false); pause(1200)
    },
    WitnessCase(
        "export", "Sending a long text stays responsive",
        listOf(
            "Pressing Copy shows \"Preparing…\" and grays out both buttons.",
            "The animated bar keeps moving the whole time: the window never freezes.",
            "A final status appears (copied, or a reported failure) and the buttons come back.",
        ),
    ) {
        say("Pasting a long text")
        paste(LONG_ENGLISH)
        waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1000)
        say("Pressing Copy (the picture is built in the background)")
        viewModel.requestExport(copy = true)
        waitFor(30_000) { !viewModel.state.value.exporting }
        say("Export finished: ${viewModel.state.value.status}")
        pause(2000)
    },
    WitnessCase(
        "longtap", "Tapping layouts on a long text",
        listOf(
            "Every layout change appears the instant it happens, even late in a long text.",
            "Only the changed sentence redraws; the rest of the page holds still.",
            "The animated bar never stutters, and Copy afterward finishes quickly.",
        ),
    ) {
        say("Pasting a long text")
        paste(LONG_TOKI_PONA)
        waitForTranslation()
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null }; pause(1200)
        val document = viewModel.state.value.sitelenSitelenDocument
        val keys = document?.sentences?.flatten()?.filter { it.count > 1 }?.map { it.key }.orEmpty()
        for (key in listOfNotNull(keys.firstOrNull(), keys.getOrNull(keys.size / 2), keys.lastOrNull()).distinct()) {
            val count = document?.variantCount(key) ?: 1
            for (variant in 1 until minOf(count, 5)) {
                say("Sentence ${key.second + 1} of line ${key.first + 1}: layout ${variant + 1} of $count")
                viewModel.sitelenSitelenChoices[key] = variant
                pause(500)
            }
        }
        say("Pressing Copy: drawings are reused, so this should be quick")
        viewModel.requestExport(copy = true)
        waitFor(30_000) { !viewModel.state.value.exporting }
        say("Export finished: ${viewModel.state.value.status}")
        pause(1500)
    },
    WitnessCase(
        "gallery", "Rendering gallery",
        listOf(
            "Names sit in cartouches, filled to the border with even padding.",
            "Words with no glyph are spelled in a capsule (a rounded box); with it turned off, in a cloud with a 20% heavier outline.",
            "Containers that touch meet cleanly, with no double gaps.",
        ),
        version = 2,
    ) {
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        for (sentence in listOf(
            "jan Jame li olin e jan Anjela.",
            "mi wile moku e mulapisu.",
            "o pana e tenpo lili mi mute luka luka.",
            "sina moku kepeken ilo lon tomo.",
            "soweli lili li lape lon tomo mi.",
        )) {
            say(sentence)
            paste(sentence)
            waitFor { viewModel.state.value.sitelenSitelenDocument != null && viewModel.state.value.tokiPona == sentence }
            pause(2500)
        }
        paste("mi wile moku e mulapisu.")
        pause(1500)
        say("The capsule turned off: a cloud"); viewModel.onCapsulesChange(false); pause(2500)
        say("The capsule back on"); viewModel.onCapsulesChange(true); pause(2000)
    },
    WitnessCase(
        "colors", "Coloring sitelen sitelen with the paint bucket",
        listOf(
            "Each pour fills just the enclosed area it lands in, up to the lines, like a paint bucket.",
            "Areas inside one shape (sina's eyes and mouth, jan's face) fill separately.",
            "Color never leaks past a line, and no white shows between a color and its line.",
            "Lines and black parts stay black; untouched areas stay white.",
            "On the coloring screen, the large glyph and its thumbnail change the instant paint is poured.",
            "The li box and the capsule around a spelled-out word fill whole, with their outlines still black.",
            "A custom color from the picker joins the palette and paints like the others.",
            "Back on the translator, the page shows the colors; Black and white brings back the plain drawing.",
        ),
        version = 4,
    ) {
        val sentence = "jan pona li moku e kili. sina suwi. mi wile moku e mulapisu."
        say("Writing \"$sentence\" in sitelen sitelen")
        paste(sentence)
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { viewModel.state.value.sitelenSitelenDocument != null && viewModel.state.value.tokiPona == sentence }
        pause(1500)
        say("Making a color set and pouring paint into every area, one at a time")
        val id = viewModel.createColorSet("Witness colors")
        val bucket = viewModel.state.value.sitelenSitelenGlyphs?.bucket
        var next = 0
        for (glyph in listOf("tp-wg-jan", "tp-wg-pona", "tp-wg-moku", "tp-wg-kili", "tp-wg-sina", "tp-wg-suwi", "tp-c-li", "tp-c-e")) {
            // one pour per enclosed area: the first grid point found in each
            val poured = HashSet<Int>()
            for (row in 0 until 30) for (column in 0 until 30) {
                val x = (column + 0.5) / 30; val y = (row + 0.5) / 30
                val area = bucket?.areaAt(glyph, x, y) ?: continue
                if (!poured.add(area)) continue
                viewModel.pourColor(id, glyph, x, y, PALETTE[next++ % 16])
                pause(300)
            }
        }
        say("Filling the li box and the capsule")
        viewModel.pourColor(id, SsColorSet.LI_BOX, 0.5, 0.5, PALETTE[20])
        pause(800)
        viewModel.pourColor(id, SsColorSet.CLOUD, 0.5, 0.5, PALETTE[18])
        pause(800)
        say("A custom color (#2E7D8C) poured into the capsule")
        viewModel.addCustomColor(0xFF2E7D8C)
        viewModel.pourColor(id, SsColorSet.CLOUD, 0.5, 0.5, 0xFF2E7D8C)
        pause(1500)
        say("Opening the coloring screen (jan is shown): pouring pale colors into its areas")
        viewModel.onColorEditorOpen(true)
        pause(1500)
        val poured = HashSet<Int>()
        for (row in 0 until 30) for (column in 0 until 30) {
            val x = (column + 0.5) / 30; val y = (row + 0.5) / 30
            val area = bucket?.areaAt("tp-wg-jan", x, y) ?: continue
            if (!poured.add(area)) continue
            viewModel.pourColor(id, "tp-wg-jan", x, y, PALETTE[16 + area % 8])
            pause(700)
        }
        pause(1200)
        say("Back to the translator")
        viewModel.onColorEditorOpen(false)
        pause(2500)
        say("Black and white")
        viewModel.onColorSetSelect(null)
        pause(2000)
        say("Colors again, then the test set is deleted")
        viewModel.onColorSetSelect(id)
        pause(2000)
        viewModel.deleteColorSet(id)
        pause(1200)
    },
)

// ------------------------------------------------------------------ harness

/** Where a case stands in this run. */
private enum class Verdict { PENDING, PASS, FAIL, SKIPPED }

/** A case and how it went in this run. */
private class Result(val case: WitnessCase) {
    /** Pass, fail, skipped or not run yet. */
    var verdict by mutableStateOf(Verdict.PENDING)
    /** What the watcher wrote about it. */
    var notes by mutableStateOf("")
}

/** Runs [cases] one by one, showing each and asking for a verdict; [onDone] when all are judged. */
@Composable
private fun WitnessHarness(cases: List<WitnessCase>, ledger: Ledger, skipped: Int, onDone: () -> Unit) {
    val results = remember { mutableStateListOf(*cases.map { Result(it) }.toTypedArray()) }
    var index by remember { mutableIntStateOf(0) }
    var run by remember { mutableIntStateOf(0) }        // bump to replay the current case
    var step by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }   // each case waits for Start, so you can read the criteria first
    var finished by remember { mutableStateOf(false) }
    val current = results.getOrNull(index)

    val stamp = remember { LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")) }

    fun advance() {
        writeReport(results, stamp) // saved after every verdict, so closing early keeps what you've judged
        if (index + 1 < results.size) { index++; run++; started = false; finished = false } else onDone()
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Row(Modifier.fillMaxSize().background(Color(0xFF0E0C12))) {
            // ---- control panel
            Column(
                Modifier.width(340.dp).fillMaxHeight().padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Witness Tests", style = MaterialTheme.typography.titleLarge, color = Color.White)
                if (skipped > 0) {
                    Text(
                        "$skipped already-passed case(s) skipped. Run with -Pall=true to watch everything.",
                        style = MaterialTheme.typography.bodySmall, color = Color(0xFFB0A8C0),
                    )
                }
                // Heartbeat: an indeterminate bar animates every frame. If the UI thread blocks, it freezes.
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    "If this bar stutters or stops, the UI thread froze.",
                    style = MaterialTheme.typography.bodySmall, color = Color(0xFFB0A8C0),
                )
                HorizontalDivider()
                results.forEachIndexed { i, result ->
                    val mark = when (result.verdict) {
                        Verdict.PASS -> "✓"; Verdict.FAIL -> "✗"; Verdict.SKIPPED -> "–"
                        Verdict.PENDING -> if (i == index) "▶" else "·"
                    }
                    Text(
                        "$mark  ${result.case.title}",
                        color = if (i == index) Color.White else Color(0xFF9A93A8),
                        fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                HorizontalDivider()
                if (current != null) {
                    Text("Watch for", style = MaterialTheme.typography.titleSmall, color = Color(0xFFE8B4FF))
                    current.case.watchFor.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = Color.White) }
                    Text(
                        when {
                            !started -> "Read the criteria above, then press Start."
                            running -> "Now: $step"
                            else -> "Finished. Your verdict?"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB4E1FF),
                    )
                    if (!started) {
                        Button(onClick = { started = true }, modifier = Modifier.fillMaxWidth()) { Text("Start") }
                    }
                    OutlinedTextField(
                        value = current.notes, onValueChange = { current.notes = it },
                        label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = finished, onClick = { current.verdict = Verdict.PASS; ledger.record(current.case, true); advance() }) { Text("Pass") }
                        Button(enabled = finished, onClick = { current.verdict = Verdict.FAIL; ledger.record(current.case, false); advance() }) { Text("Fail") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(enabled = started && !running, onClick = { run++; finished = false }) { Text("Replay") }
                        OutlinedButton(onClick = { current.verdict = Verdict.SKIPPED; advance() }) { Text("Skip") }
                    }
                }
            }
            // ---- the app under test: a fresh ViewModel for every run, so cases don't leak into each other
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (current != null) key(index, run) {
                    val viewModel = remember { TranslatorViewModel() }
                    App(viewModel)
                    LaunchedEffect(started) {
                        if (!started) return@LaunchedEffect
                        running = true
                        delay(600) // let the window settle and the glyphs load before acting
                        WitnessScope(viewModel) { step = it }.apply { current.case.script(this) }
                        running = false
                        finished = true
                    }
                }
            }
        }
    }
}

/**
 * Writes this run's results to build/witness/witness-<stamp>.md (one file per run, so past runs are kept)
 * and copies it to build/witness-report.md (always the latest run).
 */
private fun writeReport(results: List<Result>, stamp: String) {
    val latest = File(System.getProperty("witness.report") ?: "build/witness-report.md")
    val runFile = File(latest.parentFile, "witness/witness-$stamp.md")
    runFile.parentFile?.mkdirs()
    val judged = results.count { it.verdict != Verdict.PENDING }
    val text = buildString {
        appendLine("# Witness Tests, ${stamp.replace('_', ' ')}")
        appendLine()
        appendLine("$judged of ${results.size} cases judged.")
        appendLine()
        appendLine("| Case | Verdict | Notes |")
        appendLine("|---|---|---|")
        for (result in results) appendLine("| ${result.case.title} | ${result.verdict.name.lowercase()} | ${result.notes.replace("|", "\\|").replace("\n", " ")} |")
    }
    runFile.writeText(text)
    latest.writeText(text)
    println("Witness report: ${runFile.absolutePath}")
}
