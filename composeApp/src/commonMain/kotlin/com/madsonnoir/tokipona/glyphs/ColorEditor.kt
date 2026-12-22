package com.madsonnoir.tokipona.glyphs

import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.selection.toggleable
import com.madsonnoir.tokipona.glyphs.sitelensitelen.ssGlyphGroup
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphGroup
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorMath
import com.madsonnoir.tokipona.SystemBackHandler
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.madsonnoir.tokipona.TranslatorViewModel
import com.madsonnoir.tokipona.UiState
import com.madsonnoir.tokipona.UiTags
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsGlyphs
import com.madsonnoir.tokipona.glyphs.sitelensitelen.fillRegions

/** The colors offered for painting (0xAARRGGBB). */
internal val PALETTE: List<Long> = listOf(
    0xFFE53935, 0xFFF4511E, 0xFFFB8C00, 0xFFFDD835, 0xFFC0CA33, 0xFF7CB342,
    0xFF43A047, 0xFF00897B, 0xFF00ACC1, 0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA,
    0xFFD81B60, 0xFF6D4C41, 0xFF757575, 0xFF1D1D1B,
    0xFFFFCDD2, 0xFFFFE0B2, 0xFFFFF9C4, 0xFFDCEDC8, 0xFFB2EBF2, 0xFFBBDEFB, 0xFFE1BEE7, 0xFFD7CCC8,
)

/** What the open name dialog does. */
private enum class SetDialog { NEW, COPY, RENAME, DELETE }

/**
 * The coloring screen. It paints the color set in use with a paint bucket: pick a glyph from the grid, pick a color,
 * and tap inside the large glyph to fill the enclosed area there, up to the lines (the eraser empties an area back
 * to white). Every change is saved right away. Above:
 * the set menu and New, Copy, Rename and Delete. Black and white can't be painted, so with it in use the screen
 * asks for a new set first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorEditorScreen(state: UiState, viewModel: TranslatorViewModel) {
    val glyphs = state.sitelenSitelenGlyphs
    val setId = state.colorSetId
    val set = state.colors
    var dialog by remember { mutableStateOf<SetDialog?>(null) }
    // the system Back gesture or button (Android) leaves the screen, like the back arrow
    SystemBackHandler { viewModel.onColorEditorOpen(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Colors") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.onColorEditorOpen(false) }, modifier = Modifier.testTag(UiTags.COLOR_EDITOR_BACK)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 8.dp).testTag(UiTags.COLOR_EDITOR),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ColorSetDropdown(state.colorSets, setId, viewModel::onColorSetSelect, Modifier.weight(1f), UiTags.COLOR_EDITOR_MENU)
                IconButton(onClick = { dialog = SetDialog.NEW }, modifier = Modifier.testTag(UiTags.COLOR_NEW)) {
                    Icon(Icons.Default.Add, contentDescription = "New color set")
                }
                IconButton(onClick = { dialog = SetDialog.COPY }, enabled = set != null, modifier = Modifier.testTag(UiTags.COLOR_DUPLICATE)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy color set")
                }
                IconButton(onClick = { dialog = SetDialog.RENAME }, enabled = set != null, modifier = Modifier.testTag(UiTags.COLOR_RENAME)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename color set")
                }
                IconButton(onClick = { dialog = SetDialog.DELETE }, enabled = set != null, modifier = Modifier.testTag(UiTags.COLOR_DELETE)) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete color set")
                }
            }
            when {
                glyphs == null -> Text("Loading sitelen sitelen glyphs…", style = MaterialTheme.typography.bodyMedium)
                set == null || setId == null -> Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        "Black and white has no colors to paint. Make a color set to start.",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { dialog = SetDialog.NEW }) { Text("New color set") }
                }
                else -> PaintingArea(
                    glyphs, set, state.customColors, viewModel::addCustomColor,
                    onPour = { symbolId, x, y, color -> viewModel.pourColor(setId, symbolId, x, y, color) },
                ) { symbolId ->
                    viewModel.clearGlyphFills(setId, symbolId)
                }
            }
        }
    }

    when (val open = dialog) {
        null -> {}
        SetDialog.DELETE -> if (setId != null && set != null) {
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Delete “${set.name.ifBlank { "Untitled" }}”?") },
                text = { Text("Its colors will be gone for good. sitelen sitelen goes back to black and white.") },
                confirmButton = {
                    TextButton(onClick = { viewModel.deleteColorSet(setId); dialog = null }, modifier = Modifier.testTag(UiTags.COLOR_DIALOG_OK)) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
            )
        }
        else -> {
            val start = when (open) {
                SetDialog.NEW -> "Color set ${state.colorSets.size + 1}"
                SetDialog.COPY -> "${set?.name.orEmpty()} copy".trim()
                else -> set?.name.orEmpty()
            }
            NameDialog(
                title = when (open) { SetDialog.NEW -> "New color set"; SetDialog.COPY -> "Copy color set"; else -> "Rename color set" },
                confirm = when (open) { SetDialog.NEW -> "Create"; SetDialog.COPY -> "Copy"; else -> "Rename" },
                start = start,
                onDismiss = { dialog = null },
            ) { name ->
                when (open) {
                    SetDialog.NEW -> viewModel.createColorSet(name)
                    SetDialog.COPY -> setId?.let { viewModel.duplicateColorSet(it, name) }
                    else -> setId?.let { viewModel.renameColorSet(it, name) }
                }
                dialog = null
            }
        }
    }
}

/** A dialog asking for a color set's name, starting with [start]; [onConfirm] gets the name (never blank). */
@Composable
private fun NameDialog(title: String, confirm: String, start: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember(start) { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it.replace('\n', ' ') },
                label = { Text("Name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(UiTags.COLOR_NAME_FIELD),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank(), modifier = Modifier.testTag(UiTags.COLOR_DIALOG_OK)) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * The painting area: the large glyph with the palette, and the grid of every glyph to choose from. Side by side
 * when there's room, the glyph above the grid otherwise. [onPour] pours a color (null: white) at a point given as
 * fractions of the glyph's viewBox; [onClear] turns a whole glyph back to white. [customColors] are the colors
 * made with the picker (newest first); [onAddCustom] keeps a new one.
 */
@Composable
private fun PaintingArea(
    glyphs: SsGlyphs,
    set: SsColorSet,
    customColors: List<Long>,
    onAddCustom: (Long) -> Unit,
    onPour: (String, Double, Double, Long?) -> Unit,
    onClear: (String) -> Unit,
) {
    var glyphId by rememberSaveable { mutableStateOf("tp-wg-jan") }
    // the color being poured; null is the eraser
    var color by remember { mutableStateOf<Long?>(PALETTE[0]) }
    val groups = remember(glyphs) { paintableGlyphs(glyphs) }
    val palette = @Composable { Palette(color, customColors, { color = it }) { picked -> onAddCustom(picked); color = picked } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 720.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlyphPainter(glyphs, set, glyphId, color, onPour, onClear, Modifier.weight(1f).fillMaxWidth())
                    palette()
                }
                GlyphGrid(glyphs, set, groups, glyphId, { glyphId = it }, Modifier.width(360.dp).fillMaxHeight())
            }
        } else {
            val painterHeight = maxHeight * 0.4f // read here: inside the Column, maxHeight isn't reachable
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlyphPainter(glyphs, set, glyphId, color, onPour, onClear, Modifier.fillMaxWidth().heightIn(max = painterHeight))
                palette()
                GlyphGrid(glyphs, set, groups, glyphId, { glyphId = it }, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/**
 * The glyph [glyphId] drawn large; a tap pours [color] (null: white) into the enclosed area under it. The cloud
 * ([SsColorSet.CLOUD]) is drawn in code and is one area: a tap anywhere inside its box fills it.
 */
@Composable
private fun GlyphPainter(
    glyphs: SsGlyphs,
    set: SsColorSet,
    glyphId: String,
    color: Long?,
    onPour: (String, Double, Double, Long?) -> Unit,
    onClear: (String) -> Unit,
    modifier: Modifier,
) {
    val paddingPx = with(LocalDensity.current) { 16.dp.toPx() }
    // the tap handler outlives recompositions; it reads the latest glyph and color through these
    val currentGlyph by rememberUpdatedState(glyphId)
    val currentColor by rememberUpdatedState(color)
    val currentPour by rememberUpdatedState(onPour)
    val cloud = glyphId == SsColorSet.CLOUD
    val capsule = LocalCapsuleChoice.current?.capsules == true
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(glyphLabel(glyphId, capsule), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(
                onClick = { onClear(glyphId) },
                enabled = cloud || glyphs.fillRegions(glyphId).isNotEmpty(),
                modifier = Modifier.testTag(UiTags.COLOR_CLEAR_GLYPH),
            ) {
                Text("Clear glyph")
            }
        }
        Text(
            if (cloud) "Tap inside the ${if (capsule) "capsule" else "cloud"} to fill it" else "Tap inside the glyph to fill an area, like a paint bucket",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.weight(1f, fill = false).aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.fillMaxSize()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .testTag(UiTags.COLOR_CANVAS)
                    .pointerInput(glyphs) {
                        detectTapGestures(onTap = { offset ->
                            val id = currentGlyph
                            val canvasSize = Size(size.width.toFloat(), size.height.toFloat())
                            if (id == SsColorSet.CLOUD) {
                                val box = SitelenSitelen.cloudBox(canvasSize, paddingPx) ?: return@detectTapGestures
                                if (box.contains(offset)) currentPour(id, 0.5, 0.5, currentColor)
                                return@detectTapGestures
                            }
                            val symbol = glyphs.symbols[id] ?: return@detectTapGestures
                            val fit = SitelenSitelen.glyphFit(glyphs, id, canvasSize, paddingPx) ?: return@detectTapGestures
                            // the tap in the glyph's own units, then as fractions of its viewBox
                            val x = ((offset.x - fit.translateX) / fit.scaleX - symbol.viewBoxX) / symbol.viewBoxWidth
                            val y = ((offset.y - fit.translateY) / fit.scaleY - symbol.viewBoxY) / symbol.viewBoxHeight
                            currentPour(id, x, y, currentColor)
                        })
                    },
            ) {
                with(SitelenSitelen) {
                    if (cloud) drawCloudGlyph(set, paddingPx, capsule) else drawGlyph(glyphs, glyphId, set, paddingPx)
                }
            }
        }
    }
}

/**
 * The palette: every [PALETTE] color, the [customColors] made with the picker, a + button that opens the picker
 * ([onAddCustom] gets the new color), and the eraser. [selected] is the color in use, null for the eraser.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Palette(selected: Long?, customColors: List<Long>, onSelect: (Long?) -> Unit, onAddCustom: (Long) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PALETTE.forEachIndexed { i, swatch ->
            Swatch(Color(swatch), selected == swatch, "Color ${i + 1}", UiTags.colorSwatch(i)) { onSelect(swatch) }
        }
        customColors.forEachIndexed { i, swatch ->
            Swatch(Color(swatch), selected == swatch, "Custom color ${SsColorMath.toHex(swatch)}", UiTags.customSwatch(i)) { onSelect(swatch) }
        }
        Box(
            Modifier.size(36.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable(onClickLabel = "Make a custom color") { picking = true }
                .testTag(UiTags.COLOR_CUSTOM_ADD),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Add, contentDescription = "Custom color", modifier = Modifier.size(20.dp))
        }
        Swatch(Color.White, selected == null, "Eraser (white)", UiTags.COLOR_ERASER, eraser = true) { onSelect(null) }
    }
    if (picking) {
        CustomColorDialog(start = selected ?: PALETTE[0], onDismiss = { picking = false }) { picked ->
            picking = false
            onAddCustom(picked)
        }
    }
}

/**
 * The color picker: a square for saturation (left to right) and brightness (top to bottom), a hue strip, a preview
 * and the color's hex code, which can also be typed. It starts at [start]; Use color calls [onUse].
 */
@Composable
private fun CustomColorDialog(start: Long, onDismiss: () -> Unit, onUse: (Long) -> Unit) {
    val first = remember(start) { SsColorMath.toHsv(start) }
    var hue by remember { mutableStateOf(first[0]) }
    var saturation by remember { mutableStateOf(first[1]) }
    var brightness by remember { mutableStateOf(first[2]) }
    var hex by remember { mutableStateOf(SsColorMath.toHex(start)) }
    val color = SsColorMath.fromHsv(hue, saturation, brightness)

    /** Sets the color from the square or the strip, and shows its hex code. */
    fun pick(h: Double = hue, s: Double = saturation, v: Double = brightness) {
        hue = h; saturation = s; brightness = v
        hex = SsColorMath.toHex(SsColorMath.fromHsv(h, s, v))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // saturation and brightness for the current hue
                // touch handling comes before the rounded clip: a clip also stops touches, and the corners (pure
                // color, white, black) must still be reachable
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1.6f)
                        .pointerInput(Unit) {
                            fun at(position: Offset) = pick(
                                s = (position.x / size.width).toDouble().coerceIn(0.0, 1.0),
                                v = 1 - (position.y / size.height).toDouble().coerceIn(0.0, 1.0),
                            )
                            detectTapGestures { at(it) }
                        }
                        .pointerInput(Unit) {
                            fun at(position: Offset) = pick(
                                s = (position.x / size.width).toDouble().coerceIn(0.0, 1.0),
                                v = 1 - (position.y / size.height).toDouble().coerceIn(0.0, 1.0),
                            )
                            detectDragGestures(onDragStart = { at(it) }) { change, _ -> at(change.position) }
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(Color.White, Color(SsColorMath.fromHsv(hue, 1.0, 1.0)))))
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        .testTag(UiTags.COLOR_PICKER_SQUARE),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val center = Offset((saturation * size.width).toFloat(), ((1 - brightness) * size.height).toFloat())
                        drawCircle(Color.Black, 9.dp.toPx(), center, style = Stroke(3.dp.toPx()))
                        drawCircle(Color.White, 9.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
                    }
                }
                // hue
                Box(
                    Modifier.fillMaxWidth().height(28.dp)
                        .pointerInput(Unit) { detectTapGestures { pick(h = (it.x / size.width).toDouble().coerceIn(0.0, 1.0) * 359.99) } }
                        .pointerInput(Unit) {
                            detectDragGestures(onDragStart = { pick(h = (it.x / size.width).toDouble().coerceIn(0.0, 1.0) * 359.99) }) { change, _ ->
                                pick(h = (change.position.x / size.width).toDouble().coerceIn(0.0, 1.0) * 359.99)
                            }
                        }
                        .clip(RoundedCornerShape(14.dp)) // after the touch handling, so both ends can be tapped
                        .background(Brush.horizontalGradient(listOf(0.0, 60.0, 120.0, 180.0, 240.0, 300.0, 360.0).map { Color(SsColorMath.fromHsv(it, 1.0, 1.0)) }))
                        .testTag(UiTags.COLOR_PICKER_HUE),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val x = (hue / 360 * size.width).toFloat()
                        drawLine(Color.Black, Offset(x, 0f), Offset(x, size.height), strokeWidth = 4.dp.toPx())
                        drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(48.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .padding(3.dp).background(Color(color), CircleShape),
                    )
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { text ->
                            hex = text
                            SsColorMath.parseHex(text)?.let { typed ->
                                val hsv = SsColorMath.toHsv(typed)
                                hue = hsv[0]; saturation = hsv[1]; brightness = hsv[2]
                            }
                        },
                        label = { Text("Hex") },
                        singleLine = true,
                        isError = SsColorMath.parseHex(hex) == null,
                        modifier = Modifier.weight(1f).testTag(UiTags.COLOR_HEX_FIELD),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onUse(color) }, modifier = Modifier.testTag(UiTags.COLOR_PICKER_OK)) { Text("Use color") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** One round palette swatch, ringed when [selected]; the [eraser] is white with a red slash. */
@Composable
private fun Swatch(color: Color, selected: Boolean, description: String, tag: String, eraser: Boolean = false, onClick: () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        Modifier.size(36.dp)
            .border(if (selected) 3.dp else 1.dp, ring, CircleShape)
            .padding(if (selected) 5.dp else 3.dp)
            .background(color, CircleShape)
            .clickable(onClickLabel = description, onClick = onClick)
            .testTag(tag),
    ) {
        if (eraser) Canvas(Modifier.fillMaxSize()) {
            drawLine(Color(0xFFE53935), Offset(size.width * 0.2f, size.height * 0.8f), Offset(size.width * 0.8f, size.height * 0.2f), strokeWidth = 2.dp.toPx())
        }
    }
}

/**
 * Every paintable glyph as a grid of small drawings in [set]'s colors, under a heading per group (Words, Syllables,
 * Containers, Punctuation), with a search box and a check box per group below it; [selected] is ringed. The search
 * matches a glyph's name or its group's heading ("punctuation" shows every mark); an unchecked group is hidden.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlyphGrid(
    glyphs: SsGlyphs,
    set: SsColorSet,
    groups: List<Pair<SsGlyphGroup, List<String>>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier,
) {
    val capsule = LocalCapsuleChoice.current?.capsules == true
    var search by rememberSaveable { mutableStateOf("") }
    // the groups whose check box is on: all of them to start with
    var kinds by remember { mutableStateOf(SsGlyphGroup.entries.toSet()) }
    val shown = remember(groups, search, kinds) {
        val wanted = search.trim()
        groups.filter { it.first in kinds }.map { (group, ids) ->
            group to if (wanted.isEmpty() || group.title.contains(wanted, ignoreCase = true)) ids
            // "cloud" and "capsule" both find the spelled-out word's container, whichever is in use
            else ids.filter { id -> listOf(false, true).any { glyphLabel(id, capsule = it).contains(wanted, ignoreCase = true) } }
        }.filter { it.second.isNotEmpty() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = search, onValueChange = { search = it },
            label = { Text("Find a glyph") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(UiTags.COLOR_SEARCH),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (group in SsGlyphGroup.entries) {
                val checked = group in kinds
                // the whole row (box and label) toggles, and reads as one check box to screen readers
                Row(
                    Modifier.toggleable(checked, role = Role.Checkbox) { on -> kinds = if (on) kinds + group else kinds - group }
                        .padding(end = 8.dp)
                        .testTag(UiTags.colorFilter(group.name)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text(FILTER_LABELS.getValue(group), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (shown.isEmpty()) {
            Text(
                if (kinds.isEmpty()) "Check a kind of glyph above to see it." else "No glyph matches “${search.trim()}”.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 72.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for ((group, ids) in shown) {
                // the heading takes a whole row
                item(key = "group_${group.name}", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        group.title,
                        Modifier.fillMaxWidth().padding(top = 8.dp).testTag(UiTags.colorGroup(group.name)),
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    )
                }
                items(ids, key = { it }) { id ->
                    val ring = if (id == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    Column(
                        Modifier.border(if (id == selected) 2.dp else 1.dp, ring, RoundedCornerShape(8.dp))
                            .clickable { onSelect(id) }
                            .padding(4.dp)
                            .testTag(UiTags.colorGlyph(id)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                            with(SitelenSitelen) {
                                if (id == SsColorSet.CLOUD) drawCloudGlyph(set, 4.dp.toPx(), capsule) else drawGlyph(glyphs, id, set, 4.dp.toPx())
                            }
                        }
                        Text(
                            tileLabel(id, capsule), Modifier.widthIn(max = 96.dp),
                            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Each group's check box label. */
private val FILTER_LABELS = mapOf(
    SsGlyphGroup.WORDS to "Word",
    SsGlyphGroup.SYLLABLES to "Syllable",
    SsGlyphGroup.CONTAINERS to "Container",
    SsGlyphGroup.PUNCTUATION to "Punctuation",
)

/**
 * The glyphs that can be painted, by group in the order the grid shows them (Words, Syllables, Containers,
 * Punctuation; see [ssGlyphGroup]), each a to z. A container shows once (its tall and wide versions share its
 * colors), with the cloud or capsule around spelled-out words last. Glyphs with nothing to fill are left out.
 */
internal fun paintableGlyphs(glyphs: SsGlyphs): List<Pair<SsGlyphGroup, List<String>>> {
    val ids = glyphs.symbols.keys
        .filter { glyphs.fillRegions(it).isNotEmpty() && !it.endsWith("-tall") && !it.endsWith("-wide") }
        .sorted() + SsColorSet.CLOUD
    val byGroup = ids.groupBy { ssGlyphGroup(it) }
    return SsGlyphGroup.entries.mapNotNull { group -> byGroup[group]?.takeIf { it.isNotEmpty() }?.let { group to it } }
}

/**
 * A glyph's name on its tile, where the heading above already says what kind it is: "ka", "e", "cloud" (or "capsule",
 * when [capsule] says that's how spelled-out words are drawn).
 */
internal fun tileLabel(id: String, capsule: Boolean): String = when {
    id == SsColorSet.CLOUD -> if (capsule) "capsule" else "cloud"
    id == "tp-c-cartouche" -> "cartouche"
    id.startsWith("tp-c-") -> id.removePrefix("tp-c-")
    id.startsWith("tp-syl-") -> id.removePrefix("tp-syl-")
    else -> id.removePrefix("tp-wg-")
}

/**
 * What to call the glyph [id] above the large drawing (and what the search matches): the word, "cartouche (name)",
 * "e", "cloud (spelled-out word)" (or "capsule", when [capsule]), "ka" or "period (punctuation)". The grid's headings say which kind a glyph is.
 */
internal fun glyphLabel(id: String, capsule: Boolean): String = when {
    id == SsColorSet.CLOUD -> "${if (capsule) "capsule" else "cloud"} (spelled-out word)"
    ssGlyphGroup(id) == SsGlyphGroup.WORDS -> id.removePrefix("tp-wg-")
    id == "tp-c-cartouche" -> "cartouche (name)"
    id.startsWith("tp-c-") -> id.removePrefix("tp-c-")
    id.startsWith("tp-syl-") -> id.removePrefix("tp-syl-")
    ssGlyphGroup(id) == SsGlyphGroup.PUNCTUATION -> id.removePrefix("tp-wg-") + " (punctuation)"
    else -> id
}
