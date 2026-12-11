@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.music

import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioIcons
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton
import com.folio.notes.ui.semanticsLabel
import com.folio.notes.editor.toolbar.EditorGlassSurface
import com.folio.notes.input.guardUiTouches
import com.folio.notes.ui.FolioExpand
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reviewing an imported PDF before it joins Music: the page preview sits on the editor's desk,
 * and each suggested part is a card that expands to its title and pages when ticked.
 */
@Composable internal fun MusicImportPanel(review: MusicImportReview, model: MusicViewModel, busy: Boolean, message: String?) {
    val source = review.source
    // The title a part gets until the user writes their own: the PDF's title plus the instrument.
    fun autoTitle(instrument: String) = if (instrument.isBlank()) source.title else "${source.title} - ${instrument.trim()}"
    var instruments by rememberSaveable(source.id) { mutableStateOf(review.suggestions.map { it.instrument }.ifEmpty { listOf("") }) }
    var titles by rememberSaveable(source.id) { mutableStateOf(instruments.map(::autoTitle)) }
    var ranges by rememberSaveable(source.id) { mutableStateOf(review.suggestions.map { MusicParts.pageLabel(it.pages) }.ifEmpty { listOf("") }) }
    var checked by rememberSaveable(source.id) { mutableStateOf(instruments.map { review.suggestions.isEmpty() }) }
    var previewPage by rememberSaveable(source.id) { mutableIntStateOf(0) }
    // The part the filmstrip edits: tapping a page adds or removes it from this part's range.
    var activePart by rememberSaveable(source.id) { mutableIntStateOf(0) }
    val parsed = ranges.map { runCatching { MusicParts.parsePages(it, source.pages) } }
    val selected = checked.indices.filter { checked[it] }
    val valid = selected.isNotEmpty() && selected.all { titles[it].isNotBlank() && parsed[it].isSuccess }
    // Which part the preview page belongs to, so the user can see the boundary they are checking.
    val previewParts = parsed.indices.filter { parsed[it].getOrNull()?.contains(previewPage) == true }
    val listState = rememberLazyListState()
    val filmstrip = rememberLazyListState()
    val initialParts = remember(source.id) { instruments.size }
    // A part added by hand lands below the fold on a phone, so bring it into view.
    LaunchedEffect(instruments.size) { if (instruments.size > initialParts) listState.animateScrollToItem(instruments.size) }
    fun preview(page: Int) { previewPage = page.coerceIn(0, source.pages - 1) }
    Dialog(onDismissRequest = { if (!busy) model.dismissReview(source.id) },
        // Edge to edge like FolioPanel, so the column's safe-drawing/IME padding lifts it above the keyboard.
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().guardUiTouches(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(start = FolioSpacing.dp24, end = FolioSpacing.dp8, top = FolioSpacing.dp8, bottom = FolioSpacing.dp8),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Choose your parts", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        Text(source.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton({ model.dismissReview(source.id) }, enabled = !busy) {
                        Icon(FolioIcons.Close, if (review.existing) "Cancel" else "Skip this PDF")
                    }
                }
                FolioExpand(busy) { LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp24)) }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val previewContent: @Composable (Modifier) -> Unit = { modifier ->
                        Surface(modifier.padding(FolioSpacing.dp12), shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Column(Modifier.padding(FolioSpacing.dp12), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                MusicPage(model.store.pdf(source.id), previewPage, source.pages, model.pageCache,
                                    onTurn = { forward -> preview(previewPage + if (forward) 1 else -1) },
                                    modifier = Modifier.weight(1f).fillMaxWidth())
                                EditorGlassSurface {
                                    Row(Modifier.padding(horizontal = FolioSpacing.dp4), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton({ preview(previewPage - 1) }, enabled = previewPage > 0) {
                                            Icon(FolioIcons.ChevronLeft, "Previous PDF page")
                                        }
                                        Column(Modifier.widthIn(min = 120.dp).padding(horizontal = FolioSpacing.dp4), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("PDF page ${previewPage + 1} of ${source.pages}", style = MaterialTheme.typography.labelLarge)
                                            Text(previewParts.joinToString(", ") { instruments[it].ifBlank { "Custom part" } }.ifEmpty { "Not in any part" },
                                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
                                        }
                                        IconButton({ preview(previewPage + 1) }, enabled = previewPage < source.pages - 1) {
                                            Icon(FolioIcons.ChevronRight, "Next PDF page")
                                        }
                                    }
                                }
                                if (source.pages > 2) Slider(previewPage.toFloat(), { preview(it.roundToIntSafe()) }, valueRange = 0f..(source.pages - 1).toFloat(),
                                    steps = source.pages - 2,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp8).semanticsLabel("PDF preview page")
                                        .semantics { stateDescription = "Page ${previewPage + 1} of ${source.pages}" })
                                // A filmstrip of every page, so a range can be built by tapping pages rather
                                // than counting them: the active part's pages read as included.
                                val editable = activePart in ranges.indices && checked.getOrNull(activePart) != false &&
                                    (ranges[activePart].isBlank() || parsed[activePart].isSuccess)
                                instruments.getOrNull(activePart)?.let {
                                    val name = it.ifBlank { "Custom part" }
                                    Text(when {
                                        editable -> "Pages of $name: tap a page to add or remove it."
                                        checked.getOrNull(activePart) == false -> "$name isn't included. Tap a page to preview it, or tick the part to choose its pages."
                                        else -> "Fix the page range for $name to choose pages here. Tapping a page previews it."
                                    }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                val activePages = parsed.getOrNull(activePart)?.getOrNull().orEmpty()
                                // Previous/Next, the slider and Show move the preview; bring its tile in only
                                // when it is off the strip, so browsing the strip by hand is never pulled back.
                                LaunchedEffect(previewPage) {
                                    val info = filmstrip.layoutInfo
                                    val tile = info.visibleItemsInfo.find { it.index == previewPage }
                                    if (tile == null || tile.offset < info.viewportStartOffset || tile.offset + tile.size > info.viewportEndOffset)
                                        filmstrip.animateScrollToItem(previewPage)
                                }
                                LazyRow(Modifier.fillMaxWidth(), state = filmstrip, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8),
                                    contentPadding = PaddingValues(horizontal = FolioSpacing.dp4)) {
                                    items((0 until source.pages).toList(), key = { it }) { index ->
                                        FilmstripTile(index = index, file = model.store.pdf(source.id), cache = model.pageCache,
                                            previewed = index == previewPage, included = index in activePages, enabled = !busy,
                                            onClick = {
                                                preview(index)
                                                if (!busy && editable) {
                                                    val next = MusicParts.togglePage(parsed.getOrNull(activePart)?.getOrNull().orEmpty(), index)
                                                    ranges = ranges.toMutableList().also { it[activePart] = MusicParts.pageLabel(next) }
                                                }
                                            })
                                    }
                                }
                            }
                        }
                    }
                    val choices: @Composable (Modifier) -> Unit = { modifier ->
                        LazyColumn(modifier, state = listState, contentPadding = PaddingValues(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Only keep the parts you play", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                                        if (instruments.size > 1) {
                                            val all = checked.all { it }
                                            TextButton({ checked = checked.map { !all } }, enabled = !busy) { Text(if (all) "Clear" else "Select all") }
                                        }
                                    }
                                    Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Row(Modifier.padding(FolioSpacing.dp12), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                                            Icon(FolioIcons.Sparkle, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                            Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                                                Text(review.notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                                Text("Page numbers count every PDF page, covers included. Parts are whole pages, not single staves.",
                                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                            }
                                        }
                                    }
                                    if (message != null && message.startsWith("Music:")) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            items(instruments.indices.toList(), key = { it }) { index ->
                                val on = checked[index]
                                Surface(shape = FolioShapes.shape,
                                    color = if (on) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = if (on) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .5f)) else null) {
                                    Column(Modifier.padding(start = FolioSpacing.dp4, end = FolioSpacing.dp12, top = FolioSpacing.dp4, bottom = FolioSpacing.dp12),
                                        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                        // The header (checkbox, name and pages) toggles the part; Show stays its own action.
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Row(Modifier.weight(1f).heightIn(min = 48.dp)
                                                .toggleable(on, enabled = !busy, role = Role.Checkbox) { value -> checked = checked.toMutableList().also { it[index] = value }; if (value) activePart = index },
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(on, null, enabled = !busy)
                                                Column(Modifier.weight(1f)) {
                                                    Text(instruments[index].ifBlank { "Custom part" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(parsed[index].getOrNull()?.let { "Pages ${ranges[index]} · ${it.size} ${if (it.size == 1) "page" else "pages"}" } ?: "Choose pages",
                                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            TextButton({
                                                if (!busy && parsed[index].isSuccess) { activePart = index; parsed[index].getOrNull()?.firstOrNull()?.let(::preview) }
                                            }, enabled = !busy && parsed[index].isSuccess) {
                                                Icon(FolioIcons.Visible, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp4)); Text("Show")
                                            }
                                        }
                                        review.suggestions.find { it.instrument == instruments[index] && MusicParts.pageLabel(it.pages) == ranges[index] }?.takeIf { it.inferredPages > 0 }?.let {
                                            Text("${it.inferredPages} unlabelled ${if (it.inferredPages == 1) "page was" else "pages were"} added after the heading; check them in the preview.",
                                                Modifier.padding(start = FolioSpacing.dp12), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                        FolioExpand(on) {
                                            Column(Modifier.padding(start = FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                                val rangeFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                                                val titleFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                                                val partKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                                                Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                                    OutlinedTextField(instruments[index], { value ->
                                                        // A title still on its automatic wording follows the instrument as it is typed.
                                                        if (titles[index] == autoTitle(instruments[index])) titles = titles.toMutableList().also { it[index] = autoTitle(value) }
                                                        instruments = instruments.toMutableList().also { it[index] = value }
                                                    },
                                                        Modifier.weight(1f), label = { Text("Instrument / part") }, singleLine = true, enabled = !busy,
                                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words, imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                                                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = { rangeFocus.requestFocus() }))
                                                    OutlinedTextField(ranges[index], { value -> ranges = ranges.toMutableList().also { it[index] = value }; activePart = index },
                                                        Modifier.weight(1f).focusRequester(rangeFocus), label = { Text("Pages, e.g. 3-6, 9") }, singleLine = true, enabled = !busy,
                                                        isError = parsed[index].isFailure,
                                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                                                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = { titleFocus.requestFocus() }))
                                                }
                                                parsed[index].exceptionOrNull()?.let {
                                                    Text(it.message ?: "Check the pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                                }
                                                OutlinedTextField(titles[index], { value -> titles = titles.toMutableList().also { it[index] = value } },
                                                    Modifier.fillMaxWidth().focusRequester(titleFocus), label = { Text("Title in Music") }, singleLine = true, enabled = !busy,
                                                    isError = titles[index].isBlank(), supportingText = { if (titles[index].isBlank()) Text("Give this part a title.") },
                                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { partKeyboard?.hide() }))
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                    TextButton({
                                        instruments = instruments + ""; titles = titles + source.title; ranges = ranges + ""; checked = checked + true
                                        activePart = instruments.lastIndex
                                    }, enabled = !busy) {
                                        Icon(FolioIcons.Plus, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Add a custom part")
                                    }
                                    if (!review.existing) TextButton({ model.keepWhole(source.id) }, enabled = !busy) {
                                        Icon(FolioIcons.Paper, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Keep the complete PDF instead")
                                    }
                                    // Several ticked parts as one: page sets are unioned, never guessed at.
                                    val mergeable = selected.size >= 2 && selected.all { parsed[it].isSuccess }
                                    TextButton({
                                        MusicParts.merged(selected.map { MusicPartRequest(titles[it], instruments[it], parsed[it].getOrThrow()) })?.let { merged ->
                                            val kept = checked.indices.filter { !checked[it] }
                                            instruments = kept.map { instruments[it] } + merged.instrument.ifBlank { "Merged part" }
                                            titles = kept.map { titles[it] } + merged.title.ifBlank { autoTitle(merged.instrument) }
                                            ranges = kept.map { ranges[it] } + MusicParts.pageLabel(merged.pages)
                                            checked = kept.map { false } + true
                                            activePart = instruments.lastIndex
                                        }
                                    }, enabled = !busy && mergeable) {
                                        Icon(FolioIcons.Merge, null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Merge selected parts")
                                    }
                                }
                            }
                        }
                    }
                    if (maxWidth >= 720.dp) Row(Modifier.fillMaxSize()) {
                        previewContent(Modifier.weight(1f).fillMaxHeight()); choices(Modifier.weight(1f).fillMaxHeight())
                    } else Column(Modifier.fillMaxSize()) {
                        previewContent(Modifier.weight(0.45f).fillMaxWidth()); choices(Modifier.weight(0.55f).fillMaxWidth())
                    }
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp12), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                        Text(if (selected.isEmpty()) "Tick the parts you play" else "${selected.size} ${if (selected.size == 1) "part" else "parts"} selected",
                            Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton({ model.dismissReview(source.id) }, enabled = !busy) { Text(if (review.existing) "Cancel" else "Skip PDF") }
                        Button({ model.extractParts(source.id, selected.map { MusicPartRequest(titles[it], instruments[it], parsed[it].getOrThrow()) }) },
                            enabled = valid && !busy) {
                            Text(if (busy) "Preparing parts…" else if (selected.size > 1) "Add ${selected.size} parts" else "Add part")
                        }
                    }
                }
            }
        }
    }
}

/**
 * One page in the import filmstrip: its rendered thumbnail, the page number, whether the active
 * part already holds it, and whether it is the page on the big preview.
 */
@Composable private fun FilmstripTile(index: Int, file: java.io.File, cache: MusicPageCache,
    previewed: Boolean, included: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 52.dp.roundToPx() }
    val bitmap by produceState<Bitmap?>(null, file, index, widthPx) {
        value = withContext(Dispatchers.IO) { runCatching { cache.render(file, index, widthPx) }.getOrNull() }
    }
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    Surface(onClick = onClick, enabled = enabled, shape = FolioShapes.shape,
        color = if (included) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(if (previewed) 2.dp else 1.dp, if (previewed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(52.dp, 68.dp).semantics {
            contentDescription = "PDF page ${index + 1}"
            stateDescription = (if (included) "In this part" else "Not in this part") + if (previewed) ", in preview" else ""
        }) {
        // The tile itself announces the page; its picture and number badge would only repeat it.
        Box(Modifier.clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = .85f),
                modifier = Modifier.align(Alignment.BottomEnd).padding(FolioSpacing.dp2)) {
                Text("${index + 1}", Modifier.padding(horizontal = FolioSpacing.dp4), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun Float.roundToIntSafe() = kotlin.math.round(this).toInt()
