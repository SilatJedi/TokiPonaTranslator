package com.madsonnoir.tokipona

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.GlyphText
import com.madsonnoir.tokipona.glyphs.SitelenPonaImage
import com.madsonnoir.tokipona.glyphs.SitelenSitelen
import com.madsonnoir.tokipona.glyphs.SsCaptions
import com.madsonnoir.tokipona.glyphs.rememberSitelenPonaFont
import com.madsonnoir.tokipona.glyphs.ssLayout

/** The app's dark color scheme. */
private val Scheme = darkColorScheme(
    primary = Color(0xFFE8B4FF),
    secondary = Color(0xFFB4E1FF),
    background = Color(0xFF121016),
    surface = Color(0xFF1C1922),
)

/** The translator screen. All state and work live in [TranslatorViewModel]; this only draws it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: TranslatorViewModel = viewModel { TranslatorViewModel() }) {
    MaterialTheme(colorScheme = Scheme) {
        val s by vm.state.collectAsState()
        val font = rememberSitelenPonaFont()
        val textMeasurer = rememberTextMeasurer()
        val captions = remember(textMeasurer, font, s.captionLatin, s.captionPona, s.captionEnglish, s.result) {
            SsCaptions(textMeasurer, font, s.captionLatin, s.captionPona, s.captionEnglish, vm::englishCaption)
        }

        /** Captures everything the picture needs now, so it can be built on a background thread. */
        fun pictureBuilder(): () -> ByteArray? = pictureBuilder(s, vm.ssChoices.toMap(), font, textMeasurer, captions)
        // Send / Copy requests (from the buttons or an automated run) are answered with the current builder.
        val currentBuilder by rememberUpdatedState<() -> (() -> ByteArray?)>({ pictureBuilder() })
        LaunchedEffect(vm) {
            vm.exportRequests.collect { copy ->
                vm.export(copy, currentBuilder())
            }
        }

        Scaffold(topBar = { TopAppBar(title = { Text("toki pona translator") }) }) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // direction
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.effective.from, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = vm::onSwapDirection, modifier = Modifier.testTag(UiTags.SWAP)) { Icon(Icons.Default.SwapHoriz, contentDescription = "Swap direction") }
                    Text(s.effective.to, style = MaterialTheme.typography.titleMedium)
                }

                OutlinedTextField(
                    value = s.input,
                    onValueChange = vm::onInputChange,
                    modifier = Modifier.fillMaxWidth().testTag(UiTags.INPUT),
                    minLines = 3,
                    label = {
                        Text(if (s.effective == Direction.EN_TO_TP) "Type English" else "Type or paste toki pona (Latin or glyphs)")
                    },
                )
                if (s.autoSwitched) {
                    Text(
                        "Looks like ${s.effective.from}, so translating to ${s.effective.to}",
                        modifier = Modifier.testTag(UiTags.AUTO_NOTE),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                if (s.hasGlyphs) {
                    Text(
                        "Glyph message detected, read as: ${s.sourceText}",
                        modifier = Modifier.testTag(UiTags.GLYPH_NOTE),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                // translation
                val result = s.result
                if (result != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(s.effective.to, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(result.output, Modifier.testTag(UiTags.OUTPUT), style = MaterialTheme.typography.titleLarge)
                            if (result.gloss.isNotBlank()) {
                                Text("word by word: ${result.gloss}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (result.unknown.isNotEmpty()) {
                                Text(
                                    "not in dictionary: ${result.unknown.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                // glyph view of the toki pona side
                if (s.tokiPona.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlyphStyle.entries.forEach { style ->
                            FilterChip(
                                selected = s.glyphStyle == style,
                                onClick = { vm.onGlyphStyleChange(style) },
                                modifier = Modifier.testTag(UiTags.style(style)),
                                enabled = style.available,
                                label = { Text(if (style.available) style.label else "${style.label} (soon)") },
                            )
                        }
                    }
                    Card {
                        Column(Modifier.padding(16.dp).fillMaxWidth()) {
                            GlyphText(
                                s.tokiPona, s.glyphStyle, font, s.ssGlyphs, s.ssDoc, vm.ssChoices,
                                s.frame, vm::onFrameChange, captions, vm::onCaptionsChange,
                                s.paper, vm::onPaperChange,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            modifier = Modifier.testTag(UiTags.SEND),
                            enabled = !s.exporting,
                            onClick = { vm.requestExport(copy = false) },
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (s.glyphStyle == GlyphStyle.LATIN) "Send text" else "Send picture")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            modifier = Modifier.testTag(UiTags.COPY),
                            enabled = !s.exporting,
                            onClick = { vm.requestExport(copy = true) },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                    if (s.glyphStyle != GlyphStyle.LATIN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = s.includeLatin, onCheckedChange = vm::onIncludeLatinChange)
                            Spacer(Modifier.width(8.dp))
                            Text("Also include Latin toki pona", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (s.status.isNotBlank()) Text(s.status, Modifier.testTag(UiTags.STATUS), style = MaterialTheme.typography.bodySmall)
                    if (s.glyphStyle != GlyphStyle.LATIN) {
                        Text(
                            "Glyphs are sent as a picture, with the sitelen pona text as its caption. " +
                                "Paste the caption into this app to read and translate it.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Returns a function that builds the glyph view as a PNG (null for the Latin view or before the fonts
 * load). Everything it needs is captured here, on the main thread, so the returned function can run on a
 * background thread without reading UI state.
 */
private fun pictureBuilder(
    s: UiState,
    choices: Map<Pair<Int, Int>, Int>,
    font: FontFamily?,
    textMeasurer: TextMeasurer,
    captions: SsCaptions,
): () -> ByteArray? {
    val glyphs = s.ssGlyphs
    val doc = s.ssDoc
    val tokiPona = s.tokiPona
    return when {
        s.glyphStyle == GlyphStyle.SITELEN_SITELEN && glyphs != null -> {
            {
                val pages = ssLayout((doc ?: glyphs.document(tokiPona)).paragraphs(choices), s.paper, captions)
                pages.takeIf { it.isNotEmpty() }?.let { encodePng(SitelenSitelen.toPagesImage(it, glyphs, s.frame, captions)) }
            }
        }
        s.glyphStyle == GlyphStyle.SITELEN_PONA && font != null -> {
            { encodePng(SitelenPonaImage.render(tokiPona, font, textMeasurer)) }
        }
        else -> { { null } }
    }
}

/** Test tags for UI tests (Modifier.testTag); stable names so tests don't depend on wording. */
object UiTags {
    /** The text box. */
    const val INPUT = "input"
    /** The translation. */
    const val OUTPUT = "output"
    /** The swap-direction button. */
    const val SWAP = "swap"
    /** The note shown when the text was detected as the other language. */
    const val AUTO_NOTE = "autoNote"
    /** The note shown when glyphs were pasted and decoded. */
    const val GLYPH_NOTE = "glyphNote"
    /** The Send button. */
    const val SEND = "send"
    /** The Copy button. */
    const val COPY = "copy"
    /** The status line after sending or copying. */
    const val STATUS = "status"
    /** The "Fit to message" chip. */
    const val FRAME_FIT = "frameFit"
    /** The "Full page" chip. */
    const val FRAME_FULL = "frameFull"
    /** The "Letter" paper chip. */
    const val PAPER_LETTER = "paperLetter"
    /** The "A4" paper chip. */
    const val PAPER_A4 = "paperA4"
    /** The "Portrait" orientation chip. */
    const val PORTRAIT = "portrait"
    /** The "Landscape" orientation chip. */
    const val LANDSCAPE = "landscape"
    /** The Latin caption chip. */
    const val CAPTION_LATIN = "captionLatin"
    /** The sitelen pona caption chip. */
    const val CAPTION_PONA = "captionPona"
    /** The English caption chip. */
    const val CAPTION_ENGLISH = "captionEnglish"
    /** The chip that picks [style]. */
    fun style(style: GlyphStyle) = "style_${style.name}"
    /** The [index]th sitelen sitelen page. */
    fun ssPage(index: Int) = "ssPage$index"
}
