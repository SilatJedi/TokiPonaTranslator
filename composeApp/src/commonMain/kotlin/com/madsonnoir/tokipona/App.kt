package com.madsonnoir.tokipona

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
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

/** The app's dark color scheme: soft violet and sky accents on a deep plum background. */
private val DarkScheme = darkColorScheme(
    primary = Color(0xFFE8B4FF),
    onPrimary = Color(0xFF3B1251),
    primaryContainer = Color(0xFF532A69),
    onPrimaryContainer = Color(0xFFF7D8FF),
    secondary = Color(0xFFB4E1FF),
    secondaryContainer = Color(0xFF26445A),
    onSecondaryContainer = Color(0xFFD3ECFF),
    background = Color(0xFF121016),
    surface = Color(0xFF121016),
    surfaceContainer = Color(0xFF1C1922),
    surfaceContainerHigh = Color(0xFF26222D),
    surfaceContainerHighest = Color(0xFF312C38),
)

/** The app's light color scheme, with the same violet and sky accents. */
private val LightScheme = lightColorScheme(
    primary = Color(0xFF7A3E96),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF7D8FF),
    onPrimaryContainer = Color(0xFF320047),
    secondary = Color(0xFF2E6385),
    secondaryContainer = Color(0xFFCBE6FF),
    onSecondaryContainer = Color(0xFF001E30),
    background = Color(0xFFFFF7FC),
    surface = Color(0xFFFFF7FC),
    surfaceContainer = Color(0xFFF4EBF3),
    surfaceContainerHigh = Color(0xFFEEE5EE),
    surfaceContainerHighest = Color(0xFFE8DFE8),
)

/** Widest the content grows on desktop and web, so lines stay readable. */
private val MAX_CONTENT_WIDTH = 720.dp

/** Phrases offered on the empty screen, so a first-time user can see the app work with one tap. */
private val EXAMPLES = listOf("I love you.", "Good morning, my friend!", "mi olin e sina.", "sina pona mute.")

/** The translator screen. All state and work live in [TranslatorViewModel]; this only draws it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: TranslatorViewModel = viewModel { TranslatorViewModel() }) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme) {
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

        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(title = { Text("Toki Pona Translator", fontWeight = FontWeight.SemiBold) })
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LanguageBar(s.effective, vm::onSwapDirection)
                    InputCard(s, vm::onInputChange)

                    if (s.input.isBlank()) Examples(vm::onInputChange)

                    s.result?.let { ResultCard(s, it) }

                    if (s.tokiPona.isNotBlank()) {
                        GlyphCard(s, vm, font, captions)
                        Actions(s, vm)
                    }
                    Spacer(Modifier.size(8.dp))
                }
            }
        }
    }
}

/** The two languages with a round swap button between them. */
@Composable
private fun LanguageBar(direction: Direction, onSwap: () -> Unit) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                direction.from, Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            FilledTonalIconButton(onClick = onSwap, modifier = Modifier.testTag(UiTags.SWAP)) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap languages")
            }
            Text(
                direction.to, Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
        }
    }
}

/** The text box in a card, with a clear button and any notes about how the text was read. */
@Composable
private fun InputCard(s: UiState, onInputChange: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        TextField(
            value = s.input,
            onValueChange = onInputChange,
            modifier = Modifier.fillMaxWidth().testTag(UiTags.INPUT),
            minLines = 4,
            textStyle = MaterialTheme.typography.titleMedium,
            placeholder = {
                Text(if (s.effective == Direction.EN_TO_TP) "Type English" else "Type or paste toki pona (Latin or glyphs)")
            },
            trailingIcon = if (s.input.isEmpty()) null else {
                {
                    IconButton(onClick = { onInputChange("") }, modifier = Modifier.testTag(UiTags.CLEAR)) {
                        Icon(Icons.Default.Close, contentDescription = "Clear text")
                    }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
        if (s.autoSwitched || s.hasGlyphs) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (s.autoSwitched) {
                    Note(Icons.Outlined.AutoAwesome, "Looks like ${s.effective.from}, so translating to ${s.effective.to}", UiTags.AUTO_NOTE)
                }
                if (s.hasGlyphs) {
                    Note(Icons.Outlined.Info, "Glyph message detected, read as: ${s.sourceText}", UiTags.GLYPH_NOTE)
                }
            }
        }
    }
}

/** A small icon-and-text hint; [tag] goes on the text so tests can read it. */
@Composable
private fun Note(icon: ImageVector, text: String, tag: String? = null, color: Color = MaterialTheme.colorScheme.secondary) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(
            text, if (tag != null) Modifier.testTag(tag) else Modifier,
            style = MaterialTheme.typography.bodySmall, color = color,
        )
    }
}

/** Example phrases to tap on the empty screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Examples(onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Try one", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EXAMPLES.forEachIndexed { i, text ->
                SuggestionChip(onClick = { onPick(text) }, label = { Text(text) }, modifier = Modifier.testTag(UiTags.example(i)))
            }
        }
    }
}

/** The translation, with the word-by-word gloss folded away and unknown words flagged. */
@Composable
private fun ResultCard(s: UiState, result: com.madsonnoir.tokipona.core.Translation) {
    var showGloss by rememberSaveable { mutableStateOf(false) }
    Card(
        Modifier.animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.effective.to, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                result.output, Modifier.testTag(UiTags.OUTPUT),
                style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (result.unknown.isNotEmpty()) {
                Note(
                    Icons.Outlined.WarningAmber, "Not in the dictionary: ${result.unknown.joinToString(", ")}",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (result.gloss.isNotBlank()) {
                TextButton(onClick = { showGloss = !showGloss }, modifier = Modifier.testTag(UiTags.GLOSS_TOGGLE)) {
                    Text(if (showGloss) "Hide word by word" else "Show word by word")
                    Icon(if (showGloss) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                }
                AnimatedVisibility(showGloss) {
                    Text(
                        result.gloss, Modifier.testTag(UiTags.GLOSS),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

/** How the toki pona is written (segmented control) and the writing itself, with its options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlyphCard(s: UiState, vm: TranslatorViewModel, font: FontFamily?, captions: SsCaptions) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Writing", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val styles = GlyphStyle.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                styles.forEachIndexed { i, style ->
                    SegmentedButton(
                        selected = s.glyphStyle == style,
                        onClick = { vm.onGlyphStyleChange(style) },
                        shape = SegmentedButtonDefaults.itemShape(i, styles.size),
                        enabled = style.available,
                        modifier = Modifier.testTag(UiTags.style(style)),
                        label = { Text(style.label, maxLines = 1) },
                    )
                }
            }
            GlyphText(
                s.tokiPona, s.glyphStyle, font, s.ssGlyphs, s.ssDoc, vm.ssChoices,
                s.frame, vm::onFrameChange, captions, vm::onCaptionsChange,
                s.paper, vm::onPaperChange,
            )
        }
    }
}

/** Send and Copy, the Latin-text switch, the result of the last send or copy, and how glyphs travel. */
@Composable
private fun Actions(s: UiState, vm: TranslatorViewModel) {
    val glyphs = s.glyphStyle != GlyphStyle.LATIN
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { vm.requestExport(copy = false) },
                enabled = !s.exporting,
                modifier = Modifier.weight(1f).testTag(UiTags.SEND),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (glyphs) "Send picture" else "Send text")
            }
            OutlinedButton(
                onClick = { vm.requestExport(copy = true) },
                enabled = !s.exporting,
                modifier = Modifier.weight(1f).testTag(UiTags.COPY),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Copy")
            }
        }
        if (s.status.isNotBlank()) {
            Note(Icons.Default.CheckCircle, s.status, UiTags.STATUS, color = MaterialTheme.colorScheme.primary)
        }
        if (glyphs) {
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Include Latin toki pona", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Adds the letters under the glyphs",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = s.includeLatin, onCheckedChange = vm::onIncludeLatinChange, modifier = Modifier.testTag(UiTags.INCLUDE_LATIN))
            }
            Note(
                Icons.Outlined.Info,
                "Glyphs are sent as a picture, with the sitelen pona text as its caption. " +
                    "Paste the caption into this app to read and translate it.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    /** The clear-text button in the text box. */
    const val CLEAR = "clear"
    /** The "word by word" show/hide button. */
    const val GLOSS_TOGGLE = "glossToggle"
    /** The word-by-word gloss. */
    const val GLOSS = "gloss"
    /** The "Include Latin toki pona" switch. */
    const val INCLUDE_LATIN = "includeLatin"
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
    /** The layout picker dialog for a sitelen sitelen sentence. */
    const val LAYOUT_PICKER = "layoutPicker"
    /** The picker's Cancel button. */
    const val LAYOUT_CANCEL = "layoutCancel"
    /** The large preview of one layout, over the picker. */
    const val LAYOUT_PREVIEW = "layoutPreview"
    /** The preview's red X (back to the grid). */
    const val PREVIEW_CANCEL = "previewCancel"
    /** The preview's green check (use this layout). */
    const val PREVIEW_OK = "previewOk"
    /** Layout [variant] in the picker (0 = the default layout). */
    fun layout(variant: Int) = "layout$variant"
    /** The [index]th example phrase on the empty screen. */
    fun example(index: Int) = "example$index"
    /** The [index]th sitelen sitelen page. */
    fun ssPage(index: Int) = "ssPage$index"
}
