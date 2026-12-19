package com.madsonnoir.tokipona.glyphs

import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsDocument
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

enum class GlyphStyle(val label: String, val available: Boolean) {
    LATIN("Latin", true),
    SITELEN_PONA("sitelen pona", true),
    SITELEN_SITELEN("sitelen sitelen", true),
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

@Composable
fun GlyphText(
    tokiPona: String,
    style: GlyphStyle,
    font: FontFamily?,
    ssGlyphs: SsGlyphs?,
    ssDoc: SsDocument? = null,
    ssChoices: MutableMap<Pair<Int, Int>, Int> = remember(tokiPona) { mutableStateMapOf() },
    ssFrame: SsFrame = SsFrame.FIT,
    onSsFrameChange: (SsFrame) -> Unit = {},
    ssCaptions: SsCaptions? = null,
    onSsCaptionsChange: (Boolean, Boolean, Boolean) -> Unit = { _, _, _ -> },
    ssPaper: PaperSize = PaperSize.LETTER,
    onSsPaperChange: (PaperSize) -> Unit = {},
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
            tokiPona, ssGlyphs, ssDoc, ssChoices, ssFrame, onSsFrameChange, ssCaptions, onSsCaptionsChange,
            paper = ssPaper, onPaperChange = onSsPaperChange,
        )
        else -> Text(tokiPona, style = MaterialTheme.typography.titleLarge)
    }
}
