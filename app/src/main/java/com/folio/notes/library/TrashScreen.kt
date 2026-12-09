@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.library

import com.folio.notes.ui.FolioIcons
import com.folio.notes.model.countOf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.input.guardUiTouches
import com.folio.notes.ui.FolioDestinationInset
import com.folio.notes.ui.FolioScreenHeading
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton
import java.text.DateFormat
import java.util.Date

@Composable internal fun TrashScreen(state: FolioState, model: FolioViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var deleting by remember { mutableStateOf<Set<String>?>(null) }
    var selection by rememberSaveable(stateSaver = Saver<Set<String>?, ArrayList<String>>(
        save = { it?.let { ids -> ArrayList(ids) } },
        restore = { it.toSet() },
    )) { mutableStateOf<Set<String>?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(TrashSort.NEWEST) }
    var sortExpanded by remember { mutableStateOf(false) }
    val visible = remember(state.trash, query, sort) { queryTrash(state.trash, query, sort) }
    val available = state.trash.map { it.notebook.id }.filterNot { it in state.trashBusyIds }.toSet()
    val requestedSelection = selection
    val selected = requestedSelection?.let { selectedTrashIds(it, visible, available) }
    SideEffect { if (selection == requestedSelection && requestedSelection != selected) selection = selected }
    fun updateQuery(value: String) {
        // Keep what this frame already pruned; the next frame's `selected` drops rows the new query hides.
        selection = selected
        query = value
    }
    BackHandler(enabled = selected != null) { selection = null }
    val enabled = !state.loading && !state.loadFailed && !state.saveFailed
    // Restore all and Empty Trash cover the whole Trash, even when a search narrows the list.
    val filtering = query.isNotBlank()
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Column(modifier) {
        FolioScreenHeading("Trash", leading = {
            IconButton(onBack) { Icon(FolioIcons.Back, "Back to Library") }
        })
        Column(Modifier.fillMaxWidth().padding(horizontal = FolioDestinationInset),
            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            OutlinedTextField(query, ::updateQuery, Modifier.fillMaxWidth(),
                label = { Text("Search Trash by title") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { keyboard?.hide() }),
                trailingIcon = {
                    if (query.isNotEmpty()) TextButton({ updateQuery("") }) { Text("Clear") }
                })
            Box {
                TextButton({ sortExpanded = true }) { Text(sort.label) }
                DropdownMenu(sortExpanded, { sortExpanded = false }) {
                    TrashSort.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; sortExpanded = false })
                    }
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = FolioDestinationInset,
            end = FolioDestinationInset, bottom = FolioDestinationInset), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            item {
                Text("Deleted notebooks stay here until you restore or remove them. Trash isn't included in backups.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected != null) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    Text("${selected.size} selected", Modifier.align(Alignment.CenterVertically),
                        style = MaterialTheme.typography.labelLarge)
                    OutlinedButton({
                        val ids = selected.intersect(selection.orEmpty())
                        if (ids.isNotEmpty()) {
                            model.restoreNotebooks(ids)
                            selection = null
                        }
                    }, enabled = enabled && selected.isNotEmpty()) {
                        Text("Restore selected")
                    }
                    TextButton({ selection = null }) { Text("Cancel") }
                }
            } else if (state.trash.isNotEmpty()) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    OutlinedButton({ model.restoreNotebooks(available) }, enabled = enabled && available.isNotEmpty()) {
                        Text(if (filtering) "Restore all ${countOf(available.size, "notebook")} in Trash" else "Restore all")
                    }
                    TextButton({ deleting = available }, enabled = enabled && available.isNotEmpty(),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(if (filtering) "Empty all of Trash" else "Empty Trash") }
                    TextButton({ selection = emptySet() }, enabled = enabled && visible.any { it.notebook.id in available }) { Text("Select") }
                }
            }
            if (state.trash.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                    Icon(FolioIcons.Delete, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (state.loading) "Loading Trash…" else "Trash is empty", style = MaterialTheme.typography.titleMedium)
                    Text("Notebooks you delete will appear here.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.trash.isNotEmpty() && visible.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                    Text("No results for “$query”", style = MaterialTheme.typography.titleMedium)
                    Text("Try another notebook title.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ updateQuery("") }) { Text("Clear search") }
                }
            }
            items(visible, key = { it.notebook.id }) { entry ->
                val note = entry.notebook
                val busy = note.id in state.trashBusyIds
                Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    val checked = selected != null && note.id in selected
                    val rowModifier = if (selected != null) Modifier.toggleable(checked, enabled = enabled && !busy, role = Role.Checkbox) { on ->
                        selection = selection?.let { if (on) it + note.id else it - note.id }
                    } else Modifier
                    Row(Modifier.fillMaxWidth().then(rowModifier).padding(FolioSpacing.dp12),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                        if (selected != null) Checkbox(checked, onCheckedChange = null, enabled = enabled && !busy)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                            Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val date = remember(entry.deletedAt) { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.deletedAt)) }
                            Text("${note.pages.size} ${if (note.pages.size == 1) "page" else "pages"} · Deleted $date",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (selected == null || busy) FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                if (selected == null) {
                                    TextButton({ model.restoreNotebooks(setOf(note.id)) }, enabled = enabled && !busy) {
                                        Icon(FolioIcons.Restore, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Restore")
                                    }
                                    TextButton({ deleting = setOf(note.id) }, enabled = enabled && !busy,
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                                        Icon(FolioIcons.DeleteForever, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Delete forever")
                                    }
                                }
                                if (busy) Text("Saving…", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
    deleting?.let { ids ->
        // `ids` is the request as made; what it would delete now excludes notebooks restored, removed or busy since.
        val targets = trashDeleteTargets(ids, state.trash, state.trashBusyIds, visible)
        val selected = targets.entries
        AlertDialog(onDismissRequest = { deleting = null }, modifier = Modifier.guardUiTouches(),
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            title = { Text(when (selected.size) {
                0 -> "Nothing left to delete"
                1 -> "Delete “${selected.single().notebook.title}” forever?"
                else -> "Delete ${selected.size} notebooks forever?"
            }) },
            text = { Text(if (selected.isEmpty()) "These notebooks were restored, removed or are still saving." else
                (if (targets.hidden > 0) "This includes ${countOf(targets.hidden, "notebook")} your search hides. " else "") +
                "This permanently deletes ${if (selected.size == 1) "the notebook and all its" else "the notebooks and all their"} pages, ink, and attached files from this device. This can't be undone.") },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
            confirmButton = {
                // Only what the dialog names: a notebook that stops being busy later was never part of this consent.
                TextButton({ model.deleteTrashedNotebooks(selected.mapTo(mutableSetOf()) { it.notebook.id }); deleting = null }, enabled = enabled && selected.isNotEmpty(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete forever") }
            })
    }
}
