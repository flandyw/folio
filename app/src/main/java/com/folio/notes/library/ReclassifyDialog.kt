@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.folio.notes.library

import com.folio.notes.ui.FilterChip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.folio.notes.app.FolioViewModel
import com.folio.notes.exam.ExamField
import com.folio.notes.exam.ExamReclassify
import com.folio.notes.input.guardUiTouches
import com.folio.notes.model.hiddenFromLibrary
import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton

private fun ExamField.title() = when (this) {
    ExamField.SUBJECT -> "Subject"; ExamField.YEAR -> "Year"; ExamField.COMPANY -> "Source"
    ExamField.TYPE -> "Type"; ExamField.MARKS_TOTAL -> "Marks"
}

/**
 * Settings › Library › Reclassify notebooks: pick notebooks, run the classifier (optionally with ChatGPT) in the
 * background, then review every suggested field before anything is written.
 */
@Composable
internal fun ReclassifyDialog(model: FolioViewModel, onManageAi: () -> Unit, onDismiss: () -> Unit) {
    val reclassifier = model.reclassifier
    val run by reclassifier.state.collectAsState()
    val state by model.state.collectAsState()
    Dialog(onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(FolioSpacing.dp12), contentAlignment = Alignment.Center) {
            Surface(Modifier.semantics { paneTitle = "Reclassify notebooks" }.widthIn(max = 880.dp).fillMaxWidth().height(maxHeight.coerceAtMost(800.dp)).guardUiTouches(),
                shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(start = FolioSpacing.dp24, end = FolioSpacing.dp12, top = FolioSpacing.dp16, bottom = FolioSpacing.dp8), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Reclassify notebooks", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                            Text(when {
                                run.running -> "Continues in the background if you close this"
                                run.ready -> "Review each suggestion. Nothing changes until you apply."
                                else -> "Choose notebooks to check"
                            }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onDismiss) { Icon(FolioIcons.Close, "Close") }
                    }
                    HorizontalDivider()
                    when {
                        run.running -> Column(Modifier.weight(1f).fillMaxWidth().padding(FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp16, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            ContainedLoadingIndicator(Modifier.size(64.dp))
                            Text("Checked ${run.done} of ${run.total}…", style = MaterialTheme.typography.titleMedium)
                            Text("${run.proposals.size} with suggested changes so far", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            com.folio.notes.chatgpt.ChatGptStreamText(model.chatGpt, Modifier.widthIn(max = 480.dp))
                            OutlinedButton(reclassifier::cancel) { Text("Stop and review what's found") }
                        }
                        run.ready -> Review(run, reclassifier, Modifier.weight(1f))
                        else -> Choose(model, onManageAi, state.notes.filter { !it.hiddenFromLibrary }, run.applied, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Choose(model: FolioViewModel, onManageAi: () -> Unit, notes: List<com.folio.notes.model.Notebook>, applied: String?, modifier: Modifier) {
    var selected by rememberSaveable { mutableStateOf(notes.filter { note -> ExamReclassify.fields.any { !ExamReclassify.has(note.exam, it) } }.map { it.id }.toSet()) }
    var query by rememberSaveable { mutableStateOf("") }
    val ai by model.chatGpt.state.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    // Read from state so switching provider here updates the switch and model list at once.
    val available = ai.accounts.any { it.client == ai.active && it.connected && it.plan }
    var useAi by rememberSaveable { mutableStateOf(available) }
    val shown = notes.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }.sortedBy { it.title.lowercase() }
    Column(modifier) {
        Column(Modifier.padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            applied?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = FolioShapes.shape,
                label = { Text("Search notebooks") }, leadingIcon = { Icon(FolioIcons.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(FolioIcons.Close, "Clear notebook search") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                FilterChip(false, { selected = notes.map { it.id }.toSet() }, { Text("All") })
                FilterChip(false, { selected = notes.filter { note -> ExamReclassify.fields.any { !ExamReclassify.has(note.exam, it) } }.map { it.id }.toSet() }, { Text("Missing details") })
                FilterChip(false, { selected = notes.filter { note -> note.pages.any { it.pdfIndex != null } }.map { it.id }.toSet() }, { Text("PDFs") })
                FilterChip(false, { selected = emptySet() }, { Text("None") })
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = FolioSpacing.dp12)) {
            if (notes.isEmpty()) item {
                Text("Your library has no notebooks yet. Create or import one in Library first.", Modifier.padding(FolioSpacing.dp12), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (shown.isEmpty()) item {
                Column(Modifier.padding(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                    Text("No notebooks match “${query.trim()}”.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ query = "" }) { Text("Clear search") }
                }
            }
            items(shown, key = { it.id }) { note ->
                val on = note.id in selected
                ListItem(headlineContent = { Text(note.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(note.exam.summaryLine().ifBlank { "No exam details" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = { Checkbox(on, null) },
                    modifier = Modifier.toggleable(on, role = Role.Checkbox) { selected = if (it) selected + note.id else selected - note.id })
            }
        }
        HorizontalDivider()
        Column(Modifier.padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            if (ai.accounts.isNotEmpty()) com.folio.notes.chatgpt.ChatGptProviderPicker(ai, model.chatGpt, onManageAi)
            if (available) Row(Modifier.fillMaxWidth().toggleable(useAi, role = Role.Switch) { useAi = it }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ask ${model.chatGpt.name} when unsure", style = MaterialTheme.typography.titleSmall)
                    Text("Sends the cover text of uncertain notebooks. Uses your plan or key.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(useAi, null)
            }
            if (available && useAi) com.folio.notes.chatgpt.ClassifierModelControls(model.chatGpt, Modifier.fillMaxWidth())
            if (!available) TextButton(onManageAi) { Text("Set up AI to double-check uncertain notebooks") }
            Button({ model.reclassifier.start(selected, useAi && available) }, modifier = Modifier.align(Alignment.End), enabled = selected.isNotEmpty()) {
                Icon(FolioIcons.Sparkle, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp8))
                Text("Check ${selected.size} notebook${if (selected.size == 1) "" else "s"}")
            }
        }
    }
}

@Composable
private fun Review(run: ReclassifyState, reclassifier: LibraryReclassifier, modifier: Modifier) {
    val chosen = run.proposals.count { it.chosen.isNotEmpty() }
    Column(modifier) {
        Column(Modifier.padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            Text(buildString {
                append("${run.proposals.size} of ${run.done} checked notebooks have suggestions.")
                if (run.aiFailures > 0) append(" AI couldn't check ${run.aiFailures}; device results are shown for those.")
            }, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                FilterChip(false, reclassifier::chooseGaps, { Text("Only fill empty fields") })
                FilterChip(false, { reclassifier.chooseAll(null, true) }, { Text("Replace existing too") })
                FilterChip(false, { reclassifier.chooseAll(null, false) }, { Text("Clear") })
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp4), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            if (run.proposals.isEmpty()) item { Text("All checked notebooks already match Folio's suggestions.", Modifier.padding(FolioSpacing.dp8)) }
            items(run.proposals, key = { it.noteId }) { proposal ->
                Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(vertical = FolioSpacing.dp4)) {
                        val all = proposal.chosen.containsAll(proposal.changed)
                        Row(Modifier.fillMaxWidth().toggleable(all, role = Role.Checkbox) { reclassifier.chooseAll(proposal.noteId, it) }.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp4),
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(all, null)
                            Text(proposal.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (proposal.byAi) "AI" else "On device", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ExamReclassify.fields.filter { it in proposal.changed }.forEach { field ->
                            val on = field in proposal.chosen
                            val before = ExamReclassify.label(proposal.current, field)
                            Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { reclassifier.choose(proposal.noteId, field, it) }.padding(start = 36.dp, end = FolioSpacing.dp12),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                Checkbox(on, null)
                                Text(field.title(), Modifier.width(64.dp), style = MaterialTheme.typography.labelLarge)
                                // Short values sit side by side; a long subject or source wraps under the old one instead of squeezing it out.
                                FlowRow(Modifier.weight(1f).padding(vertical = FolioSpacing.dp4), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                    if (before.isNotBlank()) Text(before, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textDecoration = if (on) TextDecoration.LineThrough else null)
                                    Text(if (before.isBlank()) "add ${ExamReclassify.label(proposal.suggested, field)}" else "→ ${ExamReclassify.label(proposal.suggested, field)}",
                                        style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp12), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12, Alignment.End)) {
            TextButton(reclassifier::discard) { Text("Discard") }
            Button(reclassifier::apply, enabled = chosen > 0) {
                Text("Apply to $chosen notebook${if (chosen == 1) "" else "s"}")
            }
        }
    }
}
