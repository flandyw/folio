@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.app.AppPrefs
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton
import com.folio.notes.ui.semanticsLabel
import com.folio.notes.settings.rememberPref
import com.folio.notes.settings.rememberPrefs
import com.folio.notes.settings.write
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioPanel
import org.json.JSONArray
import org.json.JSONObject

@Composable internal fun SavedWorkspacesPanel(state: FolioState, model: FolioViewModel, onDismiss: () -> Unit) {
    val prefs = rememberPrefs()
    val raw by rememberPref(prefs, AppPrefs.UX_WORKSPACES) { it.getString(AppPrefs.UX_WORKSPACES, "[]") }
    val entries = remember(raw) { SavedWorkspaceList.parse(raw) }
    var name by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var availability by rememberSaveable { mutableStateOf(SavedWorkspaceList.Availability.ALL) }
    val titlesById = remember(state.notes) { state.notes.associate { it.id to it.title } }
    val rows = remember(entries, titlesById, query, availability) { SavedWorkspaceList.filter(entries, titlesById, query, availability) }
    val canReorder = query.isBlank() && availability == SavedWorkspaceList.Availability.ALL
    var renameIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var renameDraft by rememberSaveable { mutableStateOf("") }
    var renameAttempted by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    // Saving under an existing name (any case) replaces that workspace, so the field and button say so first.
    val replacing = entries.firstOrNull { name.isNotBlank() && it.optString("name").equals(name.trim(), true) }?.optString("name")
    fun save(items: List<JSONObject>) { prefs.write { putString(AppPrefs.UX_WORKSPACES, JSONArray(items).toString()) } }
    // Shared by the button and the keyboard's Done, so Done never saves what the disabled button would refuse.
    fun saveCurrent() {
        if (name.isBlank() || state.companion == null) return
        model.workspaceSnapshot(name.trim())?.let { snapshot -> save((entries.filterNot { it.optString("name").equals(name.trim(), true) } + snapshot).takeLast(20)); name = "" }
    }
    FolioPanel("Saved workspaces", onDismiss) {
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Text("Save a notebook pair with its page positions, zoom, pane order, page link, and split ratio. Workspaces stay on this device.")
            OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("Workspace name") }, singleLine = true,
                supportingText = replacing?.let { { Text("Saving replaces the workspace “$it”.") } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { saveCurrent() }))
            Button(::saveCurrent, enabled = name.isNotBlank() && state.companion != null) { Text(if (replacing != null) "Replace “$replacing”" else "Save current pair", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (state.companion == null) Text("Close this panel and tap the toolbar's split button to open a second document, then save the pair here.")
            if (entries.isEmpty()) {
                Text("No saved workspaces yet. Save a document pair to reopen both pages and their layout together.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search workspaces") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(FolioIcons.Close, "Clear workspace search") }
                    })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    SavedWorkspaceList.Availability.entries.forEach { option ->
                        FilterChip(availability == option, { availability = option }, { Text(option.label) })
                    }
                }
                if (rows.isEmpty()) Text("No matching workspaces.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            rows.forEach { row ->
                Column {
                    Row {
                        TextButton({ if (model.restoreWorkspace(row.snapshot)) onDismiss() }, enabled = row.available, modifier = Modifier.weight(1f)) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(row.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${row.editorTitle ?: "Unavailable notebook"} • ${row.companionTitle ?: "Unavailable notebook"}", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        TextButton({ save(entries.filterIndexed { index, _ -> index != row.index }) }, modifier = Modifier.semanticsLabel("Remove workspace ${row.name}")) { Text("Remove") }
                    }
                    Row {
                        TextButton({ renameIndex = row.index; renameDraft = row.name; renameAttempted = false }, modifier = Modifier.semanticsLabel("Rename workspace ${row.name}")) { Text("Rename") }
                        TextButton({ save(SavedWorkspaceList.move(entries, row.index, -1)) }, enabled = canReorder && row.index > 0, modifier = Modifier.semanticsLabel("Move workspace ${row.name} up")) { Text("Move up") }
                        TextButton({ save(SavedWorkspaceList.move(entries, row.index, 1)) }, enabled = canReorder && row.index < entries.lastIndex, modifier = Modifier.semanticsLabel("Move workspace ${row.name} down")) { Text("Move down") }
                    }
                    if (!row.available) Text("A document in this workspace was deleted or is unavailable.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    renameIndex?.let { index ->
        val error = SavedWorkspaceList.renameError(entries, index, renameDraft)
        fun rename() {
            renameAttempted = true
            if (error == null) {
                save(SavedWorkspaceList.rename(entries, index, renameDraft))
                renameIndex = null
            }
        }
        AlertDialog(
            onDismissRequest = { renameIndex = null },
            title = { Text("Rename workspace") },
            text = {
                OutlinedTextField(renameDraft, { renameDraft = it.take(80) }, label = { Text("Workspace name") }, singleLine = true,
                    isError = renameAttempted && error != null,
                    supportingText = { if (renameAttempted && error != null) Text(error) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { rename() }))
            },
            confirmButton = {
                TextButton(::rename) { Text("Rename") }
            },
            dismissButton = { TextButton({ renameIndex = null }) { Text("Cancel") } }
        )
    }
}

@Composable internal fun LinkedPageOffset(state: FolioState, model: FolioViewModel) {
    val prefs = rememberPrefs()
    val key = AppPrefs.UX_LINK_OFFSET + ".${state.activeId}.${state.companion?.notebookId}"
    val stored by rememberPref(prefs, key) { it.getInt(key, 0) }
    var draft by remember(key, stored) { mutableStateOf(stored.toString()) }
    val offset = draft.toIntOrNull()?.takeIf { it in -99999..99999 }
    fun apply() {
        val value = offset ?: return
        prefs.write { putInt(key, value) }
        model.selectPage(state.pageIndex)
    }
    OutlinedTextField(draft, { draft = it.take(8) }, Modifier.fillMaxWidth(), label = { Text("Companion page offset") }, singleLine = true,
        supportingText = { Text("+2 links editor page 5 to companion page 7. 0 uses the existing PDF page matching.") },
        isError = offset == null,
        // Keep symbol entry available: a phone pad need not offer the minus sign for negative offsets.
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { apply() }),
        trailingIcon = { TextButton(::apply, enabled = offset != null) { Text("Apply") } })
}
