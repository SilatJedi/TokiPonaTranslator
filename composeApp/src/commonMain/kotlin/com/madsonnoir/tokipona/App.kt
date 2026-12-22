package com.madsonnoir.tokipona

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import com.madsonnoir.tokipona.glyphs.PageOptions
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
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
import com.madsonnoir.tokipona.glyphs.ColorChoices
import com.madsonnoir.tokipona.help.HelpScreen
import com.madsonnoir.tokipona.glyphs.ColorEditorScreen
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.CapsuleChoice
import com.madsonnoir.tokipona.glyphs.LocalCapsuleChoice
import com.madsonnoir.tokipona.glyphs.LocalColorChoices
import com.madsonnoir.tokipona.glyphs.GlyphText
import com.madsonnoir.tokipona.glyphs.SitelenPonaImage
import com.madsonnoir.tokipona.glyphs.SitelenSitelen
import com.madsonnoir.tokipona.glyphs.SsCaptions
import com.madsonnoir.tokipona.glyphs.rememberSitelenPonaFont
import com.madsonnoir.tokipona.glyphs.ssLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig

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

/** Title case for segmented-button labels: each word capitalized except short joining words ("Fit to Message"). */
internal fun titleCase(text: String): String = text.split(' ').mapIndexed { i, word ->
    if (i > 0 && word in TITLE_CASE_SMALL_WORDS) word else word.replaceFirstChar { it.uppercaseChar() }
}.joinToString(" ")

/** Words left in lowercase by [titleCase] unless they come first. */
private val TITLE_CASE_SMALL_WORDS = setOf("a", "an", "and", "of", "or", "the", "to")

/** Below this width the Writing control shows short labels ("pona", "sitelen") instead of cut-off names. */
private val COMPACT_WRITING_WIDTH = 380.dp

/** Width of the wide layout's tools panel. */
private val WIDE_TOOLS_WIDTH = 340.dp

/** Widest the content grows on desktop and web, so lines stay readable. */
private val MAX_CONTENT_WIDTH = 720.dp

/** Phrases offered on the empty screen, so a first-time user can see the app work with one tap. */
private val EXAMPLES = listOf("I love you.", "Good morning, my friend!", "mi olin e sina.", "sina pona mute.")

/**
 * The translator screen. All state and work live in [TranslatorViewModel]; this only draws it. [layout] forces
 * an arrangement (tests); null picks one from the window size with [chooseLayout].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(translatorViewModel: TranslatorViewModel = viewModel { TranslatorViewModel() }, layout: AppLayout? = null) {
    val textFont = LocalTextFont.current
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        typography = remember(textFont) { typographyWith(textFont) },
    ) {
        val state by translatorViewModel.state.collectAsState()
        val font = rememberSitelenPonaFont()
        val textMeasurer = rememberTextMeasurer()
        val captions = remember(textMeasurer, font, state.captionLatin, state.captionPona, state.captionEnglish, state.result) {
            SsCaptions(textMeasurer, font, state.captionLatin, state.captionPona, state.captionEnglish, translatorViewModel::englishCaption)
        }

        /** Captures everything the picture needs now, so it can be built on a background thread. */
        fun pictureBuilder(): () -> ByteArray? = pictureBuilder(state, translatorViewModel.sitelenSitelenChoices.toMap(), font, textMeasurer, captions)
        // Send / Copy requests (from the buttons or an automated run) are answered with the current builder.
        val currentBuilder by rememberUpdatedState { pictureBuilder() }
        LaunchedEffect(translatorViewModel) {
            translatorViewModel.exportRequests.collect { copy ->
                translatorViewModel.export(copy, currentBuilder())
            }
        }

        val colorChoices = remember(state.colorSets, state.colorSetId, translatorViewModel) {
            ColorChoices(state.colorSets, state.colorSetId, translatorViewModel::onColorSetSelect) { translatorViewModel.onColorEditorOpen(true) }
        }
        val capsuleChoice = remember(state.capsules, translatorViewModel) { CapsuleChoice(state.capsules, translatorViewModel::onCapsulesChange) }
        CompositionLocalProvider(LocalColorChoices provides colorChoices, LocalCapsuleChoice provides capsuleChoice) {
            if (state.colorEditorOpen) {
                ColorEditorScreen(state, translatorViewModel)
            } else if (state.helpOpen) {
                HelpScreen(state, translatorViewModel)
            } else Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text("Toki Pona Translator", fontWeight = FontWeight.SemiBold) },
                        // help is always a tap away, even before anything is typed
                        actions = {
                            IconButton(onClick = { translatorViewModel.onHelpOpen(true) }, modifier = Modifier.testTag(UiTags.HELP_TOP)) {
                                Icon(Icons.Outlined.Info, contentDescription = "Help")
                            }
                        },
                    )
                },
            ) { padding ->
                val tablet = remember { isTabletDevice() }
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    val chosen = layout ?: chooseLayout(maxWidth.value, maxHeight.value, tablet)
                    Box(Modifier.fillMaxSize().testTag(UiTags.layoutRoot(chosen))) {
                        when (chosen) {
                            AppLayout.COMPACT -> CompactLayout(state, translatorViewModel, font, captions)
                            AppLayout.WIDE -> WideLayout(state, translatorViewModel, font, captions)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Phones and narrow windows: everything in one centered, scrolling column. While a sitelen sitelen picture is
 * showing it switches to [CompactPictureLayout], so the picture is seen whole.
 */
@Composable
private fun CompactLayout(state: UiState, viewModel: TranslatorViewModel, font: FontFamily?, captions: SsCaptions) {
    if (state.tokiPona.isNotBlank() && state.glyphStyle == GlyphStyle.SITELEN_SITELEN) {
        CompactPictureLayout(state, viewModel, font, captions)
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LanguageBar(state.effective, viewModel::onSwapDirection)
            InputCard(state, viewModel::onInputChange)

            if (state.input.isBlank()) Examples(viewModel::onInputChange)

            state.result?.let { ResultCard(state, it) }

            if (state.tokiPona.isNotBlank()) {
                GlyphCard(state, viewModel, font, captions)
                Actions(state, viewModel)
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

/**
 * The compact layout while a sitelen sitelen picture is showing: nothing scrolls, and the picture fills what's
 * left. The text box shrinks to one line (it grows while you type), the translation folds to one line, and the
 * page settings sit behind a button.
 */
@Composable
private fun CompactPictureLayout(state: UiState, viewModel: TranslatorViewModel, font: FontFamily?, captions: SsCaptions) {
    Box(Modifier.fillMaxSize().testTag(UiTags.PICTURE_MODE), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LanguageBar(state.effective, viewModel::onSwapDirection)
            InputCard(state, viewModel::onInputChange, minLines = 1, collapsible = true)
            state.result?.let { ResultCard(state, it, foldable = true) }
            GlyphCard(state, viewModel, font, captions, controls = true, fit = true, settingsFolded = true, modifier = Modifier.weight(1f))
            Actions(state, viewModel, compact = true)
        }
    }
}

/**
 * Tablets and big landscape windows: the language bar and text box across the top; below, a tools panel on the
 * left (writing, page settings, send and copy) and the translation and pictures filling the rest.
 */
@Composable
private fun WideLayout(state: UiState, viewModel: TranslatorViewModel, font: FontFamily?, captions: SsCaptions) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LanguageBar(state.effective, viewModel::onSwapDirection)
        InputCard(state, viewModel::onInputChange, minLines = 3)
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // tools
            Column(
                Modifier.width(WIDE_TOOLS_WIDTH).fillMaxHeight().testTag(UiTags.TOOLS_PANEL)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.input.isBlank()) Examples(viewModel::onInputChange)
                if (state.tokiPona.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            WritingSelector(state, viewModel)
                            if (state.glyphStyle == GlyphStyle.SITELEN_SITELEN && state.sitelenSitelenDocument != null) {
                                PageOptions(state.frame, viewModel::onFrameChange, state.paper, viewModel::onPaperChange, captions, viewModel::onCaptionsChange, state.columnScale, viewModel::onColumnScaleChange, state.strokeScale, viewModel::onStrokeScaleChange)
                            }
                        }
                    }
                    Actions(state, viewModel)
                }
                Spacer(Modifier.size(8.dp))
            }
            // translation and pictures. A sitelen sitelen picture is fitted into the space left under the
            // translation, so it is always seen whole; the text views (Latin, sitelen pona) scroll if long.
            val fitPicture = state.tokiPona.isNotBlank() && state.glyphStyle == GlyphStyle.SITELEN_SITELEN
            Column(
                Modifier.weight(1f).fillMaxHeight().testTag(UiTags.CONTENT_PANEL)
                    .then(if (fitPicture) Modifier else Modifier.verticalScroll(rememberScrollState())),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                state.result?.let { ResultCard(state, it) }
                if (fitPicture) {
                    GlyphCard(state, viewModel, font, captions, controls = false, fit = true, modifier = Modifier.weight(1f))
                } else if (state.tokiPona.isNotBlank()) {
                    GlyphCard(state, viewModel, font, captions, controls = false)
                } else if (state.result == null) {
                    Text(
                        "Your translation and glyphs will appear here.",
                        Modifier.padding(top = 24.dp).fillMaxWidth(),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (!fitPicture) Spacer(Modifier.size(8.dp))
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

/**
 * The text box in a card, with a clear button and any notes about how the text was read. [collapsible] keeps it to
 * one line until it has focus (picture mode).
 */
@Composable
private fun InputCard(state: UiState, onInputChange: (String) -> Unit, minLines: Int = 4, collapsible: Boolean = false) {
    // A collapsible box is one line until it has focus, then grows so the text can be read while editing.
    var focused by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        TextField(
            value = state.input,
            onValueChange = onInputChange,
            modifier = Modifier.fillMaxWidth().testTag(UiTags.INPUT).onFocusChanged { focused = it.isFocused },
            minLines = if (collapsible && focused) 3 else minLines,
            maxLines = if (collapsible && !focused) 1 else Int.MAX_VALUE,
            textStyle = MaterialTheme.typography.titleMedium,
            placeholder = {
                Text(if (state.effective == Direction.EN_TO_TP) "Type English" else "Type or paste toki pona (Latin or glyphs)")
            },
            trailingIcon = if (state.input.isEmpty()) null else {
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
        if (state.autoSwitched || state.hasGlyphs) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.autoSwitched) {
                    Note(Icons.Outlined.AutoAwesome, "Looks like ${state.effective.from}, so translating to ${state.effective.to}", UiTags.AUTO_NOTE)
                }
                if (state.hasGlyphs) {
                    Note(Icons.Outlined.Info, "Glyph message detected, read as: ${state.sourceText}", UiTags.GLYPH_NOTE)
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

/**
 * The translation, with the word-by-word gloss folded away and unknown words flagged. [foldable] (picture mode)
 * shows it as one line until tapped.
 */
@Composable
private fun ResultCard(state: UiState, result: com.madsonnoir.tokipona.core.Translation, foldable: Boolean = false) {
    var showGloss by rememberSaveable { mutableStateOf(false) }
    var folded by rememberSaveable { mutableStateOf(true) }
    Card(
        Modifier.animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        if (foldable && folded) {
            // one line: the language, the translation cut short, and a button to unfold it
            Row(
                Modifier.fillMaxWidth().clickable { folded = false }.testTag(UiTags.RESULT_TOGGLE)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(state.effective.to, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    result.output, Modifier.weight(1f).testTag(UiTags.OUTPUT), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Icon(Icons.Default.ExpandMore, contentDescription = "Show the whole translation", tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            return@Card
        }
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.effective.to, Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (foldable) {
                    IconButton(onClick = { folded = true }, modifier = Modifier.size(32.dp).testTag(UiTags.RESULT_TOGGLE)) {
                        Icon(Icons.Default.ExpandLess, contentDescription = "Fold the translation", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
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

/**
 * The toki pona in the chosen writing. With [controls] (compact layout) the card also holds the writing selector
 * and page settings; the wide layout shows those in its tools panel instead. With [fit] the card fills
 * [modifier]'s height and the sitelen sitelen picture is scaled to fit inside it; [settingsFolded] puts the page
 * settings and Latin switch behind a "Page settings" button (picture mode).
 */
@Composable
private fun GlyphCard(
    state: UiState,
    viewModel: TranslatorViewModel,
    font: FontFamily?,
    captions: SsCaptions,
    controls: Boolean = true,
    fit: Boolean = false,
    settingsFolded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(
            Modifier.padding(16.dp).fillMaxWidth().then(if (fit) Modifier.fillMaxHeight() else Modifier),
            verticalArrangement = Arrangement.spacedBy(if (settingsFolded) 8.dp else 16.dp),
        ) {
            if (controls) WritingSelector(state, viewModel)
            if (settingsFolded) {
                // picture mode: page settings and the Latin switch behind a button, so the picture gets the room
                TextButton(onClick = { settingsOpen = !settingsOpen }, modifier = Modifier.testTag(UiTags.PAGE_SETTINGS_TOGGLE)) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(if (settingsOpen) "Hide page settings" else "Page settings")
                    Icon(if (settingsOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                }
                if (settingsOpen && state.sitelenSitelenDocument != null) Column(
                    // the open settings share the card with the picture and scroll within their part, so the
                    // picture and its header (full-screen button) always stay on screen
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PageOptions(state.frame, viewModel::onFrameChange, state.paper, viewModel::onPaperChange, captions, viewModel::onCaptionsChange, state.columnScale, viewModel::onColumnScaleChange, state.strokeScale, viewModel::onStrokeScaleChange)
                    IncludeLatinSwitch(state, viewModel)
                }
            }
            GlyphText(
                state.tokiPona, state.glyphStyle, font, state.sitelenSitelenGlyphs, state.sitelenSitelenDocument, viewModel.sitelenSitelenChoices,
                state.frame, viewModel::onFrameChange, captions, viewModel::onCaptionsChange,
                state.paper, viewModel::onPaperChange, sitelenSitelenShowOptions = controls && !settingsFolded, sitelenSitelenFitToSpace = fit,
                sitelenSitelenColumnScale = state.columnScale, onSsColumnScaleChange = viewModel::onColumnScaleChange,
                sitelenSitelenStrokeScale = state.strokeScale, onSsStrokeScaleChange = viewModel::onStrokeScaleChange,
                modifier = if (fit) Modifier.weight(1f) else Modifier,
            )
        }
    }
}

/**
 * "Writing" and the Latin / sitelen pona / sitelen sitelen segmented control. When it is too narrow for the
 * names (both would read "sitelen…"), the two scripts use the word that tells them apart: "pona" and "sitelen".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WritingSelector(state: UiState, viewModel: TranslatorViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Writing", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val styles = GlyphStyle.entries
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < COMPACT_WRITING_WIDTH
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                styles.forEachIndexed { i, style ->
                    SegmentedButton(
                        selected = state.glyphStyle == style,
                        onClick = { viewModel.onGlyphStyleChange(style) },
                        shape = SegmentedButtonDefaults.itemShape(i, styles.size),
                        enabled = style.available,
                        modifier = Modifier.testTag(UiTags.style(style)).semantics { contentDescription = style.label },
                        label = { Text(titleCase(if (compact) style.shortLabel else style.label), maxLines = 1) },
                    )
                }
            }
        }
    }
}

/**
 * Send and Copy, the Latin-text switch, the result of the last send or copy, and how glyphs travel. [compact]
 * (picture mode) keeps just the buttons and status; the switch is in the page settings there.
 */
@Composable
private fun Actions(state: UiState, viewModel: TranslatorViewModel, compact: Boolean = false) {
    val glyphs = state.glyphStyle != GlyphStyle.LATIN
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Send only where there's a share sheet; elsewhere it would just repeat Copy, which then takes the row
            if (viewModel.canShare) {
                Button(
                    onClick = { viewModel.requestExport(copy = false) },
                    enabled = !state.exporting,
                    modifier = Modifier.weight(1f).testTag(UiTags.SEND),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(if (glyphs) "Send picture" else "Send text")
                }
                OutlinedButton(
                    onClick = { viewModel.requestExport(copy = true) },
                    enabled = !state.exporting,
                    modifier = Modifier.weight(1f).testTag(UiTags.COPY),
                ) { CopyLabel() }
            } else {
                Button(
                    onClick = { viewModel.requestExport(copy = true) },
                    enabled = !state.exporting,
                    modifier = Modifier.weight(1f).testTag(UiTags.COPY),
                ) { CopyLabel() }
            }
        }
        if (state.status.isNotBlank()) {
            Note(Icons.Default.CheckCircle, state.status, UiTags.STATUS, color = MaterialTheme.colorScheme.primary)
        }
        if (glyphs && !compact) {
            HorizontalDivider()
            IncludeLatinSwitch(state, viewModel)
            Note(
                Icons.Outlined.Info,
                if (viewModel.canShare) {
                    "Glyphs are sent as a picture, with the sitelen pona text as its caption. " +
                        "Paste the caption into this app to read and translate it."
                } else {
                    "Glyphs are copied as a picture, with the sitelen pona text alongside where the app accepts it. " +
                        "Paste that text into this app to read and translate it."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // under the note when it shows; otherwise at the bottom of the actions
        TextButton(onClick = { viewModel.onHelpOpen(true) }, modifier = Modifier.testTag(UiTags.HELP_BUTTON)) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Help")
        }
    }
}

/** The Copy button's icon and text. */
@Composable
private fun CopyLabel() {
    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.size(8.dp))
    Text("Copy")
}

/** The "Include Latin toki pona" switch with its description. */
@Composable
private fun IncludeLatinSwitch(state: UiState, viewModel: TranslatorViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Include Latin toki pona", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Adds the letters under the glyphs",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = state.includeLatin, onCheckedChange = viewModel::onIncludeLatinChange, modifier = Modifier.testTag(UiTags.INCLUDE_LATIN))
    }
}

/**
 * Returns a function that builds the glyph view as a PNG (null for the Latin view or before the fonts
 * load). Everything it needs is captured here, on the main thread, so the returned function can run on a
 * background thread without reading UI state.
 */
private fun pictureBuilder(
    state: UiState,
    choices: Map<Pair<Int, Int>, Int>,
    font: FontFamily?,
    textMeasurer: TextMeasurer,
    captions: SsCaptions,
): () -> ByteArray? {
    val glyphs = state.sitelenSitelenGlyphs
    val document = state.sitelenSitelenDocument
    val tokiPona = state.tokiPona
    return when (state.glyphStyle) {
        GlyphStyle.SITELEN_SITELEN if glyphs != null -> {
            {
                val pages = ssLayout((document ?: glyphs.document(tokiPona, config = RenderConfig.DEFAULT.copy(capsules = state.capsules))).paragraphs(choices), state.paper, captions, state.columnScale)
                pages.takeIf { it.isNotEmpty() }?.let { encodePng(SitelenSitelen.toPagesImage(it, glyphs, state.frame, captions, RenderConfig.DEFAULT.withStrokeScale(state.strokeScale.toDouble()).copy(colors = state.colors))) }
            }
        }
        GlyphStyle.SITELEN_PONA if font != null -> {
            { encodePng(SitelenPonaImage.render(tokiPona, font, textMeasurer)) }
        }
        else -> { { null } }
    }
}

/**
 * A font for all of the app's text in place of the platform's own, or null (the app always) for the platform's.
 * The help screenshots set it, so pictures made on any computer show the same lettering (see HelpScreenshots).
 */
internal val LocalTextFont = staticCompositionLocalOf<FontFamily?> { null }

/** Material's text styles, in [font] when given (else unchanged). */
private fun typographyWith(font: FontFamily?): Typography {
    val base = Typography()
    if (font == null) return base
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = font),
        displayMedium = base.displayMedium.copy(fontFamily = font),
        displaySmall = base.displaySmall.copy(fontFamily = font),
        headlineLarge = base.headlineLarge.copy(fontFamily = font),
        headlineMedium = base.headlineMedium.copy(fontFamily = font),
        headlineSmall = base.headlineSmall.copy(fontFamily = font),
        titleLarge = base.titleLarge.copy(fontFamily = font),
        titleMedium = base.titleMedium.copy(fontFamily = font),
        titleSmall = base.titleSmall.copy(fontFamily = font),
        bodyLarge = base.bodyLarge.copy(fontFamily = font),
        bodyMedium = base.bodyMedium.copy(fontFamily = font),
        bodySmall = base.bodySmall.copy(fontFamily = font),
        labelLarge = base.labelLarge.copy(fontFamily = font),
        labelMedium = base.labelMedium.copy(fontFamily = font),
        labelSmall = base.labelSmall.copy(fontFamily = font),
    )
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
    /** The "Fit to Message" button. */
    const val FRAME_FIT = "frameFit"
    /** The "Full Page" button. */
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
    /** The check box that spells out words with no glyph in a capsule (unchecked: a cloud). */
    const val CAPSULES = "capsules"
    /** The chip that picks [style]. */
    fun style(style: GlyphStyle) = "style_${style.name}"
    /** The wide layout's tools panel (writing, page settings, send and copy). */
    const val TOOLS_PANEL = "toolsPanel"
    /** The column-width slider in the page settings. */
    const val COLUMN_WIDTH = "columnWidth"
    /** The column count and width shown above the slider. */
    const val COLUMN_WIDTH_VALUE = "columnWidthValue"
    /** The button that puts the column width back to the default. */
    const val COLUMN_WIDTH_RESET = "columnWidthReset"
    /** The line-thickness slider in the page settings. */
    const val STROKE_WIDTH = "strokeWidth"
    /** The line thickness as a percentage of the default. */
    const val STROKE_WIDTH_VALUE = "strokeWidthValue"
    /** The button that puts the line thickness back to the default. */
    const val STROKE_WIDTH_RESET = "strokeWidthReset"
    /** The compact layout's picture mode (sitelen sitelen showing, nothing scrolls). */
    const val PICTURE_MODE = "pictureMode"
    /** Picture mode's fold/unfold button (or row) for the translation. */
    const val RESULT_TOGGLE = "resultToggle"
    /** Picture mode's "Page settings" button. */
    const val PAGE_SETTINGS_TOGGLE = "pageSettingsToggle"
    /** The button that opens the full-screen picture viewer. */
    const val VIEWER_OPEN = "viewerOpen"
    /** The full-screen picture viewer. */
    const val VIEWER = "viewer"
    /** The viewer's close button. */
    const val VIEWER_CLOSE = "viewerClose"
    /** The viewer's zoom-in button. */
    const val VIEWER_ZOOM_IN = "viewerZoomIn"
    /** The viewer's zoom-out button. */
    const val VIEWER_ZOOM_OUT = "viewerZoomOut"
    /** The viewer's previous-page button. */
    const val VIEWER_PREV = "viewerPrev"
    /** The viewer's next-page button. */
    const val VIEWER_NEXT = "viewerNext"
    /** Page [index] in the full-screen viewer. */
    fun viewerPage(index: Int) = "viewerPage$index"
    /** The previous-page button when pages are shown one at a time. */
    const val PAGE_PREV = "pagePrev"
    /** The next-page button when pages are shown one at a time. */
    const val PAGE_NEXT = "pageNext"
    /** "Page n of m" when pages are shown one at a time. */
    const val PAGE_LABEL = "pageLabel"
    /** The wide layout's translation and pictures panel. */
    const val CONTENT_PANEL = "contentPanel"
    /** The root of the screen in [layout], so tests can see which arrangement is showing. */
    fun layoutRoot(layout: AppLayout) = "layout_${layout.name}"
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
    /** The Help button under the actions. */
    const val HELP_BUTTON = "helpButton"
    /** The help button in the top bar. */
    const val HELP_TOP = "helpTop"
    /** The help screen. */
    const val HELP_SCREEN = "helpScreen"
    /** The help screen's back arrow. */
    const val HELP_BACK = "helpBack"
    /** Help topic [id] in the list of topics. */
    fun helpTopic(id: String) = "helpTopic_$id"
    /** The page of help topic [id]. */
    fun helpPage(id: String) = "helpPage_$id"
    /** Help screenshot [name] on a topic's page. */
    fun helpImage(name: String) = "helpImage_$name"
    /** The color set dropdown in the page settings. */
    const val COLOR_SET_MENU = "colorSetMenu"
    /** A color set in a color set menu, by id; null is black and white. */
    fun colorSetItem(id: String?) = "colorSetItem_${id ?: "none"}"
    /** The Edit colors button under the color set dropdown. */
    const val COLOR_EDIT = "colorEdit"
    /** The coloring screen. */
    const val COLOR_EDITOR = "colorEditor"
    /** The coloring screen's back button. */
    const val COLOR_EDITOR_BACK = "colorEditorBack"
    /** The color set dropdown on the coloring screen. */
    const val COLOR_EDITOR_MENU = "colorEditorMenu"
    /** New color set. */
    const val COLOR_NEW = "colorNew"
    /** Copy the color set. */
    const val COLOR_DUPLICATE = "colorDuplicate"
    /** Rename the color set. */
    const val COLOR_RENAME = "colorRename"
    /** Delete the color set. */
    const val COLOR_DELETE = "colorDelete"
    /** The name field in the new / copy / rename dialog. */
    const val COLOR_NAME_FIELD = "colorNameField"
    /** The dialog's confirm button (create, copy, rename or delete). */
    const val COLOR_DIALOG_OK = "colorDialogOk"
    /** The large glyph being painted. */
    const val COLOR_CANVAS = "colorCanvas"
    /** Swatch [index] in the palette. */
    fun colorSwatch(index: Int) = "colorSwatch$index"
    /** Custom color [index] in the palette (newest first). */
    fun customSwatch(index: Int) = "customSwatch$index"
    /** The + button that opens the color picker. */
    const val COLOR_CUSTOM_ADD = "colorCustomAdd"
    /** The picker's saturation and brightness square. */
    const val COLOR_PICKER_SQUARE = "colorPickerSquare"
    /** The picker's hue strip. */
    const val COLOR_PICKER_HUE = "colorPickerHue"
    /** The picker's hex code field. */
    const val COLOR_HEX_FIELD = "colorHexField"
    /** The picker's Use color button. */
    const val COLOR_PICKER_OK = "colorPickerOk"
    /** The eraser (paints regions back to white). */
    const val COLOR_ERASER = "colorEraser"
    /** Clear every color from the glyph being painted. */
    const val COLOR_CLEAR_GLYPH = "colorClearGlyph"
    /** The glyph search field. */
    const val COLOR_SEARCH = "colorSearch"
    /** The heading of glyph group [name] (an SsGlyphGroup name, e.g. "PUNCTUATION") in the glyph grid. */
    fun colorGroup(name: String) = "colorGroup_$name"
    /** The check box that shows or hides glyph group [name] (an SsGlyphGroup name) in the glyph grid. */
    fun colorFilter(name: String) = "colorFilter_$name"
    /** The glyph [symbolId] in the glyph grid. */
    fun colorGlyph(symbolId: String) = "colorGlyph_$symbolId"
}
