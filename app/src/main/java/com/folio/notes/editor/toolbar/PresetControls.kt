@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.folio.notes.editor.toolbar

import com.folio.notes.ui.FolioIcons
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.selected
import com.folio.notes.editor.LocalNotebookToolbarPreferences
import com.folio.notes.input.guardUiTouches
import com.folio.notes.input.rememberLongPressGuard
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton
import com.folio.notes.model.StrokeStyle
import com.folio.notes.model.Tool
import com.folio.notes.settings.rememberPrefs
import com.folio.notes.ui.FolioMenuItem
import com.folio.notes.ui.FolioMenuPopover
import com.folio.notes.ui.FolioSpacing

/**
 * Favorite tool setups: saves the current tool's colour, width, opacity and line style or brush under a
 * name, like GoodNotes' pen slots, so a revision black fine-liner and a diagram blue dashed
 * line are each one tap away in any notebook.
 */
@Composable internal fun ToolPresetSection(tool: Tool, options: ToolOptions, presets: ToolPresetState, onApply: ((ToolPreset) -> Unit)?) {
    val appSettings = rememberPrefs()
    val layout = rememberToolbarLayoutState(LocalNotebookToolbarPreferences.current ?: appSettings)
    var naming by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    val saved = presets.presets
    var renamingId by remember { mutableStateOf<String?>(null) }
    var renameName by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Tool presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton({ presetName = ""; naming = true }, enabled = saved.size < ToolPresets.MAX_PRESETS) { Text("Save current") }
    }
    if (saved.isEmpty()) Text("Save this tool setup as a preset to bring it back in one tap.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        saved.forEachIndexed { index, preset ->
            key(preset.id) {
                val styleSuffix = if (preset.style != StrokeStyle.SOLID) " · ${preset.style.brushLabel(preset.tool).lowercase()}" else ""
                val hold = rememberLongPressGuard()
                val pinned = preset.id in layout.layout.pinnedPresetIds
                var actionsOpen by remember { mutableStateOf(false) }
                InputChip(
                    selected = preset.tool == tool && preset.color == options.color && preset.width == options.width && preset.style == options.style,
                    onClick = hold.click { onApply?.invoke(preset) },
                    label = { Text("${preset.name} · ${preset.tool.name.lowercase()}$styleSuffix") },
                    trailingIcon = {
                        Row {
                            IconButton({ layout.togglePin(preset.id) }) {
                                Icon(FolioIcons.Bookmark, if (pinned) "Unpin ${preset.name}" else "Pin ${preset.name} to toolbar", tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box {
                                IconButton({ actionsOpen = true }) { Icon(FolioIcons.MoreVertical, "Actions for ${preset.name}") }
                                FolioMenuPopover(actionsOpen, { actionsOpen = false }, title = preset.name) {
                                    FolioMenuItem({ Text("Move up") }, { actionsOpen = false; presets.moveUp(preset.id) }, enabled = index > 0,
                                        leadingIcon = { Icon(FolioIcons.Up, null) })
                                    FolioMenuItem({ Text("Move down") }, { actionsOpen = false; presets.moveDown(preset.id) }, enabled = index < saved.lastIndex,
                                        leadingIcon = { Icon(FolioIcons.Down, null) })
                                    FolioMenuItem({ Text("Duplicate") }, { actionsOpen = false; presets.duplicate(preset.id) }, enabled = saved.size < ToolPresets.MAX_PRESETS,
                                        leadingIcon = { Icon(FolioIcons.Copy, null) })
                                    FolioMenuItem({ Text("Rename") }, { actionsOpen = false; renameName = preset.name; renamingId = preset.id },
                                        leadingIcon = { Icon(FolioIcons.Pencil, null) })
                                    FolioMenuItem({ Text("Delete") }, { actionsOpen = false; presets.delete(preset.id) },
                                        leadingIcon = { Icon(FolioIcons.Close, null) }, destructive = true)
                                }
                            }
                        }
                    }
                )
            }
        }
        Text("Tap to apply. Pin a preset here to keep it on the toolbar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    renamingId?.let { id ->
        val error = ToolPresets.renameError(saved, id, renameName)
        fun confirmRename() {
            if (presets.rename(id, renameName)) renamingId = null
        }
        AlertDialog(
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            modifier = Modifier.guardUiTouches(),
            onDismissRequest = { renamingId = null },
            title = { Text("Rename tool preset") },
            text = {
                OutlinedTextField(renameName, { renameName = it.take(ToolPresets.MAX_NAME) },
                    label = { Text("Preset name") }, singleLine = true,
                    isError = error != null,
                    supportingText = { if (error != null) Text(error) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { confirmRename() }))
            },
            dismissButton = { TextButton({ renamingId = null }) { Text("Cancel") } },
            confirmButton = { TextButton({ confirmRename() }, enabled = error == null) { Text("Rename") } }
        )
    }
    if (naming) AlertDialog(
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
        modifier = Modifier.guardUiTouches(),
        onDismissRequest = { naming = false },
        title = { Text("Save tool preset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                Text("Saves colour, width, opacity and ${if (StrokeStyle.brushes(tool).isEmpty()) "line style" else "brush"} for the ${tool.name.lowercase()} tool.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(presetName, { presetName = it.take(ToolPresets.MAX_NAME) }, label = { Text("Preset name") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                        if (presetName.isNotBlank() && presets.save(presetName, tool, options, options.style)) naming = false
                    }))
            }
        },
        dismissButton = { TextButton({ naming = false }) { Text("Cancel") } },
        confirmButton = {
            TextButton({
                if (presets.save(presetName, tool, options, options.style)) naming = false
            }, enabled = presetName.isNotBlank()) { Text("Save") }
        }
    )
}
