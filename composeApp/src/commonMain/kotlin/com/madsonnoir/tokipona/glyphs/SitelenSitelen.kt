package com.madsonnoir.tokipona.glyphs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SharedCache
import androidx.compose.ui.platform.testTag
import com.madsonnoir.tokipona.UiTags
import com.madsonnoir.tokipona.glyphs.sitelensitelen.ParseNote
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.Affine
import com.madsonnoir.tokipona.glyphs.sitelensitelen.DrawOp
import com.madsonnoir.tokipona.glyphs.sitelensitelen.InchRect
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PagePlacement
import com.madsonnoir.tokipona.glyphs.sitelensitelen.PaperSize
import com.madsonnoir.tokipona.glyphs.sitelensitelen.RenderConfig
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsDocument
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPage
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPageLayout
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsPicture
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsSentencePic
import com.madsonnoir.tokipona.glyphs.sitelensitelen.cloudPuffs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.sentenceAt
import com.madsonnoir.tokipona.glyphs.sitelensitelen.viewport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas

/**
 * sitelen sitelen (Jonathan Gabel's non-linear script), drawn natively with Compose.
 * Pipeline: SsParser -> SsLayoutEngine -> SsRenderer -> draw ops -> Canvas.
 */
object SitelenSitelen {

    /** Parsed path cache shared by all drawings; paths are immutable once parsed. */
    private val pathCache = SharedCache<String, Path>()

    /** The parsed (cached) path for SVG path data [d]. */
    private fun basePath(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

    /** Converts an [Affine] to a Compose [Matrix]. */
    private fun matrixOf(a: Affine): Matrix {
        val m = Matrix()
        m.values[Matrix.ScaleX] = a.sx.toFloat()
        m.values[Matrix.ScaleY] = a.sy.toFloat()
        m.values[Matrix.TranslateX] = a.tx.toFloat()
        m.values[Matrix.TranslateY] = a.ty.toFloat()
        return m
    }

    /** Draws [pic] fitted to [size] (centered horizontally, top aligned), black ink on [background]. */
    fun DrawScope.drawPicture(
        pic: SsPicture,
        glyphs: SsGlyphs,
        background: Color = Color.White,
        config: RenderConfig = RenderConfig.DEFAULT,
    ) {
        drawRect(background)
        val k = min(size.width / pic.viewW, size.height / pic.viewH)
        val fit = Affine(k, k, (size.width - pic.viewW * k) / 2 - pic.viewX * k, -pic.viewY * k)
        // the original renderer uses a fixed (non-scaling) stroke; keep it proportional to the picture width.
        // Doubled from upstream's 1/200 so the lines read like inked art and hold up at small sizes.
        val width = max(config.minStrokePx, (pic.viewW * k / config.strokeDivisor).toFloat())
        // Each path keeps the art's own line ends: most interior lines (e.g. the legs of sina) have flat
        // ends so they stop exactly on the outline instead of poking through it.
        val strokes = mapOf(
            (false to false) to Stroke(width, cap = StrokeCap.Butt, join = StrokeJoin.Miter, miter = 10f),
            (true to false) to Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Miter, miter = 10f),
            (false to true) to Stroke(width, cap = StrokeCap.Butt, join = StrokeJoin.Round),
            (true to true) to Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val stroke = strokes.getValue(true to true)
        val ink = Color(0xFF1D1D1B)

        for (op in pic.ops) when (op) {
            is DrawOp.RoundRect -> {
                val tl = Offset(fit.x(op.left).toFloat(), fit.y(op.top).toFloat())
                val sz = Size(((op.right - op.left) * k).toFloat(), ((op.bottom - op.top) * k).toFloat())
                val r = CornerRadius((op.rx * k).toFloat(), (op.ry * k).toFloat())
                drawRoundRect(Color.White, tl, sz, r)
                drawRoundRect(ink, tl, sz, r, style = stroke)
            }
            is DrawOp.Cloud -> {
                // Stroke every puff at double width, then paint the puffs and the middle white: only the
                // outer half of each stroke survives, and only where it's on the cloud's outside edge.
                val puffs = cloudPuffs(op.left, op.top, op.right, op.bottom)
                val r0 = puffs.minOf { it[2] }
                // Every glyph line in a picture is drawn [width] wide, so that's the thickest line the cloud
                // holds; the cloud outline is 20% heavier. Half of this stroke shows (the inner half is
                // painted over), hence the x2.
                val outline = Stroke(width * config.cloudStrokeFactor * 2)
                for (p in puffs) drawCircle(ink, (p[2] * k).toFloat(), Offset(fit.x(p[0]).toFloat(), fit.y(p[1]).toFloat()), style = outline)
                for (p in puffs) drawCircle(Color.White, (p[2] * k).toFloat(), Offset(fit.x(p[0]).toFloat(), fit.y(p[1]).toFloat()))
                drawRect(
                    Color.White,
                    Offset(fit.x(op.left + r0).toFloat(), fit.y(op.top + r0).toFloat()),
                    Size(((op.right - op.left - 2 * r0) * k).toFloat(), ((op.bottom - op.top - 2 * r0) * k).toFloat()),
                )
            }
            is DrawOp.Symbol -> {
                val sym = glyphs.symbols[op.id] ?: continue
                val total = fit * op.transform * Affine.viewport(sym.vbX, sym.vbY, sym.vbW, sym.vbH, op.x, op.y, op.w, op.h)
                val m = matrixOf(total)
                for (e in sym.elements) {
                    val p = Path().apply { addPath(basePath(e.d)); transform(m) }
                    if (e.fillWhite) drawPath(p, Color.White)
                    if (e.fillBlack) drawPath(p, ink)
                    if (e.stroke) drawPath(p, ink, style = strokes.getValue(e.roundCap to e.roundJoin))
                }
            }
        }
    }

    /** Renders [pic] to a bitmap [widthPx] wide, for sharing as an image. */
    fun toImage(pic: SsPicture, glyphs: SsGlyphs, widthPx: Int = 1080): ImageBitmap {
        val heightPx = ceil(widthPx * pic.viewH / pic.viewW).toInt().coerceAtLeast(1)
        val bitmap = ImageBitmap(widthPx, heightPx)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(bitmap), Size(widthPx.toFloat(), heightPx.toFloat())) {
            drawPicture(pic, glyphs)
        }
        return bitmap
    }

    /** Draws the [view] part of [page] (default: the whole sheet) fitted to the canvas, on white. */
    fun DrawScope.drawPage(
        page: SsPage,
        glyphs: SsGlyphs,
        view: InchRect = page.viewport(SsFrame.FULL_PAGE),
        captions: SsCaptions? = null,
        config: RenderConfig = RenderConfig.DEFAULT,
    ) {
        drawRect(Color.White)
        val k = min(size.width / view.w, size.height / view.h).toFloat()
        for (p in page.placements) {
            val l = ((p.x - view.x) * k).toFloat(); val t = ((p.y - view.y) * k).toFloat()
            val r = size.width - l - (p.w * k).toFloat(); val b = size.height - t - (p.h * k).toFloat()
            inset(l, t, r, b) { drawPicture(p.pic, glyphs, Color.Transparent, config) }
            if (captions != null) with(captions) { draw(p, k, (-view.x * k).toFloat(), (-view.y * k).toFloat()) }
        }
    }

    /**
     * Renders [pages] as one image for sharing: pages stacked top to bottom with a thin gray gap, each
     * framed per [frame]. 150 dpi for one or two pages, 100 dpi up to six, 72 dpi beyond that so long
     * texts stay a reasonable size.
     */
    fun toPagesImage(
        pages: List<SsPage>,
        glyphs: SsGlyphs,
        frame: SsFrame = SsFrame.FULL_PAGE,
        captions: SsCaptions? = null,
        config: RenderConfig = RenderConfig.DEFAULT,
    ): ImageBitmap {
        val views = pages.map { it.viewport(frame) }
        val baseDpi = when { pages.size <= 2 -> 150; pages.size <= 6 -> 100; else -> 72 }
        // a short message cropped to fit is only a couple of inches wide: draw it at least 1080 px across
        val dpi = maxOf(baseDpi, minOf(600, (1080 / views.maxOf { it.w }).toInt()))
        val pw = ceil(views.maxOf { it.w } * dpi).toInt().coerceAtLeast(1)
        val heights = views.map { ceil(it.h * dpi).toInt().coerceAtLeast(1) }
        val gap = dpi / 10
        val totalH = heights.sum() + (pages.size - 1) * gap
        val bitmap = ImageBitmap(pw, totalH)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(bitmap), Size(pw.toFloat(), totalH.toFloat())) {
            drawRect(if (pages.size > 1) Color(0xFFDDDDDD) else Color.White)
            var top = 0f
            pages.forEachIndexed { i, page ->
                val w = (views[i].w * dpi).toFloat(); val h = heights[i].toFloat()
                inset(0f, top, (pw - w).coerceAtLeast(0f), totalH - top - h) { drawPage(page, glyphs, views[i], captions, config) }
                top += h + gap
            }
        }
        return bitmap
    }
}

/** Pages for [doc] with the reader's chosen variants (drawings rendered off the main thread) and [captions]. */
@Composable
fun rememberSsPages(
    doc: SsDocument?,
    choices: Map<Pair<Int, Int>, Int>,
    paper: PaperSize = PaperSize.LETTER,
    captions: SsCaptions? = null,
): List<SsPage> {
    val snapshot = choices.toMap()
    val paras by produceState<List<List<SsSentencePic>>>(emptyList(), doc, snapshot) {
        value = if (doc == null) emptyList() else withContext(Dispatchers.Default) { doc.paragraphs(snapshot) }
    }
    return remember(paras, paper, captions) { ssLayout(paras, paper, captions) }
}

/** Flows sentence drawings onto pages, leaving room under each for its [captions]. */
fun ssLayout(paras: List<List<SsSentencePic>>, paper: PaperSize, captions: SsCaptions?): List<SsPage> =
    SsPageLayout.layoutSentences(paras, paper) { sp, colW -> if (captions?.enabled == true) captions.height(sp, colW) else 0.0 }

/**
 * The sitelen sitelen pages. Tap a sentence to switch it to its next layout variant; [choices] holds the
 * picks (shared with the send/copy button so the picture you send is the one you see).
 */
@Composable
fun SitelenSitelenView(
    tokiPona: String,
    glyphs: SsGlyphs?,
    doc: SsDocument?,
    choices: MutableMap<Pair<Int, Int>, Int>,
    frame: SsFrame,
    onFrameChange: (SsFrame) -> Unit,
    captions: SsCaptions?,
    onCaptionsChange: (latin: Boolean, pona: Boolean, english: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    paper: PaperSize = PaperSize.LETTER,
    onPaperChange: (PaperSize) -> Unit = {},
) {
    val pages = rememberSsPages(doc, choices, paper, captions)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            glyphs == null -> Text("Loading sitelen sitelen glyphs…", style = MaterialTheme.typography.bodySmall)
            doc == null || pages.isEmpty() -> Text(tokiPona, style = MaterialTheme.typography.titleLarge)
            else -> {
                PageOptions(frame, onFrameChange, paper, onPaperChange, captions, onCaptionsChange)
                if (pages.any { p -> p.placements.any { it.variantCount > 1 } }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Outlined.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Tap a sentence to try another layout" + if (choices.isNotEmpty()) " · long-press to reset it" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                pages.forEachIndexed { i, page ->
                    val view = page.viewport(frame)
                    Canvas(
                        Modifier.testTag(UiTags.ssPage(i)).fillMaxWidth().aspectRatio((view.w / view.h).toFloat())
                            .background(Color.White, RoundedCornerShape(4.dp))
                            .pointerInput(page, view) {
                                fun hit(o: Offset): PagePlacement? {
                                    val k = min(size.width / view.w, size.height / view.h)
                                    return page.sentenceAt(o.x / k + view.x, o.y / k + view.y)?.takeIf { it.key != null }
                                }
                                detectTapGestures(
                                    onTap = { o ->
                                        hit(o)?.takeIf { it.variantCount > 1 }?.let { p ->
                                            choices[p.key!!] = (p.variant + 1) % p.variantCount
                                        }
                                    },
                                    onLongPress = { o -> hit(o)?.let { choices.remove(it.key!!) } },
                                )
                            },
                    ) {
                        with(SitelenSitelen) { drawPage(page, glyphs, view, captions) }
                    }
                    if (pages.size > 1) {
                        Text(
                            "Page ${i + 1} of ${pages.size}", Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        val clouded = doc?.warnings.orEmpty().filterIsInstance<ParseNote.SpelledOut>().map { it.word }.distinct()
        if (clouded.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Cloud, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Spelled out in a cloud (no glyph): ${clouded.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The page settings: crop to the message or show the whole sheet; for a whole sheet, its size and
 * orientation (they don't show otherwise, so they're offered only then); and the captions under each sentence.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PageOptions(
    frame: SsFrame,
    onFrameChange: (SsFrame) -> Unit,
    paper: PaperSize,
    onPaperChange: (PaperSize) -> Unit,
    captions: SsCaptions?,
    onCaptionsChange: (latin: Boolean, pona: Boolean, english: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OptionLabel("Picture")
        Segmented(
            listOf(
                Segment("Fit to message", UiTags.FRAME_FIT, frame == SsFrame.FIT) { onFrameChange(SsFrame.FIT) },
                Segment("Full page", UiTags.FRAME_FULL, frame == SsFrame.FULL_PAGE) { onFrameChange(SsFrame.FULL_PAGE) },
            ),
        )
        if (frame == SsFrame.FULL_PAGE) {
            OptionLabel("Paper")
            Segmented(
                listOf(
                    Segment("Letter", UiTags.PAPER_LETTER, paper.sheet == PaperSize.LETTER) { onPaperChange(PaperSize.LETTER.oriented(paper.landscape)) },
                    Segment("A4", UiTags.PAPER_A4, paper.sheet == PaperSize.A4) { onPaperChange(PaperSize.A4.oriented(paper.landscape)) },
                ),
            )
            Segmented(
                listOf(
                    Segment("Portrait", UiTags.PORTRAIT, !paper.landscape, Icons.Outlined.StayCurrentPortrait) { onPaperChange(paper.oriented(false)) },
                    Segment("Landscape", UiTags.LANDSCAPE, paper.landscape, Icons.Outlined.StayCurrentLandscape) { onPaperChange(paper.oriented(true)) },
                ),
            )
        }
        val latin = captions?.latin == true; val pona = captions?.pona == true; val english = captions?.english == true
        OptionLabel("Captions under each sentence")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptionChip("Latin", UiTags.CAPTION_LATIN, latin) { onCaptionsChange(!latin, pona, english) }
            CaptionChip("sitelen pona", UiTags.CAPTION_PONA, pona) { onCaptionsChange(latin, !pona, english) }
            CaptionChip("English", UiTags.CAPTION_ENGLISH, english) { onCaptionsChange(latin, pona, !english) }
        }
    }
}

/** One choice in a [Segmented] row; [tag] is its test tag. */
private class Segment(val label: String, val tag: String, val selected: Boolean, val icon: ImageVector? = null, val onClick: () -> Unit)

/** A full-width single-choice segmented control. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Segmented(segments: List<Segment>) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        segments.forEachIndexed { i, seg ->
            SegmentedButton(
                selected = seg.selected,
                onClick = seg.onClick,
                shape = SegmentedButtonDefaults.itemShape(i, segments.size),
                modifier = Modifier.testTag(seg.tag),
                // Static icons (a check when selected, else the segment's own icon): settings switch instantly.
                icon = {
                    val icon = if (seg.selected) Icons.Default.Check else seg.icon
                    if (icon != null) Icon(icon, null, Modifier.size(SegmentedButtonDefaults.IconSize))
                },
                label = { Text(seg.label, maxLines = 1) },
            )
        }
    }
}

/** A caption on/off chip with a check mark when on. */
@Composable
private fun CaptionChip(label: String, tag: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier.testTag(tag),
        leadingIcon = if (selected) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null,
    )
}

/** A small section heading inside the page settings. */
@Composable
private fun OptionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
