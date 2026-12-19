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

enum class Direction(val from: String, val to: String) {
    EN_TO_TP("English", "toki pona"),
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
    val autoSwitched: Boolean = false,
    val hasGlyphs: Boolean = false,
    /** The text that was translated (glyphs decoded to Latin). */
    val sourceText: String = "",
    val result: Translation? = null,
    /** The toki pona side, whichever way we translated. */
    val tokiPona: String = "",
    val glyphStyle: GlyphStyle = GlyphStyle.SITELEN_PONA,
    val includeLatin: Boolean = false,
    val frame: SsFrame = SsFrame.FIT,
    /** Page size for the sitelen sitelen pages and the picture sent. */
    val paper: PaperSize = PaperSize.LETTER,
    val captionLatin: Boolean = false,
    val captionPona: Boolean = false,
    val captionEnglish: Boolean = false,
    val ssGlyphs: SsGlyphs? = null,
    /** sitelen sitelen layout variants for [tokiPona]; null unless that view is showing. */
    val ssDoc: SsDocument? = null,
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
    private val tpToEn = TokiPonaToEnglish()
    private val enToTp = EnglishToTokiPona()

    /** The word data (see [Dictionary]): loaded once at start-up; translation waits for it. */
    private val dictionary: Deferred<Boolean> = viewModelScope.async(Dispatchers.Default) { loadDictionary() }

    private val _state = MutableStateFlow(
        UiState(
            frame = SsFrame.entries.firstOrNull { it.name == platform.loadSetting(KEY_FRAME) } ?: SsFrame.FIT,
            paper = PaperSize.entries.firstOrNull { it.name == platform.loadSetting(KEY_PAPER) } ?: PaperSize.LETTER,
            captionLatin = platform.loadSetting(KEY_CAP_LATIN) == "true",
            captionPona = platform.loadSetting(KEY_CAP_PONA) == "true",
            captionEnglish = platform.loadSetting(KEY_CAP_ENGLISH) == "true",
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** The reader's tapped layout variant per sentence; cleared whenever the toki pona changes. */
    val ssChoices = mutableStateMapOf<Pair<Int, Int>, Int>()

    /** Each English caption's original English sentence, when the user wrote English. */
    private var originalEnglish: Map<String, String> = emptyMap()

    private var translateJob: Job? = null
    private var documentJob: Job? = null

    init {
        viewModelScope.launch {
            val glyphs = withContext(Dispatchers.Default) { loadGlyphs() }
            _state.update { it.copy(ssGlyphs = glyphs) }
            refreshDocument()
        }
    }

    // ------------------------------------------------------------------ user actions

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

    fun onGlyphStyleChange(style: GlyphStyle) {
        _state.update { it.copy(glyphStyle = style) }
        refreshDocument()
    }

    fun onIncludeLatinChange(include: Boolean) = _state.update { it.copy(includeLatin = include) }

    fun onFrameChange(frame: SsFrame) {
        _state.update { it.copy(frame = frame) }
        platform.saveSetting(KEY_FRAME, frame.name)
    }

    fun onPaperChange(paper: PaperSize) {
        _state.update { it.copy(paper = paper) }
        platform.saveSetting(KEY_PAPER, paper.name)
    }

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

    private val _exportRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)

    /**
     * Send (false) / Copy (true) requests. The screen answers each by calling [export] with a picture
     * builder, since building the picture needs UI objects (fonts, text measurer). Buttons and automated
     * runs (Witness Tests) both go through [requestExport].
     */
    val exportRequests: SharedFlow<Boolean> = _exportRequests.asSharedFlow()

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

    private class Translated(
        val effective: Direction, val autoSwitched: Boolean, val hasGlyphs: Boolean, val sourceText: String,
        val result: Translation?, val tokiPona: String, val originalEnglish: Map<String, String>,
    )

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

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun loadDictionary(): Boolean =
        runCatching { Dictionary.load { Res.readBytes(it) } }.isSuccess

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun loadGlyphs(): SsGlyphs? =
        runCatching { SsGlyphs.parse(Res.readBytes("files/sitelen_sitelen.txt").decodeToString()) }.getOrNull()

    private companion object {
        /** Pause after the last keystroke before translating. */
        const val DEBOUNCE_MS = 150L
        const val KEY_FRAME = "ssFrame"
        const val KEY_PAPER = "ssPaper"
        const val KEY_CAP_LATIN = "capLatin"
        const val KEY_CAP_PONA = "capPona"
        const val KEY_CAP_ENGLISH = "capEnglish"
    }
}

/** Normalizes a toki pona sentence for matching captions to the sentences they came from. */
internal fun captionKey(tp: String) = tp.lowercase().replace(NON_LETTERS_RE, " ").trim()

/**
 * Maps each toki pona sentence to the English sentence the user wrote. When one English sentence became
 * several toki pona sentences, the English goes under the first and the rest get none (empty caption).
 */
internal fun englishBySentence(sources: List<Pair<String, String>>): Map<String, String> {
    val map = HashMap<String, String>()
    for ((tp, en) in sources) {
        val parts = SENTENCE_PART_RE.findAll(tp).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
        parts.forEachIndexed { i, part -> map.getOrPut(captionKey(part)) { if (i == 0) en else "" } }
    }
    return map
}

// Patterns compiled once, not on every call.
private val NON_LETTERS_RE = Regex("[^a-z]+")
private val SENTENCE_PART_RE = Regex("[^.!?#]+[.!?#]*")
