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
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsDocument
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
    /** Page size and orientation for the sitelen sitelen pages and the picture sent. */
    val paper: PaperSize = PaperSize.LETTER,
    /** Caption sitelen sitelen sentences in Latin letters. */
    val captionLatin: Boolean = false,
    /** Caption them in sitelen pona. */
    val captionPona: Boolean = false,
    /** Caption them with the English. */
    val captionEnglish: Boolean = false,
    /** The sitelen sitelen sprites, once loaded. */
    val ssGlyphs: SsGlyphs? = null,
    /** sitelen sitelen layout variants for [tokiPona]; null unless that view is showing. */
    val ssDoc: SsDocument? = null,
    /** A short message for the user (load errors, copy done...), or empty. */
    val status: String = "",
    /** A picture is being built for sending or copying. */
    val exporting: Boolean = false,
)

/**
 * Owns the translator screen's state and does the work off the main thread: language detection and
 * translation (debounced while typing), sitelen sitelen layout, settings, and picture export.
 */
/** [platform]: the OS services (sharing, clipboard, settings); tests pass a fake. */
class TranslatorViewModel(private val platform: PlatformServices = SystemPlatform) : ViewModel() {
    /** Whether to offer Send: only where there's a share sheet (see [PlatformServices.canShare]). */
    val canShare: Boolean get() = platform.canShare

    /** The toki pona -> English translator. */
    private val tpToEn = TokiPonaToEnglish()
    /** The English -> toki pona translator. */
    private val enToTp = EnglishToTokiPona()

    /** The word data (see [Dictionary]): loaded once at start-up; translation waits for it. */
    private val dictionary: Deferred<Boolean> = viewModelScope.async(Dispatchers.Default) { loadDictionary() }

    /** The backing state for [state]. */
    private val _state = MutableStateFlow(
        UiState(
            frame = SsFrame.entries.firstOrNull { it.name == platform.loadSetting(KEY_FRAME) } ?: SsFrame.FIT,
            paper = PaperSize.entries.firstOrNull { it.name == platform.loadSetting(KEY_PAPER) } ?: PaperSize.LETTER,
            strokeScale = platform.loadSetting(KEY_STROKE_SCALE)?.toFloatOrNull()
                ?.coerceIn(RenderConfig.MIN_STROKE_SCALE.toFloat(), RenderConfig.MAX_STROKE_SCALE.toFloat()) ?: 1f,
            columnScale = platform.loadSetting(KEY_COLUMN_SCALE)?.toFloatOrNull()
                ?.coerceIn(SsPageLayout.MIN_COLUMN_SCALE.toFloat(), SsPageLayout.MAX_COLUMN_SCALE.toFloat()) ?: 1f,
            captionLatin = platform.loadSetting(KEY_CAP_LATIN) == "true",
            captionPona = platform.loadSetting(KEY_CAP_PONA) == "true",
            captionEnglish = platform.loadSetting(KEY_CAP_ENGLISH) == "true",
        ),
    )
    /** The screen state. */
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** The reader's tapped layout variant per sentence; cleared whenever the toki pona changes. */
    val ssChoices = mutableStateMapOf<Pair<Int, Int>, Int>()

    /** Each English caption's original English sentence, when the user wrote English. */
    private var originalEnglish: Map<String, String> = emptyMap()

    /** The pending (debounced) translation, cancelled when the input changes. */
    private var translateJob: Job? = null
    /** The sitelen sitelen layout job in progress. */
    private var documentJob: Job? = null

    init {
        viewModelScope.launch {
            val glyphs = withContext(Dispatchers.Default) { loadGlyphs() }
            _state.update { it.copy(ssGlyphs = glyphs) }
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
        _state.update { s ->
            val flipped = if (s.direction == Direction.EN_TO_TP) Direction.TP_TO_EN else Direction.EN_TO_TP
            val undo = beforeSwap
            val newInput = when {
                undo != null && s.input == undo.second -> undo.first.also { beforeSwap = null }
                !s.hasGlyphs && s.result != null -> s.result.output.also { beforeSwap = s.input to it }
                else -> s.input
            }
            s.copy(direction = flipped, input = newInput)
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
        val s = scale.coerceIn(SsPageLayout.MIN_COLUMN_SCALE.toFloat(), SsPageLayout.MAX_COLUMN_SCALE.toFloat())
        _state.update { it.copy(columnScale = s) }
        platform.saveSetting(KEY_COLUMN_SCALE, "$s")
    }

    /** Makes sitelen sitelen lines thinner or thicker (a share of the default); remembered for next time. */
    fun onStrokeScaleChange(scale: Float) {
        val s = scale.coerceIn(RenderConfig.MIN_STROKE_SCALE.toFloat(), RenderConfig.MAX_STROKE_SCALE.toFloat())
        _state.update { it.copy(strokeScale = s) }
        platform.saveSetting(KEY_STROKE_SCALE, "$s")
    }

    /** Which captions go under each sitelen sitelen sentence; remembered for next time. */
    fun onCaptionsChange(latin: Boolean, pona: Boolean, english: Boolean) {
        _state.update { it.copy(captionLatin = latin, captionPona = pona, captionEnglish = english) }
        platform.saveSetting(KEY_CAP_LATIN, "$latin"); platform.saveSetting(KEY_CAP_PONA, "$pona"); platform.saveSetting(KEY_CAP_ENGLISH, "$english")
    }

    /** English caption for one toki pona sentence: the user's own English if they wrote it, else a translation. */
    fun englishCaption(tokiPona: String): String =
        originalEnglish[captionKey(tokiPona)] ?: tpToEn.translate(tokiPona).output

    /** Text to send or copy: exactly the Latin in the Latin view; otherwise sitelen pona, plus Latin if asked. */
    fun messageToSend(): String {
        val s = _state.value
        if (s.glyphStyle == GlyphStyle.LATIN) return s.tokiPona
        val glyphs = SitelenPona.encode(s.tokiPona)
        return if (s.includeLatin) "$glyphs\n\n${s.tokiPona}" else glyphs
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

    /** Translates the current input after [delayMs], replacing any pending translation. */
    private fun scheduleTranslation(delayMs: Long) {
        translateJob?.cancel()
        val input = _state.value.input
        val direction = _state.value.direction
        translateJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            if (!dictionary.await()) {
                _state.update { it.copy(status = "Couldn't load the dictionary") }
                return@launch
            }
            val t = withContext(Dispatchers.Default) { translate(input, direction) }
            val previousTokiPona = _state.value.tokiPona
            originalEnglish = t.originalEnglish
            _state.update {
                it.copy(
                    effective = t.effective, autoSwitched = t.autoSwitched, hasGlyphs = t.hasGlyphs,
                    sourceText = t.sourceText, result = t.result, tokiPona = t.tokiPona,
                )
            }
            if (t.tokiPona != previousTokiPona) {
                ssChoices.clear()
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
            if (effective == Direction.TP_TO_EN) tpToEn.translate(source) else enToTp.translate(source)
        }.getOrElse { Translation("Couldn't translate this text (${it::class.simpleName}).") } // never crash the app
        val tokiPona = if (effective == Direction.TP_TO_EN) source.trim() else result?.output.orEmpty()
        val original = if (effective == Direction.TP_TO_EN) emptyMap() else englishBySentence(result?.sources.orEmpty())
        return Translated(effective, autoSwitched, hasGlyphs, source, result, tokiPona, original)
    }

    /** Rebuilds the sitelen sitelen layouts when the text, the view or the glyphs change. */
    private fun refreshDocument() {
        documentJob?.cancel()
        val s = _state.value
        val glyphs = s.ssGlyphs
        if (s.glyphStyle != GlyphStyle.SITELEN_SITELEN || glyphs == null || s.tokiPona.isBlank()) {
            _state.update { it.copy(ssDoc = null) }
            return
        }
        val text = s.tokiPona
        documentJob = viewModelScope.launch {
            val doc = withContext(Dispatchers.Default) { runCatching { glyphs.document(text) }.getOrNull() }
            _state.update { if (it.tokiPona == text) it.copy(ssDoc = doc) else it }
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
        /** Setting key: Latin captions. */
        const val KEY_CAP_LATIN = "capLatin"
        /** Setting key: sitelen pona captions. */
        const val KEY_CAP_PONA = "capPona"
        /** Setting key: English captions. */
        const val KEY_CAP_ENGLISH = "capEnglish"
    }
}

/** Normalizes a toki pona sentence for matching captions to the sentences they came from. */
internal fun captionKey(tp: String) = tp.lowercase().replace(NON_LETTERS_RE, " ").trim()

/**
 * Maps each toki pona sentence to the English sentence the user wrote. When one English sentence became
 * several toki pona sentences, the English goes under the last of them, so it reads after the whole group,
 * and the others get none (empty caption). A toki pona sentence that appears more than once keeps its first
 * English, unless that was empty.
 */
internal fun englishBySentence(sources: List<Pair<String, String>>): Map<String, String> {
    val map = HashMap<String, String>()
    for ((tp, en) in sources) {
        val parts = SENTENCE_PART_RE.findAll(tp).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
        parts.forEachIndexed { i, part ->
            val key = captionKey(part)
            if (i == parts.lastIndex) {
                if (map[key].isNullOrEmpty()) map[key] = en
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
