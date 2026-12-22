package com.madsonnoir.tokipona

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.madsonnoir.tokipona.core.Dictionary
import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.LanguageGuess
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import com.madsonnoir.tokipona.core.normalizeSpaces
import com.madsonnoir.tokipona.core.Translation
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.SitelenPona
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SettingsStore
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorMath
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSetStore
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsDocument
import com.madsonnoir.tokipona.glyphs.sitelensitelen.migrate
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPageLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.resources.Res
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Most custom colors kept (the oldest drop off). */
const val MAX_CUSTOM_COLORS = 12

/** Which way to translate; [from] and [to] are the labels the screen shows. */
enum class Direction(val from: String, val to: String) {
    /** English to toki pona. */
    EN_TO_TP("English", "toki pona"),
    /** toki pona to English. */
    TP_TO_EN("toki pona", "English"),
}

/** Everything the screen shows. Produced by [TranslatorViewModel]; the UI only reads it. */
data class UiState(
    /** What's in the text box (updated on every keystroke; translation follows after a short pause). */
    val input: String = "",
    /** The direction the toggle is set to. */
    val direction: Direction = Direction.EN_TO_TP,
    /** The direction actually used: glyphs or auto-detection can override the toggle. */
    val effective: Direction = Direction.EN_TO_TP,
    /** The text looked like the other language, so it was translated the other way. */
    val autoSwitched: Boolean = false,
    /** The input held sitelen pona glyphs, which were decoded. */
    val hasGlyphs: Boolean = false,
    /** The text that was translated (glyphs decoded to Latin). */
    val sourceText: String = "",
    /** The translation, or null for blank input. */
    val result: Translation? = null,
    /** The toki pona side, whichever way we translated. */
    val tokiPona: String = "",
    /** How the toki pona side is written. */
    val glyphStyle: GlyphStyle = GlyphStyle.SITELEN_PONA,
    /** Also show Latin letters under sitelen pona glyphs. */
    val includeLatin: Boolean = false,
    /** How sitelen sitelen sentences are framed. */
    val frame: SsFrame = SsFrame.FIT,
    /** sitelen sitelen column width as a share of the sheet's default (portrait) column width; 1 = the default. */
    val columnScale: Float = 1f,
    /** sitelen sitelen line thickness as a share of the default; 1 = the default. */
    val strokeScale: Float = 1f,
    /** Words with no glyph are spelled out in a capsule (sitelen sitelen's convention); false uses a cartoon cloud. */
    val capsules: Boolean = true,
    /** Page size and orientation for the sitelen sitelen pages and the picture sent. */
    val paper: PaperSize = PaperSize.LETTER,
    /** Caption sitelen sitelen sentences in Latin letters. */
    val captionLatin: Boolean = false,
    /** Caption them in sitelen pona. */
    val captionPona: Boolean = false,
    /** Caption them with the English. */
    val captionEnglish: Boolean = false,
    /** The sitelen sitelen sprites, once loaded. */
    val sitelenSitelenGlyphs: SsGlyphs? = null,
    /** sitelen sitelen layout variants for [tokiPona]; null unless that view is showing. */
    val sitelenSitelenDocument: SsDocument? = null,
    /** A short message for the user (load errors, copy done...), or empty. */
    val status: String = "",
    /** A picture is being built for sending or copying. */
    val exporting: Boolean = false,
    /** Every saved sitelen sitelen color set, in the order they were made. */
    val colorSets: List<SsColorSetStore.Entry> = emptyList(),
    /** The id of the color set in use, or null for black and white. */
    val colorSetId: String? = null,
    /** The coloring screen is showing instead of the translator. */
    val colorEditorOpen: Boolean = false,
    /** The help is showing instead of the translator. */
    val helpOpen: Boolean = false,
    /** The help topic being read (a HelpTopic id), or null for the list of topics. */
    val helpTopic: String? = null,
    /** Colors made with the color picker, newest first (at most [MAX_CUSTOM_COLORS]); kept for every set. */
    val customColors: List<Long> = emptyList(),
) {
    /** The colors sitelen sitelen is drawn with, or null for black and white. */
    val colors: SsColorSet? get() = colorSets.firstOrNull { it.id == colorSetId }?.set
}

/**
 * Owns the translator screen's state and does the work off the main thread: language detection and
 * translation (debounced while typing), sitelen sitelen layout, settings, and picture export.
 */
/** [platform]: the OS services (sharing, clipboard, settings); tests pass a fake. */
class TranslatorViewModel(private val platform: PlatformServices = SystemPlatform) : ViewModel() {
    /** Whether to offer Send: only where there's a share sheet (see [PlatformServices.canShare]). */
    val canShare: Boolean get() = platform.canShare

    /** The toki pona -> English translator. */
    private val tokiPonaToEnglish = TokiPonaToEnglish()
    /** The English -> toki pona translator. */
    private val englishToTokiPona = EnglishToTokiPona()

    /** The word data (see [Dictionary]): loaded once at start-up; translation waits for it. */
    private val dictionary: Deferred<Boolean> = viewModelScope.async(Dispatchers.Default) { loadDictionary() }

    /** The saved color sets, kept in the settings store (any number of them). */
    private val colorStore = SsColorSetStore(object : SettingsStore {
        override fun load(key: String) = platform.loadSetting(key)
        override fun save(key: String, value: String) = platform.saveSetting(key, value)
    })

    /** The color sets saved last time, read once at start-up. */
    private val savedColorSets = colorStore.all()

    /** The backing state for [state]. */
    private val _state = MutableStateFlow(
        UiState(
            colorSets = savedColorSets,
            colorSetId = platform.loadSetting(KEY_COLOR_SET)?.takeIf { id -> savedColorSets.any { it.id == id } },
            customColors = platform.loadSetting(KEY_CUSTOM_COLORS).orEmpty().split(',').mapNotNull { SsColorMath.parseHex(it) },
            frame = SsFrame.entries.firstOrNull { it.name == platform.loadSetting(KEY_FRAME) } ?: SsFrame.FIT,
            paper = PaperSize.entries.firstOrNull { it.name == platform.loadSetting(KEY_PAPER) } ?: PaperSize.LETTER,
            strokeScale = platform.loadSetting(KEY_STROKE_SCALE)?.toFloatOrNull()
                ?.coerceIn(RenderConfig.MIN_STROKE_SCALE.toFloat(), RenderConfig.MAX_STROKE_SCALE.toFloat()) ?: 1f,
            columnScale = platform.loadSetting(KEY_COLUMN_SCALE)?.toFloatOrNull()
                ?.coerceIn(SsPageLayout.MIN_COLUMN_SCALE.toFloat(), SsPageLayout.MAX_COLUMN_SCALE.toFloat()) ?: 1f,
            capsules = platform.loadSetting(KEY_CAPSULES) != "false", // on unless turned off
            captionLatin = platform.loadSetting(KEY_CAP_LATIN) == "true",
            captionPona = platform.loadSetting(KEY_CAP_PONA) == "true",
            captionEnglish = platform.loadSetting(KEY_CAP_ENGLISH) == "true",
        ),
    )
    /** The screen state. */
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** The reader's tapped layout variant per sentence; cleared whenever the toki pona changes. */
    val sitelenSitelenChoices = mutableStateMapOf<Pair<Int, Int>, Int>()

    /** Each English caption's original English sentence, when the user wrote English. */
    private var originalEnglish: Map<String, String> = emptyMap()

    /** The pending (debounced) translation, canceled when the input changes. */
    private var translateJob: Job? = null
    /** The sitelen sitelen layout job in progress. */
    private var documentJob: Job? = null

    init {
        viewModelScope.launch {
            val glyphs = withContext(Dispatchers.Default) { loadGlyphs() }
            _state.update { it.copy(sitelenSitelenGlyphs = glyphs) }
            if (glyphs != null) migrateColorSets(glyphs)
            refreshDocument()
        }
    }

    // ------------------------------------------------------------------ user actions

    /** The text box changed: translate after a short pause, so typing quickly only translates the final text. */
    fun onInputChange(text: String) {
        _state.update { it.copy(input = text) }
        scheduleTranslation(DEBOUNCE_MS)
    }

    /** What the box held before the last swap, and what the swap put in, so swapping back can restore it. */
    private var beforeSwap: Pair<String, String>? = null

    /**
     * Flip the direction; the translation becomes the new input so you can keep going back and forth.
     * Swapping straight back restores what you originally wrote (not a translation of the translation);
     * once you edit the text, a swap uses the new translation again.
     */
    fun onSwapDirection() {
        _state.update { current ->
            val flipped = if (current.direction == Direction.EN_TO_TP) Direction.TP_TO_EN else Direction.EN_TO_TP
            val undo = beforeSwap
            val newInput = when {
                undo != null && current.input == undo.second -> undo.first.also { beforeSwap = null }
                !current.hasGlyphs && current.result != null -> current.result.output.also { beforeSwap = current.input to it }
                else -> current.input
            }
            current.copy(direction = flipped, input = newInput)
        }
        scheduleTranslation(0)
    }

    /** Shows the toki pona as Latin, sitelen pona or sitelen sitelen. */
    fun onGlyphStyleChange(style: GlyphStyle) {
        _state.update { it.copy(glyphStyle = style) }
        refreshDocument()
    }

    /** Whether a sent glyph message also includes the Latin text. */
    fun onIncludeLatinChange(include: Boolean) = _state.update { it.copy(includeLatin = include) }

    /** Crops sitelen sitelen pages to the drawing, or shows the whole page; remembered for next time. */
    fun onFrameChange(frame: SsFrame) {
        _state.update { it.copy(frame = frame) }
        platform.saveSetting(KEY_FRAME, frame.name)
    }

    /** Letter or A4 pages for sitelen sitelen, on screen and in the picture sent; remembered for next time. */
    fun onPaperChange(paper: PaperSize) {
        _state.update { it.copy(paper = paper) }
        platform.saveSetting(KEY_PAPER, paper.name)
    }

    /** Makes sitelen sitelen columns wider or thinner (a share of the default width); remembered for next time. */
    fun onColumnScaleChange(scale: Float) {
        val clampedScale = scale.coerceIn(SsPageLayout.MIN_COLUMN_SCALE.toFloat(), SsPageLayout.MAX_COLUMN_SCALE.toFloat())
        _state.update { it.copy(columnScale = clampedScale) }
        platform.saveSetting(KEY_COLUMN_SCALE, "$clampedScale")
    }

    /** Makes sitelen sitelen lines thinner or thicker (a share of the default); remembered for next time. */
    fun onStrokeScaleChange(scale: Float) {
        val clampedScale = scale.coerceIn(RenderConfig.MIN_STROKE_SCALE.toFloat(), RenderConfig.MAX_STROKE_SCALE.toFloat())
        _state.update { it.copy(strokeScale = clampedScale) }
        platform.saveSetting(KEY_STROKE_SCALE, "$clampedScale")
    }

    /** Which captions go under each sitelen sitelen sentence; remembered for next time. */
    fun onCaptionsChange(latin: Boolean, pona: Boolean, english: Boolean) {
        _state.update { it.copy(captionLatin = latin, captionPona = pona, captionEnglish = english) }
        platform.saveSetting(KEY_CAP_LATIN, "$latin"); platform.saveSetting(KEY_CAP_PONA, "$pona"); platform.saveSetting(KEY_CAP_ENGLISH, "$english")
    }

    /** Spells out words with no glyph in a capsule, or in a cloud when false; remembered for next time. */
    fun onCapsulesChange(capsules: Boolean) {
        _state.update { it.copy(capsules = capsules) }
        platform.saveSetting(KEY_CAPSULES, "$capsules")
        refreshDocument() // the drawings are cached per document, so make a new one
    }

    // ------------------------------------------------------------------ color sets

    /** Draws sitelen sitelen with the color set [id], or in black and white when null; remembered for next time. */
    fun onColorSetSelect(id: String?) {
        val known = id?.takeIf { wanted -> _state.value.colorSets.any { it.id == wanted } }
        _state.update { it.copy(colorSetId = known) }
        platform.saveSetting(KEY_COLOR_SET, known.orEmpty())
    }

    /** Opens (true) or closes (false) the help, at its list of topics. */
    fun onHelpOpen(open: Boolean) = _state.update { it.copy(helpOpen = open, helpTopic = null) }

    /** Shows help topic [id], or the list of topics when null. */
    fun onHelpTopic(id: String?) = _state.update { it.copy(helpTopic = id) }

    /** Opens (true) or closes (false) the coloring screen. */
    fun onColorEditorOpen(open: Boolean) = _state.update { it.copy(colorEditorOpen = open) }

    /** Makes an empty color set called [name], puts it in use and returns its id. */
    fun createColorSet(name: String): String = addColorSet(SsColorSet(name.trim()))

    /** Copies the set [id] as "[name]", puts the copy in use and returns its id (null if [id] is unknown). */
    fun duplicateColorSet(id: String, name: String): String? {
        val original = _state.value.colorSets.firstOrNull { it.id == id }?.set ?: return null
        return addColorSet(original.copy(name = name.trim()))
    }

    /** Renames the set [id]. */
    fun renameColorSet(id: String, name: String) = updateColorSet(id) { it.copy(name = name.trim()) }

    /** Deletes the set [id]; if it was in use, sitelen sitelen goes back to black and white. */
    fun deleteColorSet(id: String) {
        colorStore.delete(id)
        val wasInUse = _state.value.colorSetId == id
        _state.update { current -> current.copy(colorSets = current.colorSets.filter { it.id != id }, colorSetId = current.colorSetId.takeIf { it != id }) }
        if (wasInUse) platform.saveSetting(KEY_COLOR_SET, "")
    }

    /**
     * Pours [color] (0xAARRGGBB; null erases to white) into the glyph [symbolId] in the set [id], like a paint bucket:
     * the enclosed area at ([x], [y]) (fractions of the glyph's viewBox) takes the color. Does nothing until the
     * glyphs have loaded, or where there's no area to fill.
     */
    fun pourColor(id: String, symbolId: String, x: Double, y: Double, color: Long?) {
        val glyphs = _state.value.sitelenSitelenGlyphs ?: return
        updateColorSet(id) { it.pour(glyphs.bucket, symbolId, x, y, color) }
    }

    /** Turns color sets saved in the first format (whole shapes colored) into paint-bucket fills, and saves them. */
    private fun migrateColorSets(glyphs: SsGlyphs) {
        for (entry in _state.value.colorSets) {
            if (entry.set.shapeFills.isEmpty()) continue
            updateColorSet(entry.id) { it.migrate(glyphs, glyphs.bucket) }
        }
    }

    /** Keeps [color] (made with the color picker) at the front of the custom colors; remembered for next time. */
    fun addCustomColor(color: Long) {
        val colors = (listOf(color) + _state.value.customColors.filter { it != color }).take(MAX_CUSTOM_COLORS)
        _state.update { it.copy(customColors = colors) }
        platform.saveSetting(KEY_CUSTOM_COLORS, colors.joinToString(",") { SsColorMath.toHex(it) })
    }

    /** Turns every region of the glyph [symbolId] in the set [id] back to white. */
    fun clearGlyphFills(id: String, symbolId: String) = updateColorSet(id) { it.withoutFills(symbolId) }

    /** Saves a new [set], adds it to the list, puts it in use and returns its id. */
    private fun addColorSet(set: SsColorSet): String {
        val id = colorStore.save(set)
        _state.update { it.copy(colorSets = it.colorSets + SsColorSetStore.Entry(id, set)) }
        onColorSetSelect(id)
        return id
    }

    /** Applies [change] to the set [id], then saves it. */
    private fun updateColorSet(id: String, change: (SsColorSet) -> SsColorSet) {
        val entry = _state.value.colorSets.firstOrNull { it.id == id } ?: return
        val updated = change(entry.set)
        if (updated == entry.set) return
        colorStore.save(updated, id)
        _state.update { current -> current.copy(colorSets = current.colorSets.map { if (it.id == id) SsColorSetStore.Entry(id, updated) else it }) }
    }

    /** English caption for one toki pona sentence: the user's own English if they wrote it, else a translation. */
    fun englishCaption(tokiPona: String): String =
        originalEnglish[captionKey(tokiPona)] ?: tokiPonaToEnglish.translate(tokiPona).output

    /** Text to send or copy: exactly the Latin in the Latin view; otherwise sitelen pona, plus Latin if asked. */
    fun messageToSend(): String {
        val currentState = _state.value
        if (currentState.glyphStyle == GlyphStyle.LATIN) return currentState.tokiPona
        val glyphs = SitelenPona.encode(currentState.tokiPona)
        return if (currentState.includeLatin) "$glyphs\n\n${currentState.tokiPona}" else glyphs
    }

    /** The backing flow for [exportRequests]. */
    private val _exportRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)

    /**
     * Send (false) / Copy (true) requests. The screen answers each by calling [export] with a picture
     * builder, since building the picture needs UI objects (fonts, text measurer). Buttons and automated
     * runs (Witness Tests) both go through [requestExport].
     */
    val exportRequests: SharedFlow<Boolean> = _exportRequests.asSharedFlow()

    /** Asks the screen to send ([copy] = false) or copy the current view; ignored while an export is running. */
    fun requestExport(copy: Boolean) {
        if (!_state.value.exporting) _exportRequests.tryEmit(copy)
    }

    /**
     * Sends or copies the glyph view. [renderPicture] builds the PNG (null for the Latin view); it runs on
     * a background thread, so it must only use values captured when the button was tapped.
     */
    fun export(copy: Boolean, renderPicture: () -> ByteArray?) {
        if (_state.value.exporting) return
        val message = messageToSend()
        viewModelScope.launch {
            _state.update { it.copy(exporting = true, status = "Preparing…") }
            val png = withContext(Dispatchers.Default) { runCatching { renderPicture() }.getOrNull() }
            // the platform side (clipboard, share sheet, disk) can fail: report it instead of crashing
            val status = runCatching {
                when {
                    png != null && copy -> platform.copyImage(png, message)
                    png != null -> platform.shareImage(png, message)
                    copy -> platform.copyText(message)
                    else -> platform.shareText(message)
                }
            }.getOrElse { "Couldn't ${if (copy) "copy" else "share"} (${it::class.simpleName})" }
            _state.update { it.copy(exporting = false, status = status) }
        }
    }

    // ------------------------------------------------------------------ work

    /** Translates the current input after [delayMillis], replacing any pending translation. */
    private fun scheduleTranslation(delayMillis: Long) {
        translateJob?.cancel()
        val input = _state.value.input
        val direction = _state.value.direction
        translateJob = viewModelScope.launch {
            if (delayMillis > 0) delay(delayMillis)
            if (!dictionary.await()) {
                _state.update { it.copy(status = "Couldn't load the dictionary") }
                return@launch
            }
            val translation = withContext(Dispatchers.Default) { translate(input, direction) }
            val previousTokiPona = _state.value.tokiPona
            originalEnglish = translation.originalEnglish
            _state.update {
                it.copy(
                    effective = translation.effective, autoSwitched = translation.autoSwitched, hasGlyphs = translation.hasGlyphs,
                    sourceText = translation.sourceText, result = translation.result, tokiPona = translation.tokiPona,
                )
            }
            if (translation.tokiPona != previousTokiPona) {
                sitelenSitelenChoices.clear()
                refreshDocument()
            }
        }
    }

    /** The result of [translate], applied to the state in one update. */
    private class Translated(
        /** Direction used. */
        val effective: Direction,
        /** See [UiState.autoSwitched]. */
        val autoSwitched: Boolean,
        /** See [UiState.hasGlyphs]. */
        val hasGlyphs: Boolean,
        /** See [UiState.sourceText]. */
        val sourceText: String,
        /** See [UiState.result]. */
        val result: Translation?,
        /** See [UiState.tokiPona]. */
        val tokiPona: String,
        /** See [englishBySentence]. */
        val originalEnglish: Map<String, String>,
    )

    /**
     * Translates [rawInput]: decodes glyphs, picks the direction (switching if the text is in the other language) and runs the translator.
     */
    private fun translate(rawInput: String, direction: Direction): Translated {
        val input = normalizeSpaces(rawInput) // pasted text can carry no-break or zero-width spaces
        // A pasted glyph message is always toki pona, whatever the toggle says.
        val hasGlyphs = SitelenPona.containsGlyphs(input)
        // Translate in the direction the text is actually written in, whatever the toggle says.
        val autoSwitched = !hasGlyphs && input.isNotBlank() && when (direction) {
            Direction.TP_TO_EN -> LanguageGuess.looksLikeEnglish(input)
            Direction.EN_TO_TP -> LanguageGuess.looksLikeTokiPona(input) && input.trim().contains(' ')
        }
        val effective = when {
            hasGlyphs -> Direction.TP_TO_EN
            autoSwitched -> if (direction == Direction.EN_TO_TP) Direction.TP_TO_EN else Direction.EN_TO_TP
            else -> direction
        }
        val source = if (hasGlyphs) SitelenPona.decode(input) else input
        val result = if (source.isBlank()) null else runCatching {
            if (effective == Direction.TP_TO_EN) tokiPonaToEnglish.translate(source) else englishToTokiPona.translate(source)
        }.getOrElse { Translation("Couldn't translate this text (${it::class.simpleName}).") } // never crash the app
        val tokiPona = if (effective == Direction.TP_TO_EN) source.trim() else result?.output.orEmpty()
        val original = if (effective == Direction.TP_TO_EN) emptyMap() else englishBySentence(result?.sources.orEmpty())
        return Translated(effective, autoSwitched, hasGlyphs, source, result, tokiPona, original)
    }

    /** Rebuilds the sitelen sitelen layouts when the text, the view or the glyphs change. */
    private fun refreshDocument() {
        documentJob?.cancel()
        val currentState = _state.value
        val glyphs = currentState.sitelenSitelenGlyphs
        if (currentState.glyphStyle != GlyphStyle.SITELEN_SITELEN || glyphs == null || currentState.tokiPona.isBlank()) {
            _state.update { it.copy(sitelenSitelenDocument = null) }
            return
        }
        val text = currentState.tokiPona
        val config = RenderConfig.DEFAULT.copy(capsules = currentState.capsules)
        documentJob = viewModelScope.launch {
            val document = withContext(Dispatchers.Default) { runCatching { glyphs.document(text, config = config) }.getOrNull() }
            _state.update { if (it.tokiPona == text) it.copy(sitelenSitelenDocument = document) else it }
        }
    }

    /** Loads the dictionary files; false if they could not be read. */
    @OptIn(ExperimentalResourceApi::class)
    private suspend fun loadDictionary(): Boolean =
        runCatching { Dictionary.load { Res.readBytes(it) } }.isSuccess

    /** Loads the sitelen sitelen sprites; null if they could not be read. */
    @OptIn(ExperimentalResourceApi::class)
    private suspend fun loadGlyphs(): SsGlyphs? =
        runCatching { SsGlyphs.parse(Res.readBytes("files/sitelen_sitelen.txt").decodeToString()) }.getOrNull()

    private companion object {
        /** Pause after the last keystroke before translating. */
        const val DEBOUNCE_MS = 150L
        /** Setting key: sitelen sitelen frame. */
        const val KEY_FRAME = "ssFrame"
        /** Setting key: paper size. */
        const val KEY_PAPER = "ssPaper"
        /** Setting key: column width. */
        const val KEY_COLUMN_SCALE = "ssColumnScale"
        /** Setting key: line thickness. */
        const val KEY_STROKE_SCALE = "ssStrokeScale"
        /** Setting key: capsules (not clouds) around spelled-out words. */
        const val KEY_CAPSULES = "ssCapsules"
        /** Setting key: Latin captions. */
        const val KEY_CAP_LATIN = "capLatin"
        /** Setting key: sitelen pona captions. */
        const val KEY_CAP_PONA = "capPona"
        /** Setting key: English captions. */
        const val KEY_CAP_ENGLISH = "capEnglish"
        /** Setting key: the color set in use (empty for black and white). */
        const val KEY_COLOR_SET = "ssColorSet"
        /** Setting key: colors made with the color picker, as "#RRGGBB" codes, newest first. */
        const val KEY_CUSTOM_COLORS = "colorCustom"
    }
}

/** Normalizes a toki pona sentence for matching captions to the sentences they came from. */
internal fun captionKey(tokiPona: String) = tokiPona.lowercase().replace(NON_LETTERS_RE, " ").trim()

/**
 * Maps each toki pona sentence to the English sentence the user wrote. When one English sentence became
 * several toki pona sentences, the English goes under the last of them, so it reads after the whole group,
 * and the others get none (empty caption). A toki pona sentence that appears more than once keeps its first
 * English, unless that was empty.
 */
internal fun englishBySentence(sources: List<Pair<String, String>>): Map<String, String> {
    val map = HashMap<String, String>()
    for ((tokiPona, english) in sources) {
        val parts = SENTENCE_PART_RE.findAll(tokiPona).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
        parts.forEachIndexed { i, part ->
            val key = captionKey(part)
            if (i == parts.lastIndex) {
                if (map[key].isNullOrEmpty()) map[key] = english
            } else {
                map.getOrPut(key) { "" }
            }
        }
    }
    return map
}

// Patterns compiled once, not on every call.
/** Non-letter runs, for [captionKey]. */
private val NON_LETTERS_RE = Regex("[^a-z]+")
/** One sentence with any closing punctuation. */
private val SENTENCE_PART_RE = Regex("[^.!?#]+[.!?#]*")
