@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.folio.notes.editor.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.folio.notes.app.FolioViewModel
import com.folio.notes.model.Notebook
import com.folio.notes.model.displayTitle
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.TextButton

@Composable internal fun BatchPagesPanel(note: Notebook, model: FolioViewModel, onExport: () -> Unit, onDismiss: () -> Unit) {
    var selected by remember(note.id) { mutableStateOf<Set<String>>(emptySet()) }
    var target by remember { mutableStateOf("1") }
    val ids = note.pages.map { it.id }.filter { it in selected }
    val lastStart = com.folio.notes.model.lastPageBlockStart(note.pages.size, ids.size)
    val destination = target.toIntOrNull()?.takeIf { it in 1..lastStart }
    // Shared by the button and the keyboard's Done, so Done never moves what the disabled button would refuse.
    fun move() {
        if (ids.isEmpty() || destination == null) return
        model.movePages(note.id, ids.toSet(), destination - 1)
        onDismiss()
    }
    FolioPanel("Select pages", onDismiss) {
        Column(Modifier.padding(horizontal = FolioSpacing.dp16).fillMaxWidth().weight(1f, false)) {
            Text("${ids.size} of ${note.pages.size} pages selected. Move is one undo step; duplicates and deletions are undone page by page.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                TextButton({ selected = note.pages.map { it.id }.toSet() }, enabled = ids.size < note.pages.size) { Text("Select all") }
                TextButton({ selected = emptySet() }, enabled = ids.isNotEmpty()) { Text("Clear selection") }
                TextButton({
                    ids.forEach { id -> model.state.value.active?.pages?.indexOfFirst { it.id == id }?.takeIf { it >= 0 }?.let(model::duplicatePage) }
                    onDismiss()
                }, enabled = ids.isNotEmpty()) { Text("Duplicate") }
                TextButton({ model.exportSelection = note.pages.indices.filter { note.pages[it].id in selected }.toSet(); onDismiss(); onExport() }, enabled = ids.isNotEmpty()) { Text("Export") }
                TextButton({ ids.asReversed().forEach { id -> model.state.value.active?.pages?.indexOfFirst { it.id == id }?.takeIf { it >= 0 }?.let(model::deletePage) }; model.reportNotice("${com.folio.notes.model.countOf(ids.size, "page")} deleted · Undo brings ${if (ids.size == 1) "it" else "them"} back"); onDismiss() }, enabled = ids.isNotEmpty() && ids.size < note.pages.size) { Text("Delete pages") }
            }
            Row {
                OutlinedTextField(target, { target = it.filter(Char::isDigit).take(8) }, Modifier.weight(1f), label = { Text("Destination page position") }, isError = target.isNotEmpty() && destination == null, supportingText = { Text(if (ids.isEmpty()) "Select pages, then enter where the first one should go." else "The first selected page lands at a position from 1 to $lastStart.") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { move() }), singleLine = true)
                TextButton(::move, enabled = ids.isNotEmpty() && destination != null) { Text("Move") }
            }
            LazyColumn(Modifier.weight(1f, false), contentPadding = PaddingValues(vertical = FolioSpacing.dp8)) {
                itemsIndexed(note.pages, key = { _, page -> page.id }) { index, page ->
                    Row(Modifier.fillMaxWidth().toggleable(page.id in selected, role = Role.Checkbox,
                        onValueChange = { checked -> selected = if (checked) selected + page.id else selected - page.id }).padding(vertical = FolioSpacing.dp8),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(page.id in selected, null)
                        Text(page.displayTitle(index), Modifier.weight(1f), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
