package com.folio.notes.editor.page

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.editor.dialogs.editorPaperLabel
import com.folio.notes.editor.toolbar.FolioPopover
import com.folio.notes.model.NotePage
import com.folio.notes.model.displayTitle
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.FolioSwipeRow
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.PopoverRow
import com.folio.notes.ui.PopoverTile
import com.folio.notes.ui.SwipeAction

internal enum class PageCommand { OPEN, NAME, BOOKMARK, FLAG, POSITION, UP, DOWN, INSERT, DUPLICATE, DELETE }

@Composable internal fun PageBrowserItem(
    noteId: String, page: NotePage, index: Int, last: Int, thumbnails: PageThumbnailCache,
    grid: Boolean, compact: Boolean, current: Boolean, checked: Boolean?, dragging: Boolean, modifier: Modifier,
    run: (PageCommand) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val bookmark = if (page.bookmarked) FolioIcons.BookmarkFilled else FolioIcons.Bookmark
    val bookmarkLabel = if (page.bookmarked) "Remove bookmark" else "Bookmark page"
    val fill = when {
        checked == true -> colors.primaryContainer
        current && checked == null -> colors.secondaryContainer
        else -> colors.surfaceContainerLowest
    }
    @Composable fun Actions(compact: Boolean = false) {
        if (checked != null) {
            Checkbox(checked, null)
            return
        }
        if (!compact) IconButton({ run(PageCommand.FLAG) }) {
            Icon(if (page.redoFlag) FolioIcons.Flag else FolioIcons.FlagOutline,
                if (page.redoFlag) "Remove practice flag" else "Flag page for practice",
                tint = if (page.redoFlag) colors.primary else colors.onSurfaceVariant)
        }
        if (!compact) IconButton({ run(PageCommand.BOOKMARK) }) {
            Icon(bookmark, "$bookmarkLabel · ${index + 1}", tint = if (page.bookmarked) colors.primary else colors.onSurfaceVariant)
        }
        Box {
            var menu by remember { mutableStateOf(false) }
            IconButton({ menu = true }) { Icon(FolioIcons.MoreVertical, "Page ${index + 1} options") }
            if (menu) PageMenu(page, index, last, { menu = false }) { menu = false; run(it) }
        }
    }
    @Composable fun Card(layout: Modifier) {
        Surface({ run(PageCommand.OPEN) }, layout.semantics {
            if (checked != null) selected = checked
            if (current) stateDescription = "Current page"
        },
            shape = FolioShapes.shape, color = fill, shadowElevation = if (dragging) 6.dp else 0.dp) {
            if (grid) {
                Column(Modifier.padding(FolioSpacing.dp8), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                    PageThumbnail(noteId, page, thumbnails, Modifier.fillMaxWidth().height(152.dp), previewWidth = 144.dp)
                    PageTitle(page, index, current)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) { Actions() }
                }
            } else {
                Row(Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp8),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                    PageThumbnail(noteId, page, thumbnails, Modifier.width(64.dp).aspectRatio(page.width / page.height))
                    Column(Modifier.weight(1f)) {
                        PageTitle(page, index, current)
                        Text(pageDetail(page), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row { Actions(compact) }
                }
            }
        }
    }
    if (grid || checked != null) Card(modifier.fillMaxWidth())
    else FolioSwipeRow(modifier.fillMaxWidth(), shape = FolioShapes.shape,
        startToEnd = SwipeAction(bookmark, bookmarkLabel) { run(PageCommand.BOOKMARK) },
        endToStart = if (last == 0) null else SwipeAction(FolioIcons.Delete, "Delete page", destructive = true) { run(PageCommand.DELETE) },
    ) { Card(Modifier.fillMaxSize()) }
}

@Composable private fun PageTitle(page: NotePage, index: Int, current: Boolean) {
    val label = if (page.title.isBlank()) page.displayTitle(index) else "${index + 1} · ${page.title}"
    Text(if (current) "Open · $label" else label, style = MaterialTheme.typography.titleSmall,
        maxLines = 2, overflow = TextOverflow.Ellipsis)
}

private fun pageDetail(page: NotePage): String = buildList {
    add(if (page.pdfIndex != null) "Imported PDF" else editorPaperLabel(page.paper))
    if (page.loaded) {
        if (page.strokes.isNotEmpty()) add("${page.strokes.size} marks")
        if (page.texts.isNotEmpty()) add("${page.texts.size} text")
        if (page.images.isNotEmpty()) add("${page.images.size} pictures")
        if (size == 1 && page.pdfIndex == null) add("Blank")
    }
}.joinToString(" · ")

@Composable private fun PageMenu(page: NotePage, index: Int, last: Int, dismiss: () -> Unit, run: (PageCommand) -> Unit) {
    FolioPopover(dismiss, width = 320.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            PopoverTile(FolioIcons.Pen, "Rename", Modifier.weight(1f)) { run(PageCommand.NAME) }
            PopoverTile(if (page.bookmarked) FolioIcons.BookmarkFilled else FolioIcons.Bookmark,
                "Bookmark", Modifier.weight(1f), active = page.bookmarked) { run(PageCommand.BOOKMARK) }
            PopoverTile(if (page.redoFlag) FolioIcons.Flag else FolioIcons.FlagOutline,
                if (page.redoFlag) "Clear redo" else "Redo", Modifier.weight(1f), active = page.redoFlag) { run(PageCommand.FLAG) }
        }
        Column {
            PopoverRow(FolioIcons.Reorder, "Move to position…") { run(PageCommand.POSITION) }
            PopoverRow(FolioIcons.ChevronUp, "Move up", enabled = index > 0) { run(PageCommand.UP) }
            PopoverRow(FolioIcons.ChevronDown, "Move down", enabled = index < last) { run(PageCommand.DOWN) }
            PopoverRow(FolioIcons.Plus, "Insert blank page after") { run(PageCommand.INSERT) }
            PopoverRow(FolioIcons.Copy, "Duplicate page") { run(PageCommand.DUPLICATE) }
        }
        HorizontalDivider()
        PopoverRow(FolioIcons.Delete, "Delete page", enabled = last > 0, destructive = true) { run(PageCommand.DELETE) }
    }
}
