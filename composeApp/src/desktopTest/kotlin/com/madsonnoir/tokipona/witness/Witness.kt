package com.madsonnoir.tokipona.witness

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
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Witness Tests: the real app, driven automatically at human speed while you watch and judge.
 * For what an assertion can't see: smoothness, flicker, freezes, how a redraw looks.
 *
 *   ./gradlew :composeApp:witness              all cases
 *   ./gradlew :composeApp:witness -Pcase=typing one case (by id)
 *
 * Results go to composeApp/build/witness-report.md.
 */
fun main(args: Array<String>) {
    val only = args.firstOrNull()?.takeIf { it.isNotBlank() }
    val cases = WITNESS_CASES.filter { only == null || it.id == only }
    require(cases.isNotEmpty()) { "No witness case '$only'. Ids: ${WITNESS_CASES.joinToString { it.id }}" }
    // cases change settings for real (frame, captions); put the developer's own back afterwards
    val saved = SETTING_KEYS.associateWith { loadSetting(it) }
    Runtime.getRuntime().addShutdownHook(Thread { saved.forEach { (k, v) -> saveSetting(k, v ?: "") } })
    SETTING_KEYS.forEach { saveSetting(it, "") }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Witness Tests: toki pona translator",
            state = rememberWindowState(width = 1100.dp, height = 900.dp),
        ) { WitnessHarness(cases, onDone = ::exitApplication) }
    }
}

private val SETTING_KEYS = listOf("ssFrame", "capLatin", "capPona", "capEnglish")

// ------------------------------------------------------------------ cases

/** One thing to watch: a script that drives the app, and what a pass looks like. */
class WitnessCase(
    val id: String,
    val title: String,
    val watchFor: List<String>,
    val script: suspend WitnessScope.() -> Unit,
)

/** What a script can do: drive the ViewModel like a user would, and narrate. */
class WitnessScope(val vm: TranslatorViewModel, private val narrate: (String) -> Unit) {
    fun say(step: String) = narrate(step)
    suspend fun pause(ms: Long) = delay(ms)

    /** Types one character at a time, [cps] characters per second, like a person on a keyboard. */
    suspend fun type(text: String, cps: Int = 14, append: Boolean = false) {
        var current = if (append) vm.state.value.input else ""
        if (!append) vm.onInputChange("")
        for (c in text) {
            current += c
            vm.onInputChange(current)
            delay(1000L / cps)
        }
    }

    /** Pastes all at once. */
    fun paste(text: String) = vm.onInputChange(text)

    suspend fun waitFor(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < end) delay(50)
    }

    suspend fun waitForTranslation() = waitFor { vm.state.value.result != null }
}

private const val LONG_ENGLISH =
    "My love, I made you a new app. It turns English into toki pona and draws it as pictures. " +
        "We can send little glyph messages to each other. Tonight I will cook dinner for you. " +
        "Next week we will go to the mountain. I miss you when you are at work. You look beautiful today."

val WITNESS_CASES: List<WitnessCase> = listOf(
    WitnessCase(
        "typing", "Typing stays smooth",
        listOf(
            "Every typed letter appears right away; the text box never lags behind.",
            "The translation updates only in pauses between bursts, not on every letter.",
            "The animated bar on the left never stutters or stops.",
        ),
    ) {
        say("Typing a long paragraph at a fast, steady speed…")
        type(LONG_ENGLISH, cps = 22)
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
            type(chunk, cps = 10, append = true)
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
        vm.onSwapDirection(); pause(2000)
        say("Swapping back")
        vm.onSwapDirection(); pause(2000)
    },
    WitnessCase(
        "detect", "Language auto-detect and glyph paste",
        listOf(
            "Typing toki pona on the English side shows \"Looks like toki pona…\" and translates to English.",
            "Pasting sitelen pona glyphs shows \"Glyph message detected, read as: mi olin e sina\".",
        ),
    ) {
        say("Typing toki pona while the toggle says English")
        type("soweli mi li pona", cps = 12)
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
        type("jan Jame li olin e jan Anjela. mi wile moku e mulapisu.", cps = 30)
        waitForTranslation()
        say("Switching to sitelen sitelen")
        vm.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { vm.state.value.ssDoc != null }; pause(1200)
        val count = vm.state.value.ssDoc?.variantCount(0 to 0) ?: 1
        for (v in 1 until minOf(count, 6)) {
            say("First sentence: layout ${v + 1} of $count")
            vm.ssChoices[0 to 0] = v
            pause(900)
        }
        say("Editing the text: layouts should reset")
        type(" sina pona.", cps = 14, append = true)
        pause(2000)
    },
    WitnessCase(
        "options", "Frame and caption toggles",
        listOf(
            "Fit to message crops tightly; Full page shows the whole Letter sheet.",
            "Captions appear and disappear under each sentence, centered, without overlapping the drawing.",
            "English captions show the original English you typed.",
        ),
    ) {
        type("I love you. You smell bad.", cps = 30)
        waitForTranslation()
        vm.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { vm.state.value.ssDoc != null }; pause(1000)
        say("Full page"); vm.onFrameChange(SsFrame.FULL_PAGE); pause(1500)
        say("Fit to message"); vm.onFrameChange(SsFrame.FIT); pause(1500)
        say("Latin captions"); vm.onCaptionsChange(latin = true, pona = false, english = false); pause(1500)
        say("+ sitelen pona captions"); vm.onCaptionsChange(latin = true, pona = true, english = false); pause(1500)
        say("+ English captions"); vm.onCaptionsChange(latin = true, pona = true, english = true); pause(2000)
        say("Captions off"); vm.onCaptionsChange(latin = false, pona = false, english = false); pause(1200)
    },
    WitnessCase(
        "export", "Sending a long text stays responsive",
        listOf(
            "Pressing Copy shows \"Preparing…\" and greys out both buttons.",
            "The animated bar keeps moving the whole time: the window never freezes.",
            "A final status appears (copied, or a reported failure) and the buttons come back.",
        ),
    ) {
        say("Pasting a long text")
        paste(LONG_ENGLISH)
        waitForTranslation()
        vm.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        waitFor { vm.state.value.ssDoc != null }; pause(1000)
        say("Pressing Copy (the picture is built in the background)")
        vm.requestExport(copy = true)
        waitFor(30_000) { !vm.state.value.exporting }
        say("Export finished: ${vm.state.value.status}")
        pause(2000)
    },
    WitnessCase(
        "gallery", "Rendering gallery",
        listOf(
            "Names sit in cartouches, filled to the border with even padding.",
            "Words with no glyph are spelled in a cloud with a 20% heavier outline.",
            "Containers that touch meet cleanly, with no double gaps.",
        ),
    ) {
        vm.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        for (s in listOf(
            "jan Jame li olin e jan Anjela.",
            "mi wile moku e mulapisu.",
            "o pana e tenpo lili mi mute luka luka.",
            "sina moku kepeken ilo lon tomo.",
            "soweli lili li lape lon tomo mi.",
        )) {
            say(s)
            paste(s)
            waitFor { vm.state.value.ssDoc != null && vm.state.value.tokiPona == s }
            pause(2500)
        }
    },
)

// ------------------------------------------------------------------ harness

private enum class Verdict { PENDING, PASS, FAIL, SKIPPED }

private class Result(val case: WitnessCase) {
    var verdict by mutableStateOf(Verdict.PENDING)
    var notes by mutableStateOf("")
}

@Composable
private fun WitnessHarness(cases: List<WitnessCase>, onDone: () -> Unit) {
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
                // Heartbeat: an indeterminate bar animates every frame. If the UI thread blocks, it freezes.
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    "If this bar stutters or stops, the UI thread froze.",
                    style = MaterialTheme.typography.bodySmall, color = Color(0xFFB0A8C0),
                )
                HorizontalDivider()
                results.forEachIndexed { i, r ->
                    val mark = when (r.verdict) {
                        Verdict.PASS -> "✓"; Verdict.FAIL -> "✗"; Verdict.SKIPPED -> "–"
                        Verdict.PENDING -> if (i == index) "▶" else "·"
                    }
                    Text(
                        "$mark  ${r.case.title}",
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
                        Button(enabled = finished, onClick = { current.verdict = Verdict.PASS; advance() }) { Text("Pass") }
                        Button(enabled = finished, onClick = { current.verdict = Verdict.FAIL; advance() }) { Text("Fail") }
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
                    val vm = remember { TranslatorViewModel() }
                    App(vm)
                    LaunchedEffect(started) {
                        if (!started) return@LaunchedEffect
                        running = true
                        delay(600) // let the window settle and the glyphs load before acting
                        WitnessScope(vm) { step = it }.apply { current.case.script(this) }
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
        for (r in results) appendLine("| ${r.case.title} | ${r.verdict.name.lowercase()} | ${r.notes.replace("|", "\\|").replace("\n", " ")} |")
    }
    runFile.writeText(text)
    latest.writeText(text)
    println("Witness report: ${runFile.absolutePath}")
}
