package com.folio.notes.vcaa

import com.folio.notes.ui.FilterChip
import com.folio.notes.ui.Button
import com.folio.notes.ui.FilledTonalButton
import com.folio.notes.ui.FolioIcons
import com.folio.notes.model.countOf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.app.AppPrefs
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.exam.ExamType
import com.folio.notes.exam.VceSubject
import com.folio.notes.exam.subjectColor
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton
import com.folio.notes.ui.semanticsLabel
import com.folio.notes.model.Notebook
import com.folio.notes.model.Paper
import com.folio.notes.settings.rememberPref
import com.folio.notes.settings.rememberPrefs
import com.folio.notes.settings.write
import com.folio.notes.ui.EmptyHint
import com.folio.notes.ui.FolioDestinationInset
import com.folio.notes.ui.FolioMenuItem
import com.folio.notes.ui.FolioMenuPopover
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioScreenHeading
import com.folio.notes.ui.FolioSectionHeading
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The catalogue is parsed and indexed once per process; opening the screen again is instant. */
internal object VcaaCatalog {
    @Volatile private var cached: VcaaIndex? = null

    suspend fun load(context: android.content.Context): VcaaIndex = cached ?: withContext(Dispatchers.Default) {
        synchronized(this@VcaaCatalog) {
            cached ?: VcaaIndex(VcaaLibrary.parse(context.applicationContext.assets.open("vcaa-exam-resources.json")
                .bufferedReader().use { it.readText() })).also { cached = it }
        }
    }
}

private sealed interface VcaaRow {
    data class Year(val year: Int?, val count: Int) : VcaaRow
    data class Paper(val exam: VcaaExam) : VcaaRow
}

/**
 * Official past papers, imported directly as PDF notebooks with their exam details filled in. A
 * sidebar destination of its own: searchable subjects down the side (a chooser on a phone), one search box
 * over every paper, and papers grouped by year. Searching runs off the main thread over an index
 * built once ([VcaaIndex]), so typing never waits on it.
 */
@Composable
internal fun VcaaScreen(state: FolioState, model: FolioViewModel, folderId: String?, folderName: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val focus = LocalFocusManager.current
    val gridState = rememberLazyGridState()
    var choosingStudy by rememberSaveable { mutableStateOf(false) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf(false) }
    val index by produceState<VcaaIndex?>(null, loadAttempt) {
        loadError = false
        value = runCatching { VcaaCatalog.load(context) }.onFailure { loadError = true }.getOrNull()
    }
    var study by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    var type by rememberSaveable { mutableStateOf<ExamType?>(null) }
    var availability by rememberSaveable { mutableStateOf(VcaaAvailability.ALL) }
    var provider by rememberSaveable { mutableStateOf<String?>(null) }
    var reportsOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(VcaaSort.NEWEST) }
    var showingShortcuts by rememberSaveable { mutableStateOf(false) }
    val prefs = rememberPrefs()
    val shortcuts by rememberPref(prefs, AppPrefs.VCAA_FILTER_SHORTCUTS) {
        AppPrefs.vcaaFilterShortcuts(it.getString(AppPrefs.VCAA_FILTER_SHORTCUTS, null))
    }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var linkError by remember { mutableStateOf<String?>(null) }
    var previewUrl by rememberSaveable { mutableStateOf<String?>(null) }

    val studies = remember(index, state.notes) { index?.let { VcaaIndex.yoursFirst(it.studies, state.notes) }.orEmpty() }
    val owned = remember(index, state.notes) { index?.owned(state.notes).orEmpty() }
    // Kept (not reset) while a new search runs, so the list never flashes empty between keystrokes;
    // the result carries the inputs it answers so bulk actions wait until it matches the current ones.
    val searchKey = listOf(query, study, year, type, provider, reportsOnly, availability, sort, owned)
    val result by produceState<Pair<List<Any?>, List<VcaaRow>>?>(null, index, searchKey) {
        val ready = index ?: return@produceState
        value = searchKey to withContext(Dispatchers.Default) {
            val found = ready.search(query, study, year, type, provider, reportsOnly, availability, owned, sort)
            // Ranked results (several subjects, typed words) are not in year order, so no year headings there.
            if (sort == VcaaSort.SUBJECT || (sort == VcaaSort.NEWEST && study == null && query.isNotBlank())) found.map { VcaaRow.Paper(it) } else buildList {
                var last: Int? = -1
                found.groupBy { it.year }.forEach { (y, papers) ->
                    if (y != last) add(VcaaRow.Year(y, papers.size))
                    last = y
                    papers.forEach { add(VcaaRow.Paper(it)) }
                }
            }
        }
    }
    val rows = result?.second
    val rowsCurrent = result?.first == searchKey
    var searchStarted by remember { mutableStateOf(false) }
    LaunchedEffect(query, study, year, type, provider, reportsOnly, availability, sort) {
        if (searchStarted) gridState.scrollToItem(0)
        searchStarted = true
    }
    val currentFilters = VcaaFilterSet(study, year, type, query, provider, availability, reportsOnly, sort)
    val hasFilters = !currentFilters.isEmpty
    // The count and sort label describe only a finished search for the current inputs; stale cards stay meanwhile.
    val paperCount = if (rowsCurrent) rows?.count { it is VcaaRow.Paper } else null
    val canImport = !state.busy && !state.loading && !state.loadFailed
    val pickedSet = remember(picked) { picked.toSet() }
    val selectable = remember(rows, owned, index) {
        rows.orEmpty().mapNotNull { (it as? VcaaRow.Paper)?.exam }.filter { index?.ownedBy(it, owned) == null }
    }
    // Selection spans filters and subjects; imported papers drop out as ownership changes.
    val selected = remember(index, owned, pickedSet) {
        index?.exams.orEmpty().filter { it.url in pickedSet && index?.ownedBy(it, owned) == null }
    }
    val allVisiblePicked = selectable.isNotEmpty() && selectable.all { it.url in pickedSet }
    fun import(papers: List<VcaaExam>) {
        if (!canImport || papers.isEmpty()) return
        model.importVcaaPapers(folderId, papers)
        selecting = false; picked = emptyList()
    }
    fun applyFilters(filters: VcaaFilterSet) {
        study = filters.study; year = filters.year; type = filters.type; query = filters.query
        provider = filters.provider; availability = filters.availability; reportsOnly = filters.reportsOnly; sort = filters.sort
    }
    fun resetFilters() = applyFilters(VcaaFilterSet())
    fun saveShortcuts(next: List<VcaaFilterShortcut>) {
        prefs.write { putString(AppPrefs.VCAA_FILTER_SHORTCUTS, VcaaFilterShortcuts.encode(next)) }
    }
    fun openResource(url: String) {
        linkError = null
        runCatching { uriHandler.openUri(url) }.onFailure {
            linkError = "Could not open the document. Check that a browser is installed."
        }
    }

    BackHandler(selecting) { selecting = false; picked = emptyList() }
    BackHandler(!selecting && query.isNotEmpty()) { query = ""; focus.clearFocus() }
    Column(modifier.fillMaxSize()) {
        FolioScreenHeading("VCAA exams",
            subtitle = {
                Text(
                    listOfNotNull(index?.let { "${it.exams.size} official papers" }, "importing into ${folderName ?: "Library"}").joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }) {
            if (index != null) TextButton({ selecting = !selecting; picked = emptyList() }, enabled = canImport || selecting) {
                Icon(if (selecting) FolioIcons.Close else FolioIcons.Checklist, null, Modifier.size(18.dp))
                Spacer(Modifier.width(FolioSpacing.dp8))
                Text(if (selecting) "Done" else "Select")
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 720.dp
            Row(Modifier.fillMaxSize()) {
                if (wide && index != null) {
                    SubjectList(studies, index?.studyCounts.orEmpty(), index?.exams?.size ?: 0, study, { study = it },
                        Modifier.width(248.dp).fillMaxHeight())
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(Modifier.padding(horizontal = FolioDestinationInset), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                        val searchLabel = if (study != null) "Search $study" else "Search every subject, year and paper"
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().semanticsLabel(searchLabel), singleLine = true, shape = FolioShapes.shape,
                            placeholder = { Text(searchLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(FolioIcons.Search, null) },
                            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(FolioIcons.Close, "Clear search") } },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }))
                        if (!wide && index != null) {
                            OutlinedButton({ choosingStudy = true }, Modifier.fillMaxWidth()) {
                                Icon(FolioIcons.School, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(FolioSpacing.dp8))
                                Text(study ?: "All subjects", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(FolioIcons.ChevronDown, null, Modifier.size(18.dp))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                            if (index != null) AssistChip(
                                onClick = { focus.clearFocus(); showingShortcuts = true },
                                label = { Text("Saved filters") },
                                leadingIcon = { Icon(FolioIcons.Bookmark, null, Modifier.size(18.dp)) },
                            )
                            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                YearFilter(year, index?.years.orEmpty()) { year = it }
                                index?.types.orEmpty().forEach { option ->
                                    FilterChip(type == option, { type = if (type == option) null else option }, { Text(option.label) })
                                }
                                ChoiceFilter(provider ?: "All sessions", provider != null, listOf<String?>(null) + index?.providers.orEmpty(),
                                    { it ?: "All sessions" }, { it == provider }) { provider = it }
                                ChoiceFilter(availability.label, availability != VcaaAvailability.ALL, VcaaAvailability.entries,
                                    { it.label }, { it == availability }) { availability = it }
                                FilterChip(reportsOnly, { reportsOnly = !reportsOnly }, { Text("With reports or guides") })
                                ChoiceFilter(sort.label, sort != VcaaSort.NEWEST, VcaaSort.entries,
                                    { it.label }, { it == sort }) { sort = it }
                            }
                        }
                        linkError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                        if (index != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(paperCount?.let { "$it ${if (it == 1) "paper" else "papers"} · ${sort.label.lowercase()}" } ?: if (rows != null) "Searching…" else "",
                                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (hasFilters) TextButton({ resetFilters() }) { Text("Clear all") }
                        }
                    }
                    // The previous search's cards stay below while this one runs, with their controls disabled.
                    if (!loadError && !rowsCurrent && !rows.isNullOrEmpty()) LinearProgressIndicator(
                        Modifier.fillMaxWidth().padding(horizontal = FolioDestinationInset).semanticsLabel("Updating papers"))
                    when {
                        loadError -> Column(Modifier.padding(FolioDestinationInset)) {
                            Text("Could not load the VCAA catalogue.", color = MaterialTheme.colorScheme.error)
                            TextButton({ loadAttempt++ }) { Text("Retry") }
                        }
                        // A stale empty result would claim the new filters match nothing, so wait for the search instead.
                        rows == null || (!rowsCurrent && rows.isEmpty()) -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(FolioDestinationInset))
                        rows.orEmpty().isEmpty() -> Column(Modifier.padding(FolioDestinationInset), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                            EmptyHint("No matching papers. Try another search or clear the filters.", Modifier.padding(top = FolioSpacing.dp16))
                            TextButton({ resetFilters() }) { Text("Clear search and filters") }
                        }
                        else -> LazyVerticalGrid(
                            GridCells.Adaptive(if (wide) 300.dp else 280.dp), Modifier.weight(1f).fillMaxWidth(), state = gridState,
                            contentPadding = PaddingValues(start = FolioDestinationInset, end = FolioDestinationInset, top = FolioSpacing.dp8,
                                bottom = FolioSpacing.dp24),
                            horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12),
                        ) {
                            items(rows.orEmpty(), key = { row -> when (row) { is VcaaRow.Year -> "y${row.year}"; is VcaaRow.Paper -> row.exam.url } },
                                span = { row -> if (row is VcaaRow.Year) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                                contentType = { it::class }) { row ->
                                when (row) {
                                    is VcaaRow.Year -> FolioSectionHeading(row.year?.toString() ?: "Undated", Modifier.padding(top = FolioSpacing.dp8)) {
                                        Text("${row.count}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    is VcaaRow.Paper -> {
                                        val exam = row.exam
                                        val notebook = index?.ownedBy(exam, owned)
                                        // Cards from the previous search stay so the grid never flickers, but their controls are disabled until the new one lands.
                                        PaperCard(exam, notebook, showStudy = study == null, selecting = selecting, checked = exam.url in pickedSet,
                                            current = rowsCurrent, canImport = canImport,
                                            onToggle = { picked = if (exam.url in pickedSet) picked - exam.url else picked + exam.url },
                                            onPreview = { previewUrl = exam.url },
                                            onImport = { import(listOf(exam)) },
                                            onOpen = { notebook?.let { model.open(it.id) } },
                                            onReport = { openResource(it) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (choosingStudy) FolioPanel("Choose a subject", { choosingStudy = false }) {
            SubjectList(studies, index?.studyCounts.orEmpty(), index?.exams?.size ?: 0, study,
                { study = it; choosingStudy = false }, Modifier.fillMaxWidth().weight(1f, fill = false))
        }
        if (showingShortcuts) VcaaShortcutPanel(
            shortcuts, currentFilters, onDismiss = { showingShortcuts = false },
            onChange = ::saveShortcuts,
            onApply = { filters ->
                applyFilters(filters)
                showingShortcuts = false
            },
        )
        previewUrl?.let { url ->
            index?.exams?.firstOrNull { it.url == url }?.let { exam ->
                VcaaPreview(exam, index?.ownedBy(exam, owned), canImport, onImport = { import(listOf(exam)) },
                    onOpen = { index?.ownedBy(exam, owned)?.let { model.open(it.id) } }, onDismiss = { previewUrl = null })
            } ?: run { if (index != null) previewUrl = null } // only a loaded catalogue can say the paper is gone
        }
        if (selecting) Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 3.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp8)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({
                        val visible = selectable.map { it.url }.toSet()
                        picked = if (allVisiblePicked) picked.filterNot { it in visible } else (picked + visible).distinct()
                    }, enabled = rowsCurrent && selectable.isNotEmpty() && canImport) {
                        Text(if (allVisiblePicked) "Deselect visible" else "Select ${selectable.size} visible")
                    }
                    Spacer(Modifier.weight(1f))
                    if (picked.isNotEmpty()) TextButton({ picked = emptyList() }) { Text("Clear selection") }
                }
                Button({ import(selected) }, Modifier.fillMaxWidth(), enabled = selected.isNotEmpty() && canImport) {
                    Icon(FolioIcons.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(FolioSpacing.dp8))
                    Text(if (selected.isEmpty()) "Choose papers" else "Import ${countOf(selected.size, "selected paper")}")
                }
            }
        }
    }
}

@Composable
private fun VcaaShortcutPanel(
    shortcuts: List<VcaaFilterShortcut>, current: VcaaFilterSet, onDismiss: () -> Unit,
    onChange: (List<VcaaFilterShortcut>) -> Unit, onApply: (VcaaFilterSet) -> Unit,
) {
    val focus = LocalFocusManager.current
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    var editingName by rememberSaveable { mutableStateOf<String?>(null) }
    val name = draft
    val targetName = editingName
    val filters = if (targetName == null) current else shortcuts.firstOrNull { it.name == targetName }?.filters
    val error = name?.let { VcaaFilterShortcuts.nameError(it, shortcuts, targetName) }
    val canSave = name != null && error == null && filters?.isEmpty == false
    fun cancelEdit() {
        focus.clearFocus()
        draft = null
        editingName = null
    }
    fun save() {
        if (!canSave) return
        val next = if (targetName == null) shortcuts + VcaaFilterShortcut(name.trim(), filters)
            else VcaaFilterShortcuts.rename(shortcuts, targetName, name)
        if (next != shortcuts) onChange(next)
        cancelEdit()
    }
    val title = when {
        name == null -> "Saved filters"
        targetName == null -> "Save current filters"
        else -> "Rename saved filter"
    }
    FolioPanel(title, onDismiss) {
        Column(Modifier.padding(start = FolioSpacing.dp24, end = FolioSpacing.dp24, bottom = FolioSpacing.dp16),
            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            if (name != null) {
                filters?.let {
                    Text(it.summary(), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                OutlinedTextField(name, { draft = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Shortcut name") },
                    isError = name.isNotEmpty() && error != null,
                    supportingText = if (name.isNotEmpty() && error != null) ({ Text(error) }) else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(::cancelEdit) { Text("Cancel") }
                    Button(::save, enabled = canSave) { Text(if (targetName == null) "Save" else "Rename") }
                }
            } else {
                Text(if (current.isEmpty) "Search, change a filter or change the sort order to save a shortcut."
                    else "Shortcuts save your search, filters and sort order on this device.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (shortcuts.isNotEmpty()) LazyColumn(Modifier.weight(1f, fill = false)) {
                    itemsIndexed(shortcuts, key = { _, shortcut -> shortcut.name }) { index, shortcut ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Surface(onClick = { onApply(shortcut.filters) }, modifier = Modifier.weight(1f),
                                shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp8)) {
                                    Text(shortcut.name, style = MaterialTheme.typography.titleSmall)
                                    Text(shortcut.filters.summary(), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            VcaaShortcutActions(
                                shortcut.name, canMoveUp = index > 0, canMoveDown = index < shortcuts.lastIndex,
                                onRename = { editingName = shortcut.name; draft = shortcut.name },
                                onMove = { onChange(VcaaFilterShortcuts.move(shortcuts, shortcut.name, it)) },
                                onRemove = { onChange(shortcuts - shortcut) },
                            )
                        }
                    }
                }
                TextButton({ draft = "" }, enabled = !current.isEmpty) {
                    Icon(FolioIcons.BookmarkAdd, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(FolioSpacing.dp8))
                    Text("Save current filters")
                }
            }
        }
    }
}

@Composable
private fun VcaaShortcutActions(
    name: String, canMoveUp: Boolean, canMoveDown: Boolean,
    onRename: () -> Unit, onMove: (Int) -> Unit, onRemove: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton({ expanded = true }) { Icon(FolioIcons.MoreVertical, "Actions for $name") }
        FolioMenuPopover(expanded, { expanded = false }, title = name) {
            FolioMenuItem({ Text("Rename") }, { expanded = false; onRename() },
                leadingIcon = { Icon(FolioIcons.Pencil, null) })
            FolioMenuItem({ Text("Move up") }, { expanded = false; onMove(-1) },
                leadingIcon = { Icon(FolioIcons.ChevronUp, null) }, enabled = canMoveUp)
            FolioMenuItem({ Text("Move down") }, { expanded = false; onMove(1) },
                leadingIcon = { Icon(FolioIcons.ChevronDown, null) }, enabled = canMoveDown)
            FolioMenuItem({ Text("Remove") }, { expanded = false; onRemove() },
                leadingIcon = { Icon(FolioIcons.Delete, null) }, destructive = true)
        }
    }
}

private fun VcaaFilterSet.summary(): String = buildList {
    add(study ?: "All subjects")
    add(year?.toString() ?: "All years")
    add(type?.label ?: "All paper types")
    if (query.isNotBlank()) add("Search: ${query.trim()}")
    provider?.let { add(it) }
    if (availability != VcaaAvailability.ALL) add(availability.label)
    if (reportsOnly) add("With reports or guides")
    if (sort != VcaaSort.NEWEST) add(sort.label)
}.joinToString(" · ")

@Composable
private fun SubjectList(studies: List<String>, counts: Map<String, Int>, total: Int, current: String?, onPick: (String?) -> Unit, modifier: Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val visible = remember(studies, query) { VcaaIndex.matchingStudies(studies, query) }
    Column(modifier) {
        OutlinedTextField(query, { query = it },
            Modifier.fillMaxWidth().padding(start = FolioDestinationInset, end = FolioSpacing.dp8, bottom = FolioSpacing.dp8).semanticsLabel("Find a subject"),
            singleLine = true, shape = FolioShapes.shape, placeholder = { Text("Find a subject", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(FolioIcons.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(FolioIcons.Close, "Clear subject search") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }))
        LazyColumn(Modifier.weight(1f, fill = false).selectableGroup(),
            contentPadding = PaddingValues(start = FolioDestinationInset, end = FolioSpacing.dp8, bottom = FolioSpacing.dp24),
            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp2)) {
            item(key = "all") { SubjectRow("All subjects", total, null, current == null) { onPick(null) } }
            items(visible, key = { it }) { name -> SubjectRow(name, counts[name] ?: 0, VcaaLibrary.subjectFor(name), current == name) { onPick(name) } }
            if (visible.isEmpty()) item {
                Text("No matching subjects. Try a different name.", Modifier.padding(FolioSpacing.dp12),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SubjectRow(name: String, count: Int, subject: VceSubject?, selected: Boolean, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clip(FolioShapes.shape).selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = FolioShapes.shape, color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(FolioSpacing.dp12), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (subject != null) subjectColor(subject) else MaterialTheme.colorScheme.outlineVariant))
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else null)
            Text("$count", Modifier.semanticsLabel(countOf(count, "paper")), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PaperCard(
    exam: VcaaExam, owned: Notebook?, showStudy: Boolean, selecting: Boolean, checked: Boolean, current: Boolean, canImport: Boolean,
    onToggle: () -> Unit, onPreview: () -> Unit, onImport: () -> Unit, onOpen: () -> Unit, onReport: (String) -> Unit,
) {
    // Opening a paper you own never waits on an import; only importing and picking do.
    val enabled = current && canImport
    val pickable = selecting && owned == null
    Surface(
        Modifier.fillMaxWidth().then(if (pickable) Modifier.toggleable(checked, enabled, Role.Checkbox, onValueChange = { onToggle() }) else Modifier),
        shape = FolioShapes.shape,
        color = if (pickable && checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (pickable && checked) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(subjectColor(exam.tags.subject)))
            Column(Modifier.weight(1f).padding(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    if (selecting) Checkbox(checked && owned == null, null, enabled = enabled && owned == null)
                    Column(Modifier.weight(1f)) {
                        Text(listOfNotNull(exam.year?.toString(), exam.type.label).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
                        if (showStudy) Text(exam.studyName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (exam.provider != "VCAA") Text(exam.provider.removePrefix("VCAA ").ifBlank { exam.provider }, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary)
                }
                Text(exam.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    exam.tags.marksTotal?.let {
                        Text("$it marks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(FolioSpacing.dp8))
                    }
                    if (owned != null) {
                        Icon(FolioIcons.CheckCircle, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(FolioSpacing.dp4))
                        Text("In your library", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    var resourcesExpanded by remember { mutableStateOf(false) }
                    Box {
                        TextButton({ resourcesExpanded = true }, enabled = current) {
                            Icon(FolioIcons.Paper, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(FolioSpacing.dp8))
                            Text(if (exam.reports.isEmpty()) "Exam PDF" else "Reports & PDF")
                        }
                        // A menu left open when the card goes stale closes rather than acting for the old search.
                        LaunchedEffect(current) { if (!current) resourcesExpanded = false }
                        FolioMenuPopover(resourcesExpanded && current, { resourcesExpanded = false }, title = "Official documents") {
                            FolioMenuItem({ Text("Original exam PDF") }, {
                                resourcesExpanded = false; if (current) onReport(exam.url)
                            })
                            exam.reports.forEach { (label, url) ->
                                FolioMenuItem({ Text(label) }, { resourcesExpanded = false; if (current) onReport(url) })
                            }
                        }
                    }
                    TextButton(onPreview, enabled = current) {
                        Icon(FolioIcons.Visible, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(FolioSpacing.dp8))
                        Text("Preview")
                    }
                }
                if (!selecting) {
                    if (owned != null) FilledTonalButton(onOpen, Modifier.fillMaxWidth(), enabled = current) { Text("Open in library") }
                    else FilledTonalButton(onImport, Modifier.fillMaxWidth(), enabled = enabled) {
                        Icon(FolioIcons.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(FolioSpacing.dp8))
                        Text("Import paper")
                    }
                }
            }
        }
    }
}

@Composable
private fun YearFilter(year: Int?, years: List<Int>, onChange: (Int?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(year != null, { expanded = true }, { Text(year?.toString() ?: "Any year") },
            trailingIcon = { Icon(FolioIcons.ChevronDown, null, Modifier.size(18.dp)) })
        FolioMenuPopover(expanded, { expanded = false }, title = "Year") {
            FolioMenuItem({ Text("Any year") }, { onChange(null); expanded = false }, selected = year == null)
            years.forEach { option -> FolioMenuItem({ Text(option.toString()) }, { onChange(option); expanded = false }, selected = year == option) }
        }
    }
}

/** Shared compact menu for catalogue filters, with the current choice announced and marked. */
@Composable
private fun <T> ChoiceFilter(
    label: String, active: Boolean, options: List<T>, optionLabel: (T) -> String,
    isSelected: (T) -> Boolean, onChange: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(active, { expanded = true }, { Text(label) },
            trailingIcon = { Icon(FolioIcons.ChevronDown, null, Modifier.size(18.dp)) })
        FolioMenuPopover(expanded, { expanded = false }, title = label) {
            options.forEach { option ->
                FolioMenuItem({ Text(optionLabel(option)) }, { onChange(option); expanded = false }, selected = isSelected(option))
            }
        }
    }
}
