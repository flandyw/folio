@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, kotlinx.coroutines.FlowPreview::class)
package com.folio.notes.editor

import android.content.ClipData
import com.folio.notes.ui.semanticsLabel
import com.folio.notes.ui.FolioIcons
import com.folio.notes.model.countOf
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.app.AppPrefs
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.editor.toolbar.toolLabel
import com.folio.notes.model.NotePage
import com.folio.notes.model.displayTitle
import com.folio.notes.pdf.PdfOutlineEntry
import com.folio.notes.pdf.PdfPageText
import com.folio.notes.pdf.PdfSearch
import com.folio.notes.pdf.PdfSearchHit
import com.folio.notes.pdf.ReferenceSearchPanel
import com.folio.notes.pdf.ReferenceContentsPanel
import com.folio.notes.settings.rememberPref
import com.folio.notes.settings.rememberPrefs
import com.folio.notes.settings.write
import com.folio.notes.storage.NotebookSearchIndex
import com.folio.notes.storage.NotebookTextSearch
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a search read: each page's id and revision in order, and whether handwriting was included. */
internal data class NoteSearchSource(val pages: List<Pair<String, Int>>, val handwriting: Boolean) {
    /**
     * Whether a loaded [snapshot] (id, revision per page) can stand for this source: the same pages in order, none older.
     * A page loaded from disk can report a newer revision than its summary, so newer is accepted; an edit the
     * composition has not seen yet changes the source and restarts the read anyway.
     */
    fun describes(snapshot: List<Pair<String, Int>>): Boolean =
        snapshot.size == pages.size && snapshot.indices.all { i ->
            snapshot[i].first == pages[i].first && snapshot[i].second >= pages[i].second
        }
}

internal enum class DocumentSearchSourceFilter(val label: String, val hitLabel: String = label) {
    ALL("All"),
    PDF("PDF"),
    TYPED_NOTES("Typed notes", "Typed note"),
    HANDWRITING("Handwriting")
}

internal fun List<Pair<DocumentSearchSourceFilter, PdfSearchHit>>.filterBySource(
    filter: DocumentSearchSourceFilter
): List<Pair<DocumentSearchSourceFilter, PdfSearchHit>> =
    if (filter == DocumentSearchSourceFilter.ALL) this else filter { it.first == filter }

internal fun List<Pair<DocumentSearchSourceFilter, PdfSearchHit>>.matchingPages(): List<Int> =
    map { it.second.pageIndex }.distinct()

/** Search hits with what they were computed for: the notebook, the query and the source pages. */
internal class NoteSearchResults(val noteId: String, val query: String, val source: NoteSearchSource,
    val hits: List<Pair<DocumentSearchSourceFilter, PdfSearchHit>>)

/**
 * The hits only while they still describe [query] over [noteId]'s current [source]; otherwise none, so a
 * result from an older query, page list, page revision or handwriting choice never shows or opens the wrong page.
 */
internal fun NoteSearchResults?.validFor(noteId: String, query: String, source: NoteSearchSource): List<Pair<DocumentSearchSourceFilter, PdfSearchHit>>? =
    this?.takeIf { it.noteId == noteId && it.query == query && it.source == source }?.hits?.filter { it.second.pageIndex in source.pages.indices }

@Composable internal fun EditorSearchPanels(state: FolioState, model: FolioViewModel, overlays: EditorOverlayState,
    query: MutableState<String>, pdfOutline: List<PdfOutlineEntry>?, jumpTo: (Int) -> Unit) {
    val note = state.active ?: return
    var noteQuery by query
    var noteSearchOpen by overlays.noteSearch
    var sourceFilter by remember(note.id) { mutableStateOf(DocumentSearchSourceFilter.ALL) }
    var keyboardShortcuts by overlays.keyboardShortcuts
    var pdfSearchOpen by overlays.pdfSearch
    var pdfContentsOpen by overlays.pdfContents
    if (noteSearchOpen) FolioPanel(title = "Find in document", onDismissRequest = { noteSearchOpen = false }) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val prefs = rememberPrefs()
        val handwriting by rememberPref(prefs, AppPrefs.UX_SEARCH_HANDWRITING) { it.getBoolean(AppPrefs.UX_SEARCH_HANDWRITING, AppPrefs.DEFAULT_UX_SEARCH_HANDWRITING) }
        val searchFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { searchFocus.requestFocus() }
        var pages by remember(note.id) { mutableStateOf<List<NotePage>?>(null) }
        // The source the loaded snapshot describes; results computed from it carry it.
        var pagesSource by remember(note.id) { mutableStateOf<NoteSearchSource?>(null) }
        var loadFailed by remember(note.id) { mutableStateOf(false) }
        var pdf by remember(note.id) { mutableStateOf<List<PdfPageText>>(emptyList()) }
        var ocr by remember(note.id) { mutableStateOf<Map<Int, String>>(emptyMap()) }
        var indexProgress by remember { mutableStateOf<String?>(null) }
        var searchError by remember { mutableStateOf<String?>(null) }
        val currentSource = remember(note.pages, handwriting) {
            NoteSearchSource(note.pages.map { it.id to it.revision }, handwriting)
        }
        LaunchedEffect(note.id, currentSource) {
            pages = null; pagesSource = null; loadFailed = false; pdf = emptyList(); ocr = emptyMap(); searchError = null
            val source = currentSource
            try {
                val snapshot = try { model.pagesForSearch(note.id) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { loadFailed = true; throw e }
                // The engine reads its own state, so a snapshot of another page list waits for the restart that follows.
                if (!source.describes(snapshot.map { it.id to it.revision })) return@LaunchedEffect
                pages = snapshot; pagesSource = source
                val embedded = model.repository.pdfs.pdfPageTexts(note.id).associate { it.pageIndex to it.text }
                pdf = snapshot.mapIndexedNotNull { index, page -> page.pdfIndex?.let { PdfPageText(index, embedded[it].orEmpty()) } }
                if (handwriting) snapshot.forEachIndexed { index, page ->
                    if (!page.loaded) return@forEachIndexed
                    indexProgress = "Indexing handwriting ${index + 1} of ${snapshot.size}…"
                    try { ocr = ocr + (index to NotebookSearchIndex.handwriting(context, note.id, page)) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { searchError = "Some handwriting could not be read. Typed and PDF results remain available." }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { searchError = "Some document text could not be read. Try searching again." }
            finally { indexProgress = null }
        }
        var results by remember { mutableStateOf<NoteSearchResults?>(null) }
        var searching by remember { mutableStateOf(false) }
        LaunchedEffect(noteQuery, pages, pdf, ocr) {
            if (noteQuery.isBlank()) { searching = false; return@LaunchedEffect }
            searching = true
            try {
                delay(180)
                val snapshot = pages ?: return@LaunchedEffect
                val source = pagesSource ?: return@LaunchedEffect
                val query = noteQuery
                val pdfTexts = pdf
                val handwritten = ocr.map { PdfPageText(it.key, it.value) }
                results = NoteSearchResults(note.id, query, source, withContext(Dispatchers.Default) {
                    val typed = NotebookTextSearch.search(snapshot, query).map { DocumentSearchSourceFilter.TYPED_NOTES to PdfSearchHit(it.pageIndex, it.matchCount, it.snippet) }
                    val embedded = PdfSearch.search(pdfTexts, query).map { DocumentSearchSourceFilter.PDF to it }
                    val written = PdfSearch.search(handwritten, query).map { DocumentSearchSourceFilter.HANDWRITING to it }
                    (typed + embedded + written).sortedWith(compareBy<Pair<DocumentSearchSourceFilter, PdfSearchHit>> { it.second.pageIndex }.thenBy { it.first.hitLabel })
                })
            } finally { searching = false }
        }
        val current = results.validFor(note.id, noteQuery, currentSource)
        val hits = current.orEmpty().filterBySource(sourceFilter)
        val keyboard = LocalSoftwareKeyboardController.current
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        Column(Modifier.fillMaxWidth().weight(1f, false).padding(horizontal = FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            OutlinedTextField(noteQuery, { noteQuery = it }, Modifier.fillMaxWidth().focusRequester(searchFocus).semanticsLabel("Search this document"), placeholder = { Text("Search PDF text, typed notes and handwriting", maxLines = 1) }, singleLine = true, shape = FolioShapes.shape,
                leadingIcon = { Icon(FolioIcons.Search, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                trailingIcon = { if (noteQuery.isNotEmpty()) TextButton({ noteQuery = "" }) { Text("Clear") } })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                DocumentSearchSourceFilter.entries.forEach { option ->
                    FilterChip(sourceFilter == option, { sourceFilter = option }, { Text(option.label) })
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(handwriting, role = Role.Checkbox,
                onValueChange = { prefs.write { putBoolean(AppPrefs.UX_SEARCH_HANDWRITING, it) } }), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                Checkbox(handwriting, null)
                Text("Search handwriting on this device", style = MaterialTheme.typography.bodyMedium)
            }
            if (indexProgress != null) Text(indexProgress!!, style = MaterialTheme.typography.bodySmall)
            if (searchError != null) Text(searchError!!, color = MaterialTheme.colorScheme.error)
            if (pages?.any { !it.loaded } == true) Text("Some pages are unavailable; results are incomplete.", color = MaterialTheme.colorScheme.error)
            Text(when { loadFailed -> "Not searched: the document couldn't be read."; noteQuery.isBlank() -> "Enter a word or phrase. Results identify their source."; pages == null || searching -> "Searching…"; current == null -> "Searching…"; hits.isEmpty() -> "No matches."; else -> countOf(hits.size, "matching page source") }, style = MaterialTheme.typography.bodySmall)
            LazyColumn(Modifier.weight(1f, false), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), contentPadding = PaddingValues(bottom = FolioSpacing.dp16)) {
                items(hits) { (source, hit) ->
                    Surface(onClick = {
                        overlays.searchMatches.value = hits.matchingPages()
                        overlays.searchMatch.intValue = overlays.searchMatches.value.indexOf(hit.pageIndex).coerceAtLeast(0)
                        overlays.searchCaption.value = noteQuery
                        overlays.searchFromPdf.value = false
                        jumpTo(hit.pageIndex); noteSearchOpen = false
                    }, shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp12)) {
                            Text("${note.pages[hit.pageIndex].displayTitle(hit.pageIndex)} · ${source.hitLabel} · ${countOf(hit.matchCount, "match", "matches")}", style = MaterialTheme.typography.titleSmall)
                            Text(hit.snippet, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Search excerpt", hit.snippet)))
                                }
                            }, modifier = Modifier.align(Alignment.End)) { Text("Copy excerpt") }
                        }
                    }
                }
            }
        }
    }
    if (keyboardShortcuts) FolioPanel("Keyboard shortcuts", { keyboardShortcuts = false }) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            val prefs = rememberPrefs()
            val bindings by rememberPref(prefs, AppPrefs.UX_TOOL_BINDINGS) { EditorKeyBindings.decode(it.getString(AppPrefs.UX_TOOL_BINDINGS, null)) }
            Text("Your tool keys: " + bindings.entries.joinToString(" · ") { "${it.key} ${toolLabel(it.value)}" }, style = MaterialTheme.typography.bodySmall)
            editorShortcutHelp.forEach { (keys, action) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
                    Text(action, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(keys, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    ReferenceSearchPanel(
        open = pdfSearchOpen,
        search = state.pdfSearch, currentIndex = state.pageIndex,
        onQuery = model::searchPdf,
        loadPages = { model.repository.pdfs.pdfPageTexts(note.id) },
        onJump = { index, pages ->
            overlays.searchMatches.value = pages
            overlays.searchMatch.intValue = pages.indexOf(index).coerceAtLeast(0)
            overlays.searchCaption.value = state.pdfSearch.query
            overlays.searchFromPdf.value = true
            jumpTo(index)
            pdfSearchOpen = false
        },
        onDismiss = { pdfSearchOpen = false },
        onFindNotes = {
            sourceFilter = DocumentSearchSourceFilter.ALL
            pdfSearchOpen = false
            noteSearchOpen = true
        }
    )
    if (pdfContentsOpen) ReferenceContentsPanel(
        outline = pdfOutline,
        onOpen = { jumpTo(it); pdfContentsOpen = false },
        onDismiss = { pdfContentsOpen = false }
    )
}

/** Steps through search results above the pages: tap the caption to refine, arrows to move, × to finish. */
@Composable internal fun SearchMatchesBar(overlays: EditorOverlayState, onJump: (Int) -> Unit) {
    if (overlays.searchMatches.value.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        val matches = overlays.searchMatches.value
        val match = overlays.searchMatch.intValue.coerceIn(0, matches.lastIndex)
        // One match has nowhere else to go, so the arrows rest instead of re-jumping to the same page.
        val cycles = matches.size > 1
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = FolioSpacing.dp4),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp2)) {
            Icon(FolioIcons.Search, null, Modifier.padding(horizontal = FolioSpacing.dp8).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                TextButton({ if (overlays.searchFromPdf.value) overlays.pdfSearch.value = true else overlays.noteSearch.value = true }) {
                    Text("${overlays.searchCaption.value} · ${match + 1} of ${matches.size}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton({ val next = (match + matches.size - 1) % matches.size; overlays.searchMatch.intValue = next; onJump(matches[next]) }, enabled = cycles) {
                Icon(FolioIcons.ChevronUp, "Previous matching page")
            }
            IconButton({ val next = (match + 1) % matches.size; overlays.searchMatch.intValue = next; onJump(matches[next]) }, enabled = cycles) {
                Icon(FolioIcons.ChevronDown, "Next matching page")
            }
            IconButton({ overlays.searchMatches.value = emptyList() }) { Icon(FolioIcons.Close, "Close search") }
        }
    }
}
