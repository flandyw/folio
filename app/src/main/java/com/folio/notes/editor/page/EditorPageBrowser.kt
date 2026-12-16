@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.editor.page

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.editor.EditorBrowserState
import com.folio.notes.editor.EditorOverlayState
import com.folio.notes.editor.dialogs.EditorPageDialogs
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.model.PageFilter
import com.folio.notes.model.browsePages
import com.folio.notes.model.matchesFilter
import com.folio.notes.model.resolvePageLabel
import com.folio.notes.ui.CollectionSearch
import com.folio.notes.ui.ExpressiveMark
import com.folio.notes.ui.FilledTonalButton
import com.folio.notes.ui.FolioButtonGroup
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton

@Composable internal fun EditorPageBrowser(state: FolioState, model: FolioViewModel, overlays: EditorOverlayState,
    browser: EditorBrowserState, jumpTo: (Int) -> Unit, addPage: () -> Unit, revealNewPage: (Int) -> Unit,
    openPaperMenu: (Boolean) -> Unit, onExport: () -> Unit) {
    var showing by overlays.pageBrowser
    if (!showing) return
    val note = state.active ?: return
    val page = state.page ?: return
    var query by browser.query
    var filter by browser.filter
    var grid by browser.grid
    var jumping by browser.jumpExpanded
    var selection by remember(note.id) { mutableStateOf<Set<String>?>(null) }
    val selected = selection
    fun close() { showing = false; jumping = false }
    fun open(index: Int) { jumpTo(index); close() }
    fun reveal(index: Int) { revealNewPage(index); close() }
    // PDFBox opens the source file, so only request labels for a search or jump.
    var needLabels by remember(note.id) { mutableStateOf(false) }
    LaunchedEffect(jumping, query.isNotBlank()) { if (jumping || query.isNotBlank()) needLabels = true }
    val labels by produceState<Map<Int, String>>(emptyMap(), note.id, needLabels) {
        if (needLabels && note.pages.any { it.pdfIndex != null }) {
            value = try { model.repository.pdfs.pdfPageLabels(note.id) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { emptyMap() }
        }
    }
    val searchResults = remember(note.pages, query, labels) { browsePages(note.pages, labels, query, PageFilter.ALL) }
    val filterCounts = remember(searchResults) { pageFilterCounts(searchResults) }
    val visible = remember(searchResults, filter) {
        if (filter == PageFilter.ALL) searchResults else searchResults.filter { it.value.matchesFilter(filter) }
    }
    val list = rememberLazyGridState()
    LaunchedEffect(grid, query, filter, labels) {
        if (visible.isNotEmpty()) list.scrollToItem(visible.indexOfFirst { it.value.id == page.id }.coerceAtLeast(0))
    }
    val canDrag = !grid && selected == null && query.isBlank() && filter == PageFilter.ALL
    FolioPanel(title = if (selected == null) "Pages" else "${selected.size} selected", onDismissRequest = ::close,
        actions = {
            if (selected == null) {
                IconButton({ jumping = !jumping }) {
                    Icon(if (jumping) FolioIcons.Search else FolioIcons.Hash, if (jumping) "Search pages" else "Go to page")
                }
            }
            IconButton({ grid = !grid }) {
                Icon(if (grid) FolioIcons.List else FolioIcons.Pages, if (grid) "Show page list" else "Show thumbnails")
            }
        }) {
        if (jumping && selected == null) PageJump(browser, note.pages, labels, ::open)
        else CollectionSearch(query, "Find by name, number or PDF label", Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp16),
            { query = it }, { query = "" }, {
                if (selected == null && query.isNotBlank()) visible.singleOrNull()?.let { open(it.index) }
            })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = FolioSpacing.dp16),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
            if (selected == null) TextButton({ jumping = false; selection = emptySet() }) {
                Icon(FolioIcons.Checklist, null, Modifier.size(18.dp))
                Spacer(Modifier.width(FolioSpacing.dp4))
                Text("Select")
            } else {
                TextButton({ selection = null }) { Text("Done") }
                TextButton({ selection = selected + visible.map { it.value.id } }, enabled = visible.isNotEmpty()) {
                    Text(if (visible.size == note.pages.size) "Select all" else "Select results")
                }
                TextButton({ selection = invertPageSelection(selected, visible.map { it.value.id }) },
                    enabled = visible.isNotEmpty()) { Text("Invert") }
                TextButton({ selection = emptySet() }, enabled = selected.isNotEmpty()) { Text("Clear") }
            }
            if (!jumping) PageFilter.entries.forEach { option ->
                com.folio.notes.ui.FilterChip(filter == option, { filter = option },
                    { Text("${option.label} (${filterCounts.getValue(option)})") })
            }
        }
        BrowserPages(list, visible, grid, canDrag, page.id, note, model.thumbnails, selected, model::movePage) { index, command ->
            val item = note.pages[index]
            when (command) {
                PageCommand.OPEN -> if (selected == null) open(index)
                    else selection = if (item.id in selected) selected - item.id else selected + item.id
                PageCommand.NAME -> { overlays.namedPage.value = item; overlays.pageTitle.value = item.title }
                PageCommand.BOOKMARK -> model.togglePageBookmark(item.id)
                PageCommand.FLAG -> model.setPageRedoFlag(note.id, item.id, !item.redoFlag)
                PageCommand.POSITION -> { overlays.movingPage.value = item.id; overlays.destinationPage.value = (index + 1).toString() }
                PageCommand.UP -> model.movePage(index, index - 1)
                PageCommand.DOWN -> model.movePage(index, index + 1)
                PageCommand.INSERT -> reveal(model.insertPage(index + 1))
                PageCommand.DUPLICATE -> model.duplicatePage(index)?.let(::reveal)
                PageCommand.DELETE -> overlays.deletingPage.value = item.id
            }
        }
        if (visible.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp12), horizontalAlignment = Alignment.CenterHorizontally) {
                ExpressiveMark(FolioIcons.SearchOff, 48.dp)
                Text("No pages match", style = MaterialTheme.typography.titleMedium)
                TextButton({ query = ""; filter = PageFilter.ALL; jumping = false }) { Text("Show all pages") }
            }
        }
        if (canDrag && visible.size > 1) {
            Text("Hold a page and drag to reorder", Modifier.padding(horizontal = FolioSpacing.dp16),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected != null) PageSelection(note, model, selected, { selection = null }) { close(); onExport() }
        else FolioButtonGroup(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp8)) {
            clickableItem({ addPage(); close() }, "Add page", icon = { Icon(FolioIcons.Plus, null) })
            clickableItem({ reveal(model.insertPage(state.pageIndex + 1)) }, "Insert after ${state.pageIndex + 1}")
            clickableItem({ model.duplicatePage()?.let(::reveal) ?: close() }, "Duplicate")
            clickableItem({ close(); openPaperMenu(true) }, "Choose paper")
        }
        EditorPageDialogs(note, model, overlays)
    }
}

@Composable private fun PageJump(browser: EditorBrowserState, pages: List<NotePage>, labels: Map<Int, String>, open: (Int) -> Unit) {
    var number by browser.number
    val target = remember(pages, labels, number) { resolvePageLabel(pages, labels, number) }
    val focus = remember { FocusRequester() }
    fun go() { if (target != null) { number = ""; open(target) } }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp16), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        val invalid = number.isNotBlank() && target == null
        OutlinedTextField(number, { number = it.take(100) }, Modifier.weight(1f).focusRequester(focus),
            label = { Text("Page number, name or PDF label") }, singleLine = true, shape = FolioShapes.shape,
            isError = invalid, supportingText = { Text(if (invalid) "Enter a unique page name, number or label." else "Use label:3 for a PDF label or name:12 for a title.") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { go() }))
        FilledTonalButton(::go, enabled = target != null) { Text("Go") }
    }
}

@Composable private fun ColumnScope.BrowserPages(
    list: LazyGridState, visible: List<IndexedValue<NotePage>>, grid: Boolean, canDrag: Boolean, currentId: String,
    note: Notebook, thumbnails: PageThumbnailCache, selection: Set<String>?, move: (Int, Int) -> Unit,
    command: (Int, PageCommand) -> Unit,
) {
    val rowHeight = 112.dp
    val stride = with(LocalDensity.current) { (rowHeight.roundToPx() + FolioSpacing.dp8.roundToPx()).toFloat() }
    val reorder = remember(stride, note.pages.size, canDrag) { PageReorder(stride, note.pages.lastIndex) }
    if (canDrag) reorder.ScrollAtEdges(list)
    if (visible.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false)) {
        val compact = maxWidth < 432.dp
        LazyVerticalGrid(columns = if (grid) GridCells.Adaptive(168.dp) else GridCells.Fixed(1), state = list,
            contentPadding = PaddingValues(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp4),
            horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            items(visible, key = { it.value.id }, contentType = { grid }) { (index, item) ->
                val drag = if (canDrag) reorder.modifier(list, item.id, index, MaterialTheme.colorScheme.primary, move) else Modifier
                PageBrowserItem(note.id, item, index, note.pages.lastIndex, thumbnails, grid, compact, item.id == currentId,
                    selection?.contains(item.id), reorder.source == index, if (grid) Modifier else Modifier.height(rowHeight).then(drag)) {
                    command(index, it)
                }
            }
        }
    }
}
