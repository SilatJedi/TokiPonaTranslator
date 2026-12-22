package com.madsonnoir.tokipona.glyphs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.madsonnoir.tokipona.UiTags
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSet
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsColorSetStore

/**
 * The saved color sets and which one is in use, for the sitelen sitelen views: [sets] in creation order,
 * [selectedId] null for black and white. [onSelect] picks one (null: black and white); [onEdit] opens the editor.
 */
class ColorChoices(
    val sets: List<SsColorSetStore.Entry>,
    val selectedId: String?,
    val onSelect: (String?) -> Unit,
    val onEdit: () -> Unit,
) {
    /** The set in use, or null for black and white. */
    val selected: SsColorSet? get() = sets.firstOrNull { it.id == selectedId }?.set
}

/** The color sets, provided by the app around its screens; null where there are none to offer (previews, tests). */
internal val LocalColorChoices = compositionLocalOf<ColorChoices?> { null }

/** The container for spelled-out words: a capsule, or a cloud when [capsules] is false; [onChange] switches it. */
internal class CapsuleChoice(val capsules: Boolean, val onChange: (Boolean) -> Unit)

/** The capsule or cloud choice, provided by the app like [LocalColorChoices]; null hides the check box. */
internal val LocalCapsuleChoice = compositionLocalOf<CapsuleChoice?> { null }

/** Name shown for "no color set". */
internal const val BLACK_AND_WHITE = "Black and white"

/**
 * "Colors": a dropdown of every color set (plus black and white), and an Edit colors button under it that opens
 * the coloring screen.
 */
@Composable
internal fun ColorSetOptions(choices: ColorChoices) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Colors", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColorSetDropdown(choices.sets, choices.selectedId, choices.onSelect, Modifier.fillMaxWidth(), UiTags.COLOR_SET_MENU)
        OutlinedButton(onClick = choices.onEdit, modifier = Modifier.fillMaxWidth().testTag(UiTags.COLOR_EDIT)) {
            Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Edit colors")
        }
    }
}

/**
 * A button showing the set [selectedId] (or [BLACK_AND_WHITE]) that opens a menu of [sets]; picking one calls
 * [onSelect]. With [includeNone] the menu starts with black and white. [tag] is the button's test tag.
 */
@Composable
internal fun ColorSetDropdown(
    sets: List<SsColorSetStore.Entry>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    tag: String,
    includeNone: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    val label = sets.firstOrNull { it.id == selectedId }?.set?.name?.ifBlank { "Untitled" } ?: BLACK_AND_WHITE
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag(tag)) {
            Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose colors")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (includeNone) {
                MenuChoice(BLACK_AND_WHITE, selectedId == null, UiTags.colorSetItem(null)) { open = false; onSelect(null) }
            }
            for (entry in sets) {
                MenuChoice(entry.set.name.ifBlank { "Untitled" }, entry.id == selectedId, UiTags.colorSetItem(entry.id)) { open = false; onSelect(entry.id) }
            }
        }
    }
}

/** One menu line, with a check when [selected]. */
@Composable
private fun MenuChoice(text: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        trailingIcon = if (selected) { { Icon(Icons.Default.Check, contentDescription = "In use") } } else null,
    )
}

