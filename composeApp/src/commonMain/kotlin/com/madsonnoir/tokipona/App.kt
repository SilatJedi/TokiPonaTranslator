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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.madsonnoir.tokipona.core.EnglishToTokiPona
import com.madsonnoir.tokipona.core.LanguageGuess
import com.madsonnoir.tokipona.core.TokiPonaToEnglish
import com.madsonnoir.tokipona.core.Translation
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.GlyphText
import com.madsonnoir.tokipona.glyphs.SitelenPona
import com.madsonnoir.tokipona.glyphs.SitelenPonaImage
import com.madsonnoir.tokipona.glyphs.SitelenSitelen
import com.madsonnoir.tokipona.glyphs.SsCaptions
import com.madsonnoir.tokipona.glyphs.rememberSitelenPonaFont
import com.madsonnoir.tokipona.glyphs.rememberSsDocument
import com.madsonnoir.tokipona.glyphs.rememberSsGlyphs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.ssLayout


enum class Direction(val from: String, val to: String) {
    EN_TO_TP("English", "toki pona"),
    TP_TO_EN("toki pona", "English"),
}

private val Scheme = darkColorScheme(
    primary = Color(0xFFE8B4FF),
    secondary = Color(0xFFB4E1FF),
    background = Color(0xFF121016),
    surface = Color(0xFF1C1922),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    MaterialTheme(colorScheme = Scheme) {
        val tpToEn = remember { TokiPonaToEnglish() }
        val enToTp = remember { EnglishToTokiPona() }
        val font = rememberSitelenPonaFont()
        val ssGlyphs = rememberSsGlyphs()
        val clipboard = LocalClipboardManager.current
        val textMeasurer = rememberTextMeasurer()

        var direction by remember { mutableStateOf(Direction.EN_TO_TP) }
        var input by remember { mutableStateOf("") }
        var glyphStyle by remember { mutableStateOf(GlyphStyle.SITELEN_PONA) }
        var includeLatin by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("") }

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
        val sourceText = if (hasGlyphs) SitelenPona.decode(input) else input

        val result: Translation? = remember(sourceText, effective) {
            if (sourceText.isBlank()) null
            // a translation bug must never take the app down: show what failed instead
            else runCatching {
                if (effective == Direction.TP_TO_EN) tpToEn.translate(sourceText) else enToTp.translate(sourceText)
            }.getOrElse { Translation("Couldn't translate this text (${it::class.simpleName}).") }
        }
        val tokiPona = if (effective == Direction.TP_TO_EN) sourceText.trim() else result?.output.orEmpty()
        // sitelen sitelen: layout variants per sentence, and the reader's tapped choices (reset when the text changes)
        val ssDoc = rememberSsDocument(if (glyphStyle == GlyphStyle.SITELEN_SITELEN) tokiPona else "", ssGlyphs)
        val ssChoices = remember(tokiPona) { mutableStateMapOf<Pair<Int, Int>, Int>() }
        // remembered between launches
        var capLatin by remember { mutableStateOf(loadSetting("capLatin") == "true") }
        var capPona by remember { mutableStateOf(loadSetting("capPona") == "true") }
        var capEnglish by remember { mutableStateOf(loadSetting("capEnglish") == "true") }
        // English captions: the user's own English when they wrote English, else translate the toki pona back
        val originalEnglish = remember(result, effective) {
            if (effective == Direction.TP_TO_EN) emptyMap()
            else englishBySentence(result?.sources.orEmpty())
        }
        val ssCaptions = remember(textMeasurer, font, capLatin, capPona, capEnglish, originalEnglish) {
            SsCaptions(textMeasurer, font, capLatin, capPona, capEnglish) { tp ->
                originalEnglish[captionKey(tp)] ?: tpToEn.translate(tp).output
            }
        }
        var ssFrame by remember {
            mutableStateOf(SsFrame.entries.firstOrNull { it.name == loadSetting("ssFrame") } ?: SsFrame.FIT)
        }

        /** The glyph view as a picture (both scripts), or null for the Latin view / before fonts load. */
        fun pictureToSend(): ByteArray? {
            val ss = ssGlyphs
            val pona = font
            return when {
                glyphStyle == GlyphStyle.SITELEN_SITELEN && ss != null ->
                    (ssDoc ?: ss.document(tokiPona)).let { doc -> ssLayout(doc.paragraphs(ssChoices.toMap()), PaperSize.LETTER, ssCaptions) }
                        .takeIf { it.isNotEmpty() }?.let { encodePng(SitelenSitelen.toPagesImage(it, ss, ssFrame, ssCaptions)) }
                glyphStyle == GlyphStyle.SITELEN_PONA && pona != null ->
                    encodePng(SitelenPonaImage.render(tokiPona, pona, textMeasurer))
                else -> null
            }
        }

        fun messageToSend(): String {
            // Latin view: copy/send exactly what's shown
            if (glyphStyle == GlyphStyle.LATIN) return tokiPona
            val glyphs = SitelenPona.encode(tokiPona)
            return if (includeLatin) "$glyphs\n\n$tokiPona" else glyphs
        }

        Scaffold(
            topBar = { TopAppBar(title = { Text("toki pona translator") }) },
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // direction
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(effective.from, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = {
                        direction = if (direction == Direction.EN_TO_TP) Direction.TP_TO_EN else Direction.EN_TO_TP
                        if (!hasGlyphs && result != null) input = result.output
                    }) { Icon(Icons.Default.SwapHoriz, contentDescription = "Swap direction") }
                    Text(effective.to, style = MaterialTheme.typography.titleMedium)
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = {
                        Text(if (effective == Direction.EN_TO_TP) "Type English" else "Type or paste toki pona (Latin or glyphs)")
                    },
                )
                if (autoSwitched) {
                    Text(
                        "Looks like ${effective.from}, so translating to ${effective.to}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                if (hasGlyphs) {
                    Text(
                        "Glyph message detected, read as: $sourceText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                // translation
                if (result != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(effective.to, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(result.output, style = MaterialTheme.typography.titleLarge)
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
                if (tokiPona.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlyphStyle.entries.forEach { s ->
                            FilterChip(
                                selected = glyphStyle == s,
                                onClick = { glyphStyle = s },
                                enabled = s.available,
                                label = { Text(if (s.available) s.label else "${s.label} (soon)") },
                            )
                        }
                    }
                    Card {
                        Column(Modifier.padding(16.dp).fillMaxWidth()) {
                            GlyphText(tokiPona, glyphStyle, font, ssGlyphs, ssDoc, ssChoices, ssFrame, { ssFrame = it; saveSetting("ssFrame", it.name) },
                                ssCaptions, { l, p, e ->
                                    capLatin = l; capPona = p; capEnglish = e
                                    saveSetting("capLatin", "$l"); saveSetting("capPona", "$p"); saveSetting("capEnglish", "$e")
                                })
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = {
                            // the picture can't be pasted back into the app, so the sitelen pona text rides along
                            val png = pictureToSend()
                            status = if (png != null) shareImage(png, messageToSend()) else shareText(messageToSend())
                        }) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (glyphStyle == GlyphStyle.LATIN) "Send text" else "Send picture")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = {
                            val png = pictureToSend()
                            status = if (png != null) {
                                copyImage(png, messageToSend())
                            } else {
                                clipboard.setText(AnnotatedString(messageToSend()))
                                "Copied"
                            }
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                    if (glyphStyle != GlyphStyle.LATIN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = includeLatin, onCheckedChange = { includeLatin = it })
                            Spacer(Modifier.width(8.dp))
                            Text("Also include Latin toki pona", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                    if (glyphStyle != GlyphStyle.LATIN) {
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

/** Normalizes a toki pona sentence for matching captions to the sentences they came from. */
private fun captionKey(tp: String) = tp.lowercase().replace(NON_LETTERS_RE, " ").trim()

/**
 * Maps each toki pona sentence to the English sentence the user wrote. When one English sentence became
 * several toki pona sentences, the English goes under the first and the rest get none (empty caption).
 */
private fun englishBySentence(sources: List<Pair<String, String>>): Map<String, String> {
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
