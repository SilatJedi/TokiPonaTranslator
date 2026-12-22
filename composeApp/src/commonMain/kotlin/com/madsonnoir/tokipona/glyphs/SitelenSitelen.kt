package com.madsonnoir.tokipona.glyphs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.key
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clipToBounds
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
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

    /** The parsed (cached) path for SVG path data [pathData]. */
    private fun basePath(pathData: String): Path = pathCache.getOrPut(pathData) { PathParser().parsePathString(pathData).toPath() }

    /** Converts an [Affine] to a Compose [Matrix]. */
    private fun matrixOf(affine: Affine): Matrix {
        val matrix = Matrix()
        matrix.values[Matrix.ScaleX] = affine.scaleX.toFloat()
        matrix.values[Matrix.ScaleY] = affine.scaleY.toFloat()
        matrix.values[Matrix.TranslateX] = affine.translateX.toFloat()
        matrix.values[Matrix.TranslateY] = affine.translateY.toFloat()
        return matrix
    }

    /** Draws [picture] fitted to [size] (centered horizontally, top aligned), black ink on [background]. */
    fun DrawScope.drawPicture(
        picture: SsPicture,
        glyphs: SsGlyphs,
        background: Color = Color.White,
        config: RenderConfig = RenderConfig.DEFAULT,
    ) {
        drawRect(background)
        val scale = min(size.width / picture.viewWidth, size.height / picture.viewHeight)
        if (!(scale > 0.0) || !scale.isFinite()) return // nothing to draw into
        val fit = Affine(scale, scale, (size.width - picture.viewWidth * scale) / 2 - picture.viewX * scale, -picture.viewY * scale)
        // the original renderer uses a fixed (non-scaling) stroke; keep it proportional to the picture width.
        // Doubled from upstream's 1/200 so the lines read like inked art and hold up at small sizes.
        val width = max(config.minStrokePx, (picture.viewWidth * scale / config.strokeDivisor).toFloat())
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
        // the li box and the cloud or capsule are drawn in code, so they're filled whole (see SsColorSet.wholeFill)
        val liFill = config.colors?.wholeFill(SsColorSet.LI_BOX)?.let { Color(it) } ?: Color.White
        val cloudFill = config.colors?.wholeFill(SsColorSet.CLOUD)?.let { Color(it) } ?: Color.White

        for (drawOp in picture.drawOps) when (drawOp) {
            is DrawOp.RoundRect -> {
                val topLeft = Offset(fit.x(drawOp.left).toFloat(), fit.y(drawOp.top).toFloat())
                val rectSize = Size(((drawOp.right - drawOp.left) * scale).toFloat(), ((drawOp.bottom - drawOp.top) * scale).toFloat())
                val cornerRadius = CornerRadius((drawOp.radiusX * scale).toFloat(), (drawOp.radiusY * scale).toFloat())
                drawRoundRect(if (drawOp.colorKey == SsColorSet.CLOUD) cloudFill else liFill, topLeft, rectSize, cornerRadius)
                drawRoundRect(ink, topLeft, rectSize, cornerRadius, style = stroke)
            }
            is DrawOp.Cloud -> {
                // Every glyph line in a picture is drawn [width] wide, so that's the thickest line the cloud
                // holds; the cloud outline is 20% heavier.
                drawCloud(drawOp.left, drawOp.top, drawOp.right, drawOp.bottom, fit, scale, width * config.cloudStrokeFactor, ink, cloudFill)
            }
            is DrawOp.Symbol -> {
                val symbol = glyphs.symbols[drawOp.id] ?: continue
                val total = fit * drawOp.transform * Affine.viewport(symbol.viewBoxX, symbol.viewBoxY, symbol.viewBoxWidth, symbol.viewBoxHeight, drawOp.x, drawOp.y, drawOp.width, drawOp.height)
                drawSymbol(glyphs, drawOp.id, symbol, matrixOf(total), config.colors, ink, strokes)
            }
        }
    }

    /**
     * A cartoon cloud filling the box ([left], [top])-([right], [bottom]) (picture units, placed by [fit] at
     * [scale]) with an [outlineWidth] outline in [ink] and [fill] inside. Every puff is stroked at double width,
     * then the puffs and the middle are painted [fill]: only the outer half of each stroke survives, and only where
     * it's on the cloud's outside edge.
     */
    private fun DrawScope.drawCloud(
        left: Double, top: Double, right: Double, bottom: Double,
        fit: Affine, scale: Double, outlineWidth: Float, ink: Color, fill: Color,
    ) {
        val puffs = cloudPuffs(left, top, right, bottom)
        val smallestPuffRadius = puffs.minOf { it[2] }
        val outline = Stroke(outlineWidth * 2) // half of it shows (the inner half is painted over)
        for (puff in puffs) drawCircle(ink, (puff[2] * scale).toFloat(), Offset(fit.x(puff[0]).toFloat(), fit.y(puff[1]).toFloat()), style = outline)
        for (puff in puffs) drawCircle(fill, (puff[2] * scale).toFloat(), Offset(fit.x(puff[0]).toFloat(), fit.y(puff[1]).toFloat()))
        drawRect(
            fill,
            Offset(fit.x(left + smallestPuffRadius).toFloat(), fit.y(top + smallestPuffRadius).toFloat()),
            Size(((right - left - 2 * smallestPuffRadius) * scale).toFloat(), ((bottom - top - 2 * smallestPuffRadius) * scale).toFloat()),
        )
    }

    /**
     * A spelled-out word's container (a [capsule], or a cloud) drawn alone for the color editor, on white, filling the
     * canvas less [padding] with a 3:2 box. Its whole inside is one area (see [SsColorSet.CLOUD]).
     */
    fun DrawScope.drawCloudGlyph(colors: SsColorSet?, padding: Float = 0f, capsule: Boolean = false) {
        drawRect(Color.White)
        val box = cloudBox(size, padding) ?: return
        val outline = max(RenderConfig.DEFAULT.minStrokePx, (box.width / 40f))
        val fill = colors?.wholeFill(SsColorSet.CLOUD)?.let { Color(it) } ?: Color.White
        if (capsule) {
            // corners as round, for its size, as a picture's li box and capsule
            val cornerRadius = CornerRadius(box.width * 0.15f)
            drawRoundRect(fill, box.topLeft, box.size, cornerRadius)
            drawRoundRect(Color(0xFF1D1D1B), box.topLeft, box.size, cornerRadius, style = Stroke(outline))
            return
        }
        // puffs reach a little past the box: shrink it by the largest puff overhang
        val inset = box.height * 0.12f
        drawCloud(
            (box.left + inset).toDouble(), (box.top + inset).toDouble(), (box.right - inset).toDouble(), (box.bottom - inset).toDouble(),
            Affine(1.0, 1.0, 0.0, 0.0), 1.0, outline, Color(0xFF1D1D1B), fill,
        )
    }

    /** The 3:2 box the editor's cloud is drawn in, centered in [size] less [padding]; null if there's no room. */
    fun cloudBox(size: Size, padding: Float = 0f): Rect? {
        val width = min(size.width - 2 * padding, (size.height - 2 * padding) * 1.5f)
        if (!(width > 0f)) return null
        val height = width / 1.5f
        val left = (size.width - width) / 2; val top = (size.height - height) / 2
        return Rect(left, top, left + width, top + height)
    }

    /** Paint-bucket area outlines in glyph units (see [SsBucket.shape]), by glyph and area; built once each. */
    private val areaPaths = SharedCache<Pair<String, Int>, Path>()

    /** The path covering area [area] of glyph [id], in the glyph's own units. */
    private fun areaPath(glyphs: SsGlyphs, id: String, area: Int): Path = areaPaths.getOrPut(id to area) {
        Path().apply {
            for (r in glyphs.bucket.shape(id, area)) addRect(Rect(r[0].toFloat(), r[1].toFloat(), r[2].toFloat(), r[3].toFloat()))
        }
    }

    /**
     * Draws one glyph's paths through [matrix], in order: white fills, then any paint-bucket [colors] poured into the
     * areas they hold (kept inside the white, so the color's edge is the shape's own edge), black fills and lines in
     * [ink]. The lines are drawn over the color, like a coloring book.
     *
     * White is never painted over a colored area: some white shapes overlap inside one area (and an open line with
     * a white fill, like the arch in ma, fills up to an invisible chord), and painting white there and then the color
     * again would leave a faint seam along the hidden edge.
     */
    private fun DrawScope.drawSymbol(
        glyphs: SsGlyphs,
        id: String,
        symbol: SsGlyphs.Symbol,
        matrix: Matrix,
        colors: SsColorSet?,
        ink: Color,
        strokes: Map<Pair<Boolean, Boolean>, Stroke>,
    ) {
        val painted = colors?.fillsFor(id).orEmpty().mapNotNull { fill ->
            glyphs.bucket.areaAt(id, fill.x, fill.y)?.let { area -> Path().apply { addPath(areaPath(glyphs, id, area)); transform(matrix) } to Color(fill.color) }
        }
        // everywhere color goes, so white can be kept out of it
        val colored = if (painted.isEmpty()) null else Path().apply { for ((area, _) in painted) addPath(area) }
        for (element in symbol.elements) {
            val path = Path().apply { addPath(basePath(element.pathData)); transform(matrix) }
            if (element.fillWhite) {
                if (colored == null) {
                    drawPath(path, Color.White)
                } else {
                    clipPath(colored, ClipOp.Difference) { drawPath(path, Color.White) }
                    clipPath(path) { for ((area, color) in painted) drawPath(area, color) }
                }
            }
            if (element.fillBlack) drawPath(path, ink)
            if (element.stroke) drawPath(path, ink, style = strokes.getValue(element.roundCap to element.roundJoin))
        }
    }

    /**
     * Where the glyph [id] goes when fitted, centered, inside a canvas of [size] with [padding] px on every side:
     * the transform from the glyph's viewBox to the canvas. Null if the glyph is unknown or there's no room.
     */
    fun glyphFit(glyphs: SsGlyphs, id: String, size: Size, padding: Float = 0f): Affine? {
        val symbol = glyphs.symbols[id] ?: return null
        val scale = min((size.width - 2 * padding) / symbol.viewBoxWidth, (size.height - 2 * padding) / symbol.viewBoxHeight)
        if (!(scale > 0.0) || !scale.isFinite()) return null
        return Affine(
            scale, scale,
            (size.width - symbol.viewBoxWidth * scale) / 2 - symbol.viewBoxX * scale,
            (size.height - symbol.viewBoxHeight * scale) / 2 - symbol.viewBoxY * scale,
        )
    }

    /** Draws the single glyph [id] fitted inside the canvas (see [glyphFit]), on white, with [colors]. */
    fun DrawScope.drawGlyph(glyphs: SsGlyphs, id: String, colors: SsColorSet?, padding: Float = 0f) {
        drawRect(Color.White)
        val symbol = glyphs.symbols[id] ?: return
        val fit = glyphFit(glyphs, id, size, padding) ?: return
        val width = max(RenderConfig.DEFAULT.minStrokePx, (symbol.viewBoxWidth * fit.scaleX / 50).toFloat()) // about a glyph's line weight in a picture
        val stroke = { cap: Boolean, join: Boolean ->
            Stroke(width, cap = if (cap) StrokeCap.Round else StrokeCap.Butt, join = if (join) StrokeJoin.Round else StrokeJoin.Miter, miter = 10f)
        }
        val strokes = listOf(false, true).flatMap { cap -> listOf(false, true).map { join -> (cap to join) to stroke(cap, join) } }.toMap()
        drawSymbol(glyphs, id, symbol, matrixOf(fit), colors, Color(0xFF1D1D1B), strokes)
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
        val scale = min(size.width / view.width, size.height / view.height).toFloat()
        if (!(scale > 0f) || !scale.isFinite()) return // no room to draw (a window squeezed to nothing): leave it blank
        for (placement in page.placements) {
            val left = ((placement.x - view.x) * scale).toFloat(); val top = ((placement.y - view.y) * scale).toFloat()
            val right = size.width - left - (placement.width * scale).toFloat(); val bottom = size.height - top - (placement.height * scale).toFloat()
            inset(left, top, right, bottom) { drawPicture(placement.picture, glyphs, Color.Transparent, config) }
            if (captions != null) with(captions) { draw(placement, scale, (-view.x * scale).toFloat(), (-view.y * scale).toFloat()) }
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
        val dpi = maxOf(baseDpi, minOf(600, (1080 / views.maxOf { it.width }).toInt()))
        val pixelWidth = ceil(views.maxOf { it.width } * dpi).toInt().coerceAtLeast(1)
        val heights = views.map { ceil(it.height * dpi).toInt().coerceAtLeast(1) }
        val gap = dpi / 10
        val totalHeight = heights.sum() + (pages.size - 1) * gap
        val bitmap = ImageBitmap(pixelWidth, totalHeight)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GraphicsCanvas(bitmap), Size(pixelWidth.toFloat(), totalHeight.toFloat())) {
            drawRect(if (pages.size > 1) Color(0xFFDDDDDD) else Color.White)
            var top = 0f
            pages.forEachIndexed { i, page ->
                val pageWidth = (views[i].width * dpi).toFloat(); val pageHeight = heights[i].toFloat()
                inset(0f, top, (pixelWidth - pageWidth).coerceAtLeast(0f), totalHeight - top - pageHeight) { drawPage(page, glyphs, views[i], captions, config) }
                top += pageHeight + gap
            }
        }
        return bitmap
    }
}

/** Pages for [document] with the reader's chosen variants (drawings rendered off the main thread) and [captions]. */
@Composable
fun rememberSsPages(
    document: SsDocument?,
    choices: Map<Pair<Int, Int>, Int>,
    paper: PaperSize = PaperSize.LETTER,
    captions: SsCaptions? = null,
    columnScale: Float = 1f,
): List<SsPage> {
    val snapshot = choices.toMap()
    val paras by produceState(emptyList(), document, snapshot) {
        value = if (document == null) emptyList() else withContext(Dispatchers.Default) { document.paragraphs(snapshot) }
    }
    return remember(paras, paper, captions, columnScale) { ssLayout(paras, paper, captions, columnScale) }
}

/** Flows sentence drawings onto pages in columns [columnScale] times the default width, leaving room for [captions]. */
fun ssLayout(paras: List<List<SsSentencePic>>, paper: PaperSize, captions: SsCaptions?, columnScale: Float = 1f): List<SsPage> =
    SsPageLayout.layoutSentences(paras, paper, columnScale.toDouble()) { sentencePicture, columnWidth ->
        if (captions?.enabled == true) captions.height(sentencePicture, columnWidth) else 0.0
    }

/**
 * The sitelen sitelen pages, with their page settings unless [showOptions] is false (the wide layout shows them
 * in its tools panel). Tap a sentence to choose another layout from a grid; [choices] holds the picks (shared
 * with the send/copy button so the picture you send is the one you see). With [fitToSpace] (the wide layout,
 * whose [modifier] gives a bounded height) one page shows at a time, scaled to fit entirely, with page buttons.
 */
@Composable
fun SitelenSitelenView(
    tokiPona: String,
    glyphs: SsGlyphs?,
    document: SsDocument?,
    choices: MutableMap<Pair<Int, Int>, Int>,
    frame: SsFrame,
    onFrameChange: (SsFrame) -> Unit,
    captions: SsCaptions?,
    onCaptionsChange: (latin: Boolean, pona: Boolean, english: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    paper: PaperSize = PaperSize.LETTER,
    onPaperChange: (PaperSize) -> Unit = {},
    showOptions: Boolean = true,
    fitToSpace: Boolean = false,
    columnScale: Float = 1f,
    onColumnScaleChange: (Float) -> Unit = {},
    strokeScale: Float = 1f,
    onStrokeScaleChange: (Float) -> Unit = {},
) {
    val colors = LocalColorChoices.current?.selected
    val drawConfig = remember(strokeScale, colors) { RenderConfig.DEFAULT.withStrokeScale(strokeScale.toDouble()).copy(colors = colors) }
    CompositionLocalProvider(LocalDrawConfig provides drawConfig) {
        val pages = rememberSsPages(document, choices, paper, captions, columnScale)
        // The page shown when pages are shown one at a time (fitToSpace), and the viewer's starting page when open.
        var shown by remember(pages.size) { mutableIntStateOf(0) }
        var viewing by remember(document) { mutableStateOf<Int?>(null) }
        val viewingStart = viewing
        // The sentence whose layouts are being chosen from, or null when the picker is closed.
        var picking by remember(document) { mutableStateOf<Pair<Int, Int>?>(null) }
        val pickingKey = picking
        if (document != null && glyphs != null && pickingKey != null) {
            LayoutPicker(
                document, glyphs, pickingKey,
                selected = choices[pickingKey] ?: 0,
                onPick = { variant -> if (variant == 0) choices.remove(pickingKey) else choices[pickingKey] = variant; picking = null },
                onDismiss = { picking = null },
            )
        }
        if (glyphs != null && viewingStart != null && pages.isNotEmpty()) {
            PictureViewer(pages, frame, glyphs, captions, viewingStart, onPick = { picking = it }, onClose = { viewing = null })
        }
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                glyphs == null -> Text("Loading sitelen sitelen glyphs…", style = MaterialTheme.typography.bodySmall)
                document == null || pages.isEmpty() -> Text(tokiPona, style = MaterialTheme.typography.titleLarge)
                else -> {
                    if (showOptions) {
                        PageOptions(
                            frame, onFrameChange, paper, onPaperChange, captions, onCaptionsChange,
                            columnScale, onColumnScaleChange, strokeScale, onStrokeScaleChange,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pages.any { page -> page.placements.any { it.variantCount > 1 } }) {
                            Icon(
                                Icons.Outlined.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Tap a sentence to choose another layout", Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        IconButton(onClick = { viewing = shown.coerceIn(0, pages.lastIndex) }, modifier = Modifier.testTag(UiTags.VIEWER_OPEN)) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Full screen")
                        }
                    }
                    val pickAt: (Pair<Int, Int>) -> Unit = { picking = it }
                    if (fitToSpace) {
                        // One page at a time, scaled to fit both the width and the height left for it: no scrolling.
                        val index = shown.coerceIn(0, pages.lastIndex)
                        val page = pages[index]
                        val view = page.viewport(frame)
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            val ratio = (view.width / view.height).toFloat()
                            val fitsByHeight = constraints.hasBoundedHeight && maxWidth / maxHeight > ratio
                            val size = if (fitsByHeight) Modifier.size(maxHeight * ratio, maxHeight)
                            else Modifier.fillMaxWidth().aspectRatio(ratio)
                            PageCanvas(page, index, view, glyphs, captions, pickAt, size)
                        }
                        if (pages.size > 1) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { shown = index - 1 }, enabled = index > 0, modifier = Modifier.testTag(UiTags.PAGE_PREV)) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                                }
                                Text(
                                    "Page ${index + 1} of ${pages.size}", Modifier.testTag(UiTags.PAGE_LABEL),
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                IconButton(onClick = { shown = index + 1 }, enabled = index < pages.lastIndex, modifier = Modifier.testTag(UiTags.PAGE_NEXT)) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                                }
                            }
                        }
                    } else {
                        pages.forEachIndexed { i, page ->
                            val view = page.viewport(frame)
                            PageCanvas(page, i, view, glyphs, captions, pickAt, Modifier.fillMaxWidth().aspectRatio((view.width / view.height).toFloat()))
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
            }
            val clouded = document?.warnings.orEmpty().filterIsInstance<ParseNote.SpelledOut>().map { it.word }.distinct()
            if (clouded.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Spelled out in a ${if (document?.config?.capsules == true) "capsule" else "cloud"} (no glyph): ${clouded.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * The page settings: crop to the message or show the whole sheet; for a whole sheet, its size and
 * orientation (they don't show otherwise, so they're offered only then); the column width; the line thickness; the
 * colors (when the app provides [LocalColorChoices]); the captions under each sentence; and the container for
 * spelled-out words (when the app provides [LocalCapsuleChoice]).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PageOptions(
    frame: SsFrame,
    onFrameChange: (SsFrame) -> Unit,
    paper: PaperSize,
    onPaperChange: (PaperSize) -> Unit,
    captions: SsCaptions?,
    onCaptionsChange: (latin: Boolean, pona: Boolean, english: Boolean) -> Unit,
    columnScale: Float,
    onColumnScaleChange: (Float) -> Unit,
    strokeScale: Float,
    onStrokeScaleChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OptionLabel("Picture")
        Segmented(
            listOf(
                Segment("Fit to Message", UiTags.FRAME_FIT, frame == SsFrame.FIT) { onFrameChange(SsFrame.FIT) },
                Segment("Full Page", UiTags.FRAME_FULL, frame == SsFrame.FULL_PAGE) { onFrameChange(SsFrame.FULL_PAGE) },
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
        ColumnWidthSlider(paper, columnScale, onColumnScaleChange)
        StrokeWidthSlider(strokeScale, onStrokeScaleChange)
        LocalColorChoices.current?.let { ColorSetOptions(it) }
        val latin = captions?.latin == true; val pona = captions?.pona == true; val english = captions?.english == true
        OptionLabel("Captions under each sentence")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptionChip("Latin", UiTags.CAPTION_LATIN, latin) { onCaptionsChange(!latin, pona, english) }
            CaptionChip("sitelen pona", UiTags.CAPTION_PONA, pona) { onCaptionsChange(latin, !pona, english) }
            CaptionChip("English", UiTags.CAPTION_ENGLISH, english) { onCaptionsChange(latin, pona, !english) }
        }
        LocalCapsuleChoice.current?.let { choice ->
            // the whole row (box and label) toggles, and reads as one check box to screen readers
            Row(
                Modifier.fillMaxWidth().toggleable(choice.capsules, role = Role.Checkbox, onValueChange = choice.onChange)
                    .padding(vertical = 8.dp).testTag(UiTags.CAPSULES),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(checked = choice.capsules, onCheckedChange = null)
                Text("Use a capsule, not a cloud, for words with no glyph", style = MaterialTheme.typography.bodyMedium)
            }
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
        segments.forEachIndexed { i, segment ->
            SegmentedButton(
                selected = segment.selected,
                onClick = segment.onClick,
                shape = SegmentedButtonDefaults.itemShape(i, segments.size),
                modifier = Modifier.testTag(segment.tag),
                // Static icons (a check when selected, else the segment's own icon): settings switch instantly.
                icon = {
                    val icon = if (segment.selected) Icons.Default.Check else segment.icon
                    if (icon != null) Icon(icon, null, Modifier.size(SegmentedButtonDefaults.IconSize))
                },
                label = { Text(segment.label, maxLines = 1) },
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

/**
 * A dialog showing every layout of the sentence at [key] as a grid of thumbnails, with [selected] marked.
 * Tapping a thumbnail calls [onPick] with its variant. Hovering over one (mouse) or long-pressing it (touch)
 * opens a larger preview whose check button picks it and whose X button goes back to the grid.
 */
// The state vars set in click handlers are read on recomposition, which the IDE inspection can't see.
@Suppress("AssignedValueIsNeverRead")
@Composable
private fun LayoutPicker(
    document: SsDocument,
    glyphs: SsGlyphs,
    key: Pair<Int, Int>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val count = document.variantCount(key)
    // The layout shown in the large preview, or null when it's closed.
    var previewing by remember(key) { mutableStateOf<Int?>(null) }
    // The layout whose preview was just closed: hovering it again won't reopen the preview until the mouse leaves.
    var suppressed by remember(key) { mutableStateOf<Int?>(null) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            Modifier.testTag(UiTags.LAYOUT_PICKER).fillMaxWidth().heightIn(max = 640.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Choose a layout", style = MaterialTheme.typography.headlineSmall)
                Text(
                    document.text(key) + " · $count layouts",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Hover over or long-press a layout to see it larger",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(count) { variant ->
                        LayoutThumbnail(
                            document, glyphs, key, variant, variant == selected,
                            hoverPreviewAllowed = suppressed != variant,
                            onHoverEnd = { if (suppressed == variant) suppressed = null },
                            onClick = { onPick(variant) },
                            onPreview = { previewing = variant },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag(UiTags.LAYOUT_CANCEL)) { Text("Cancel") }
                }
            }
        }
    }
    previewing?.let { variant ->
        LayoutPreview(
            document, glyphs, key, variant, variant == selected,
            onConfirm = { previewing = null; onPick(variant) },
            onCancel = { previewing = null; suppressed = variant },
        )
    }
}

/**
 * One layout in the [LayoutPicker]: its drawing (rendered in the background, fitted inside the cell), a label,
 * and a check when [selected]. A tap picks it; a long press, or resting the mouse on it, calls [onPreview].
 */
@Composable
private fun LayoutThumbnail(
    document: SsDocument,
    glyphs: SsGlyphs,
    key: Pair<Int, Int>,
    variant: Int,
    selected: Boolean,
    hoverPreviewAllowed: Boolean,
    onHoverEnd: () -> Unit,
    onClick: () -> Unit,
    onPreview: () -> Unit,
) {
    val picture by produceState<SsPicture?>(null, document, key, variant) {
        value = withContext(Dispatchers.Default) { document.variant(key, variant) }
    }
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val allowed by rememberUpdatedState(hoverPreviewAllowed)
    LaunchedEffect(hovered) {
        if (hovered) {
            delay(HOVER_PREVIEW_MS) // a pause, so sweeping the mouse across the grid doesn't open previews
            if (allowed) onPreview()
        } else {
            onHoverEnd()
        }
    }
    val border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.testTag(UiTags.layout(variant)).fillMaxWidth().aspectRatio(1f)
                .clip(MaterialTheme.shapes.medium).border(border, MaterialTheme.shapes.medium)
                .background(Color.White)
                .hoverable(hover)
                .combinedClickable(onClick = onClick, onLongClick = onPreview)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val loadedPicture = picture
            if (loadedPicture == null) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else FittedPicture(loadedPicture, glyphs, Modifier.fillMaxSize())
            if (selected) {
                Icon(
                    Icons.Default.CheckCircle, contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopEnd).size(20.dp),
                )
            }
        }
        Text(
            layoutLabel(variant),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * A large view of one layout, over the picker: a red X goes back to the grid ([onCancel]), a green check
 * uses this layout ([onConfirm]).
 */
@Composable
private fun LayoutPreview(
    document: SsDocument,
    glyphs: SsGlyphs,
    key: Pair<Int, Int>,
    variant: Int,
    selected: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val picture by produceState<SsPicture?>(null, document, key, variant) {
        value = withContext(Dispatchers.Default) { document.variant(key, variant) }
    }
    Dialog(onDismissRequest = onCancel) {
        Surface(
            Modifier.testTag(UiTags.LAYOUT_PREVIEW).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    layoutLabel(variant) + if (selected) " (current)" else "",
                    style = MaterialTheme.typography.titleLarge,
                )
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1f).heightIn(max = 480.dp)
                        .clip(MaterialTheme.shapes.large).background(Color.White).padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val loadedPicture = picture
                    if (loadedPicture == null) CircularProgressIndicator() else FittedPicture(loadedPicture, glyphs, Modifier.fillMaxSize())
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                ) {
                    FilledIconButton(
                        onClick = onCancel,
                        modifier = Modifier.size(56.dp).testTag(UiTags.PREVIEW_CANCEL),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = CANCEL_RED, contentColor = Color.White),
                    ) { Icon(Icons.Default.Close, contentDescription = "Cancel", modifier = Modifier.size(28.dp)) }
                    FilledIconButton(
                        onClick = onConfirm,
                        modifier = Modifier.size(56.dp).testTag(UiTags.PREVIEW_OK),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = OK_GREEN, contentColor = Color.White),
                    ) { Icon(Icons.Default.Check, contentDescription = "Use this layout", modifier = Modifier.size(28.dp)) }
                }
            }
        }
    }
}

/**
 * Draws [picture] scaled to fit entirely inside the box (centered both ways), with a small margin because ink can
 * reach slightly past the drawing's own bounds; anything beyond the box is clipped.
 */
@Composable
private fun FittedPicture(picture: SsPicture, glyphs: SsGlyphs, modifier: Modifier = Modifier) {
    val config = LocalDrawConfig.current
    Canvas(modifier.clipToBounds()) {
        val marginX = size.width * FIT_MARGIN; val marginY = size.height * FIT_MARGIN
        val availableWidth = size.width - 2 * marginX; val availableHeight = size.height - 2 * marginY
        val scale = min(availableWidth / picture.viewWidth, availableHeight / picture.viewHeight).toFloat()
        val drawnWidth = (picture.viewWidth * scale).toFloat(); val drawnHeight = (picture.viewHeight * scale).toFloat()
        val left = marginX + (availableWidth - drawnWidth) / 2; val top = marginY + (availableHeight - drawnHeight) / 2
        inset(left, top, size.width - left - drawnWidth, size.height - top - drawnHeight) {
            with(SitelenSitelen) { drawPicture(picture, glyphs, config = config) }
        }
    }
}

/** "Default" for the engine's own layout, otherwise "Layout n" (counting from 1). */
private fun layoutLabel(variant: Int) = if (variant == 0) "Default" else "Layout ${variant + 1}"

/** How long the mouse rests on a thumbnail before its preview opens. */
private const val HOVER_PREVIEW_MS = 600L

/** Share of each side left empty around a fitted picture, for ink that reaches past the drawing's bounds. */
private const val FIT_MARGIN = 0.06f

/** The preview's cancel button. */
private val CANCEL_RED = Color(0xFFD32F2F)

/** The preview's confirm button. */
private val OK_GREEN = Color(0xFF2E7D32)

/** Page [index], showing its [view], drawn into [modifier]'s box; tapping a sentence with other layouts calls [onPick]. */
@Composable
private fun PageCanvas(
    page: SsPage,
    index: Int,
    view: InchRect,
    glyphs: SsGlyphs,
    captions: SsCaptions?,
    onPick: (Pair<Int, Int>) -> Unit,
    modifier: Modifier,
    tag: String = UiTags.ssPage(index),
) {
    val config = LocalDrawConfig.current
    Canvas(
        modifier.testTag(tag)
            .background(Color.White, RoundedCornerShape(4.dp))
            .pointerInput(page, view) {
                fun hit(offset: Offset): PagePlacement? {
                    val scale = min(size.width / view.width, size.height / view.height)
                    return page.sentenceAt(offset.x / scale + view.x, offset.y / scale + view.y)?.takeIf { it.key != null }
                }
                detectTapGestures(onTap = { offset -> hit(offset)?.takeIf { it.variantCount > 1 }?.let { onPick(it.key!!) } })
            },
    ) {
        with(SitelenSitelen) { drawPage(page, glyphs, view, captions, config) }
    }
}

/**
 * The pictures full screen: each page fitted to the screen. Swipe or use the arrows to change page; pinch, or the
 * + and - buttons, to zoom, and drag to pan while zoomed. Tapping a sentence (when not zoomed) calls [onPick].
 */
@Composable
private fun PictureViewer(
    pages: List<SsPage>,
    frame: SsFrame,
    glyphs: SsGlyphs,
    captions: SsCaptions?,
    startPage: Int,
    onPick: (Pair<Int, Int>) -> Unit,
    onClose: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = startPage.coerceIn(0, pages.lastIndex)) { pages.size }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(pager.currentPage) { scale = 1f; offset = Offset.Zero } // a new page starts unzoomed
    val scope = rememberCoroutineScope()
    val zoomed = scale > 1.01f
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(VIEWER_BACKDROP).testTag(UiTags.VIEWER)
                .pointerInput(Unit) {
                    // Pinch (two fingers) zooms, and dragging pans once zoomed. Read before the pager sees the
                    // events, so a pinch doesn't also turn the page; one-finger swipes still reach the pager.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.size > 1 || scale > 1.01f) {
                                scale = (scale * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                                offset = if (scale > 1.01f) offset + event.calculatePan() else Offset.Zero
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { i ->
                val page = pages[i]
                val view = page.viewport(frame)
                BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 72.dp), contentAlignment = Alignment.Center) {
                    val ratio = (view.width / view.height).toFloat()
                    val size = if (maxWidth / maxHeight > ratio) Modifier.size(maxHeight * ratio, maxHeight)
                    else Modifier.size(maxWidth, maxWidth / ratio)
                    val zoom = if (i == pager.currentPage) {
                        Modifier.graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
                    } else Modifier
                    PageCanvas(
                        page, i, view, glyphs, captions,
                        onPick = { if (scale <= 1.01f) onPick(it) },
                        modifier = size.then(zoom), tag = UiTags.viewerPage(i),
                    )
                }
            }
            // top bar: close, page number, zoom
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerButton(Icons.Default.Close, "Close", UiTags.VIEWER_CLOSE, onClick = onClose)
                Text(
                    if (pages.size > 1) "Page ${pager.currentPage + 1} of ${pages.size}" else "",
                    Modifier.weight(1f), color = Color.White, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                )
                ViewerButton(Icons.Default.ZoomOut, "Zoom out", UiTags.VIEWER_ZOOM_OUT, enabled = zoomed) {
                    scale = (scale / ZOOM_STEP).coerceAtLeast(1f); if (scale <= 1.01f) offset = Offset.Zero
                }
                ViewerButton(Icons.Default.ZoomIn, "Zoom in", UiTags.VIEWER_ZOOM_IN, enabled = scale < MAX_ZOOM) {
                    scale = (scale * ZOOM_STEP).coerceAtMost(MAX_ZOOM)
                }
            }
            // page arrows, for a mouse (or anyone who prefers buttons to swiping)
            if (pages.size > 1) {
                Row(
                    Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(8.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    ViewerButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page", UiTags.VIEWER_PREV, enabled = pager.currentPage > 0) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                    }
                    Spacer(Modifier.size(48.dp))
                    ViewerButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page", UiTags.VIEWER_NEXT, enabled = pager.currentPage < pages.lastIndex) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    }
                }
            }
        }
    }
}

/** A round button for the [PictureViewer]'s controls: black icon and black outline on white, grayed when disabled. */
@Composable
private fun ViewerButton(icon: ImageVector, description: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.size(48.dp).testTag(tag)
            .border(2.dp, if (enabled) Color.Black else Color.Black.copy(alpha = 0.3f), CircleShape),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = Color.White, contentColor = Color.Black,
            disabledContainerColor = Color.White.copy(alpha = 0.6f), disabledContentColor = Color.Black.copy(alpha = 0.35f),
        ),
    ) { Icon(icon, contentDescription = description) }
}

/** Darkened backdrop behind the full-screen pictures. */
private val VIEWER_BACKDROP = Color(0xF0101014)

/** How far the viewer zooms in. */
private const val MAX_ZOOM = 5f

/** How much one press of the viewer's zoom buttons zooms. */
private const val ZOOM_STEP = 1.5f

/**
 * "Column width": a slider with one position per column count possible on [paper], from thin (more columns) to
 * wide (fewer), so every position changes the page. Shows the count and width, and a button back to the default
 * when the count differs from it. The choice is passed on as a width setting ([onChange]), so it carries over
 * roughly when the paper or orientation changes.
 */
@Composable
private fun ColumnWidthSlider(paper: PaperSize, scale: Float, onChange: (Float) -> Unit) {
    val choices = SsPageLayout.columnChoices(paper)
    val columns = SsPageLayout.columnsFor(paper, SsPageLayout.targetColumnWidth(paper, scale.toDouble())).coerceIn(choices)
    val defaultColumns = SsPageLayout.columnsFor(paper, SsPageLayout.targetColumnWidth(paper))
    val positions = choices.last - choices.first // the slider's last index: position 0 = most columns (thinnest)
    val width = SsPageLayout.columnWidth(paper, columns)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OptionLabel("Column width")
            Spacer(Modifier.weight(1f))
            Text(
                "$columns columns · ${(width * 100).roundToInt() / 100.0} in", Modifier.testTag(UiTags.COLUMN_WIDTH_VALUE),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (columns != defaultColumns) {
                TextButton(onClick = { onChange(1f) }, modifier = Modifier.testTag(UiTags.COLUMN_WIDTH_RESET)) { Text("Default") }
            }
        }
        if (positions > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Thin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SteppedSlider(
                    value = (choices.last - columns).toFloat(),
                    valueRange = 0f..positions.toFloat(),
                    steps = positions - 1,
                    onValueChange = { newValue ->
                        val picked = choices.last - newValue.roundToInt().coerceIn(0, positions)
                        if (picked != columns) onChange(SsPageLayout.scaleFor(paper, picked).toFloat())
                    },
                    modifier = Modifier.weight(1f).testTag(UiTags.COLUMN_WIDTH),
                )
                Text("Wide", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The drawing look for the pictures below it (the line thickness setting); provided by [SitelenSitelenView]. */
internal val LocalDrawConfig = staticCompositionLocalOf { RenderConfig.DEFAULT }

/**
 * "Line thickness": a slider from thin to thick in 10% steps, 50% to 150% of the default ([scale] 1 = 100%), with a
 * button back to the default.
 */
@Composable
private fun StrokeWidthSlider(scale: Float, onChange: (Float) -> Unit) {
    val min = RenderConfig.MIN_STROKE_SCALE.toFloat(); val max = RenderConfig.MAX_STROKE_SCALE.toFloat()
    val percent = (scale * 100).roundToInt()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OptionLabel("Line thickness")
            Spacer(Modifier.weight(1f))
            Text(
                "$percent%", Modifier.testTag(UiTags.STROKE_WIDTH_VALUE),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (percent != 100) {
                TextButton(onClick = { onChange(1f) }, modifier = Modifier.testTag(UiTags.STROKE_WIDTH_RESET)) { Text("Default") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Thin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SteppedSlider(
                value = scale,
                valueRange = min..max,
                steps = ((max - min) * 10).roundToInt() - 1,
                onValueChange = { onChange((it * 10).roundToInt() / 10f) }, // snap to the 10% steps
                modifier = Modifier.weight(1f).testTag(UiTags.STROKE_WIDTH),
            )
            Text("Thick", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A Material slider with [steps] stops across [valueRange], showing [value] (owned by the caller) and reporting
 * moves to [onValueChange]. Built on the state-based Slider, which the plain value-based one is deprecated in favor of.
 */
@Composable
private fun SteppedSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    // a new range or step count (e.g. another paper size) starts a fresh state
    key(valueRange, steps) {
        val state = rememberSliderState(value, steps, trackRange = valueRange)
        SideEffect { if (state.value != value) state.value = value } // the caller owns the value; the state shows it
        Slider(state = state, onValueChange = onValueChange, modifier = modifier)
    }
}
