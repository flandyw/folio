package com.folio.notes.editor.page

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.folio.notes.app.FolioViewModel
import com.folio.notes.model.Notebook
import com.folio.notes.model.countOf
import com.folio.notes.model.lastPageBlockStart
import com.folio.notes.ui.FilledTonalButton
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.TextButton

/** Selection follows page identities across filters, view changes and reordering. */
@Composable internal fun PageSelection(
    note: Notebook, model: FolioViewModel, selected: Set<String>, finish: () -> Unit, export: () -> Unit,
) {
    val indices = remember(note.pages, selected) { note.pages.indices.filter { note.pages[it].id in selected } }
    var move by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    val enabled = indices.isNotEmpty()
    val canDelete = enabled && indices.size < note.pages.size
    val count = countOf(indices.size, "page")
    // Working backwards keeps earlier positions stable. Check identity again at dispatch.
    fun applyToSelection(action: (Int) -> Unit) {
        for (index in indices.asReversed()) {
            val live = model.state.value.active ?: break
            if (live.id != note.id || live.pages.getOrNull(index)?.id != note.pages[index].id) break
            action(index)
        }
        finish()
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(FolioSpacing.dp12),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
        FilledTonalButton({ model.exportSelection = indices.toSet(); export() }, enabled = enabled) {
            Icon(FolioIcons.Share, null, Modifier.size(18.dp))
            Spacer(Modifier.width(FolioSpacing.dp8))
            Text("Export")
        }
        TextButton({ move = true }, enabled = enabled) { Text("Move") }
        TextButton({ applyToSelection { model.duplicatePage(it) } }, enabled = enabled) { Text("Duplicate") }
        TextButton({ delete = true }, enabled = canDelete,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete pages") }
    }
    if (move) {
        var input by remember { mutableStateOf("") }
        val lastStart = lastPageBlockStart(note.pages.size, indices.size)
        val target = input.toIntOrNull()?.takeIf { it in 1..lastStart }
        fun commit() {
            if (target == null || !enabled) return
            model.movePages(note.id, selected, target - 1)
            finish()
        }
        AlertDialog(onDismissRequest = { move = false }, title = { Text("Move $count") },
            text = {
                OutlinedTextField(input, { input = it.filter(Char::isDigit).take(8) }, singleLine = true, shape = FolioShapes.shape,
                    label = { Text("Destination position") }, supportingText = { Text("First selected page can start at 1 to $lastStart") },
                    isError = input.isNotEmpty() && target == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commit() }))
            },
            confirmButton = { TextButton(::commit, enabled = enabled && target != null) { Text("Move") } },
            dismissButton = { TextButton({ move = false }) { Text("Cancel") } })
    }
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Delete $count?") },
        text = { Text("This includes selected pages hidden by the current filter.") },
        confirmButton = {
            TextButton({ applyToSelection(model::deletePage) }, enabled = canDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        }, dismissButton = { TextButton({ delete = false }) { Text("Cancel") } })
}
