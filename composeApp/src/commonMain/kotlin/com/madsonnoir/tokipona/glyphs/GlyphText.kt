package com.madsonnoir.tokipona.glyphs

import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsDocument
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.madsonnoir.tokipona.fontFamilyFromBytes
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * How the toki pona side is shown. [shortLabel] is used where there's no room for [label]; [available] = false would
 * hide a style that can't be drawn on this platform.
 */
enum class GlyphStyle(val label: String, val shortLabel: String, val available: Boolean) {
    /** Plain Latin letters. */
    LATIN("Latin", "Latin", true),
    /** sitelen pona glyphs from the font. */
    SITELEN_PONA("sitelen pona", "pona", true),
    /** sitelen sitelen drawings. */
    SITELEN_SITELEN("sitelen sitelen", "sitelen", true),
}

/** Loads composeResources/files/sitelen_pona.otf if present; null if the font hasn't been added. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun rememberSitelenPonaFont(): FontFamily? {
    var family by remember { mutableStateOf<FontFamily?>(null) }
    LaunchedEffect(Unit) {
        family = runCatching { fontFamilyFromBytes(Res.readBytes("files/sitelen_pona.otf")) }.getOrNull()
    }
    return family
}

/**
 * Shows [tokiPona] in [style]: Latin text, sitelen pona with [font] (or a note while it loads), or the sitelen
 * sitelen pages with their frame, paper and caption controls (left out when [sitelenSitelenShowOptions] is false; [sitelenSitelenFitToSpace] fits one page at a time into [modifier]'s bounded box). The ss* parameters are the sitelen sitelen state, owned
 * by the ViewModel.
 */
@Composable
fun GlyphText(
    tokiPona: String,
    style: GlyphStyle,
    font: FontFamily?,
    sitelenSitelenGlyphs: SsGlyphs?,
    sitelenSitelenDocument: SsDocument? = null,
    sitelenSitelenChoices: MutableMap<Pair<Int, Int>, Int> = remember(tokiPona) { mutableStateMapOf() },
    sitelenSitelenFrame: SsFrame = SsFrame.FIT,
    onSsFrameChange: (SsFrame) -> Unit = {},
    sitelenSitelenCaptions: SsCaptions? = null,
    onSsCaptionsChange: (Boolean, Boolean, Boolean) -> Unit = { _, _, _ -> },
    sitelenSitelenPaper: PaperSize = PaperSize.LETTER,
    onSsPaperChange: (PaperSize) -> Unit = {},
    sitelenSitelenShowOptions: Boolean = true,
    sitelenSitelenFitToSpace: Boolean = false,
    sitelenSitelenColumnScale: Float = 1f,
    onSsColumnScaleChange: (Float) -> Unit = {},
    sitelenSitelenStrokeScale: Float = 1f,
    onSsStrokeScaleChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    when {
        tokiPona.isBlank() -> Unit
        style == GlyphStyle.SITELEN_PONA && font != null ->
            Text(SitelenPona.encode(tokiPona), fontFamily = font, fontSize = 40.sp, lineHeight = 52.sp)
        style == GlyphStyle.SITELEN_PONA -> Column {
            Text(tokiPona, style = MaterialTheme.typography.titleLarge)
            Text(
                "sitelen pona font not bundled yet - add composeResources/files/sitelen_pona.otf",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        style == GlyphStyle.SITELEN_SITELEN -> SitelenSitelenView(
            tokiPona, sitelenSitelenGlyphs, sitelenSitelenDocument, sitelenSitelenChoices, sitelenSitelenFrame, onSsFrameChange, sitelenSitelenCaptions, onSsCaptionsChange,
            modifier = modifier, paper = sitelenSitelenPaper, onPaperChange = onSsPaperChange,
            showOptions = sitelenSitelenShowOptions, fitToSpace = sitelenSitelenFitToSpace,
            columnScale = sitelenSitelenColumnScale, onColumnScaleChange = onSsColumnScaleChange,
            strokeScale = sitelenSitelenStrokeScale, onStrokeScaleChange = onSsStrokeScaleChange,
        )
        else -> Text(tokiPona, style = MaterialTheme.typography.titleLarge)
    }
}
