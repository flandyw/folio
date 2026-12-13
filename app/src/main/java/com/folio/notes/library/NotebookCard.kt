@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.folio.notes.library

import com.folio.notes.ui.IconButton
import com.folio.notes.ui.semanticsLabel

import com.folio.notes.ui.FolioIcons
import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.editor.page.PageThumbnailCache
import com.folio.notes.exam.ExamBadges
import com.folio.notes.input.FolioTouch
import com.folio.notes.model.Notebook
import com.folio.notes.ui.FolioActionPopover
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.PopoverRow
import com.folio.notes.ui.PopoverTile
import com.folio.notes.ui.folioSelected

internal data class NotebookEntry(
    val note: Notebook, val folder: String?, val pinned: Boolean, val backupExcluded: Boolean,
    val selecting: Boolean, val selected: Boolean,
) {
    val actionLabel get() = if (selecting) "Toggle selection for ${note.title}" else "Open ${note.title}"
}

@Composable private fun NotebookDetails(entry: NotebookEntry) {
    val note = entry.note
    val pages = note.pages.size
    val summary = listOfNotNull(entry.folder, "$pages ${if (pages == 1) "page" else "pages"}", libraryLastEditedLabel(note.updated))
    Text(summary.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (note.tags.isNotEmpty()) Text(note.tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (entry.backupExcluded) Text("Excluded from library backups", style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable internal fun NotebookRow(
    entry: NotebookEntry, thumbnails: PageThumbnailCache, open: () -> Unit, onLongPress: () -> Unit,
    menu: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val note = entry.note
    val fill by animateColorAsState(if (entry.selected) colors.secondaryContainer else colors.surfaceContainerLow,
        MaterialTheme.motionScheme.fastEffectsSpec(), label = "Notebook selection")
    Surface(shape = FolioShapes.shape, color = fill,
        modifier = Modifier.fillMaxWidth().combinedClickable(onClickLabel = entry.actionLabel, onClick = open, onLongClick = onLongPress)) {
        Row(Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp8),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            if (entry.selecting) Checkbox(entry.selected, null)
            NotebookListThumbnail(note, thumbnails, Modifier.width(44.dp).height(56.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp2)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                    if (entry.pinned) Icon(FolioIcons.Pin, "Pinned", Modifier.size(16.dp), tint = colors.primary)
                    if (note.starred) Icon(FolioIcons.StarFilled, "Favourite", Modifier.size(16.dp), tint = colors.primary)
                    Text(note.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                }
                NotebookDetails(entry)
            }
            menu()
        }
    }
}

@Composable internal fun NotebookCard(
    entry: NotebookEntry, thumbnails: PageThumbnailCache, open: () -> Unit, onLongPress: () -> Unit,
    star: () -> Unit, modifier: Modifier, menu: @Composable () -> Unit,
) {
    val note = entry.note
    val selected = entry.selected
    val selecting = entry.selecting
    Column(modifier) {
        Box {
            NotebookFace(note, thumbnails, Modifier.fillMaxWidth().then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, FolioShapes.shape) else Modifier).combinedClickable(onClickLabel = entry.actionLabel, onClick = open, onLongClick = onLongPress))
            if (entry.pinned) Surface(
                modifier = Modifier.align(Alignment.BottomStart).padding(FolioSpacing.dp8),
                shape = FolioShapes.shape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) { Icon(FolioIcons.Pin, "Pinned", Modifier.padding(FolioSpacing.dp4).size(16.dp)) }
            if (selecting) {
                val checked = selected
                Surface(
                    onClick = open,
                    shape = FolioShapes.shape,
                    color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = .92f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.align(Alignment.TopStart).padding(FolioSpacing.dp8).size(FolioTouch.target).folioSelected(checked).semanticsLabel(if (checked) "Deselect ${note.title}" else "Select ${note.title}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (checked) Icon(FolioIcons.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            } else if (note.starred) {
                // Covers stay clean: only a favorite wears its star, and tapping it takes it off again.
                IconButton(star, modifier = Modifier.align(Alignment.TopEnd)) {
                    Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(FolioIcons.StarFilled, "Remove from favourites", Modifier.padding(FolioSpacing.dp4).size(16.dp))
                    }
                }
            }
        }
        Row(Modifier.padding(top = FolioSpacing.dp8), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).combinedClickable(onClick = open, onLongClick = onLongPress)) {
                Text(note.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                NotebookDetails(entry)
            }
            menu()
        }
        val redoCount = remember(note.pages) { note.pages.count { it.redoFlag } }
        ExamBadges(note, modifier = Modifier.padding(top = FolioSpacing.dp4), redoCount = redoCount)
    }
}

@Composable internal fun NotebookMenu(
    title: String, rename: () -> Unit, move: () -> Unit, delete: () -> Unit,
    examDetails: () -> Unit, recordMark: (() -> Unit)?, duplicate: () -> Unit,
    backupExcluded: Boolean, onBackupToggle: () -> Unit, onChangeCover: () -> Unit, onTags: () -> Unit,
    pinned: Boolean, pin: (() -> Unit)?, createLike: () -> Unit, starred: Boolean, star: () -> Unit,
    openContainingFolder: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton({ menu = true }) { Icon(FolioIcons.MoreVertical, "Options for $title") }
        if (menu) FolioActionPopover(title, { menu = false }) {
            val run: (() -> Unit) -> Unit = { menu = false; it() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                PopoverTile(FolioIcons.Pen, "Rename", Modifier.weight(1f)) { run(rename) }
                PopoverTile(FolioIcons.FolderOpen, "Move", Modifier.weight(1f)) { run(move) }
                PopoverTile(FolioIcons.Copy, "Duplicate", Modifier.weight(1f)) { run(duplicate) }
            }
            openContainingFolder?.let { action -> PopoverRow(FolioIcons.FolderOpen, "Open containing folder") { run(action) } }
            PopoverRow(if (starred) FolioIcons.StarFilled else FolioIcons.Star, if (starred) "Remove from favourites" else "Add to favourites") { run(star) }
            PopoverRow(FolioIcons.AddPage, "Create another like this") { run(createLike) }
            pin?.let { action ->
                PopoverRow(FolioIcons.Pin, if (pinned) "Unpin" else "Pin to top") { run(action) }
            }
            PopoverRow(FolioIcons.Tag, "Tags") { run(onTags) }
            PopoverRow(FolioIcons.FactCheck, "Exam details") { run(examDetails) }
            recordMark?.let { action -> PopoverRow(FolioIcons.Grading, "Record a mark") { run(action) } }
            PopoverRow(FolioIcons.Palette, "Change cover") { run(onChangeCover) }
            PopoverRow(if (backupExcluded) FolioIcons.CloudUpload else FolioIcons.CloudOff,
                if (backupExcluded) "Include in library backups" else "Exclude from library backups") { run(onBackupToggle) }
            HorizontalDivider(Modifier.padding(vertical = FolioSpacing.dp8))
            PopoverRow(FolioIcons.Delete, "Move to Trash", destructive = true) { run(delete) }
        }
    }
}

/**
 * A notebook's face on the shelf: either the first page itself with no book decoration, or the
 * decorative default cover. The first-page cover is drawn from the same preview cache the page
 * browser uses; until that page has been drawn there is nothing to show, so a fresh notebook
 * keeps its decorative cover and its title either way.
 */
@Composable fun NotebookFace(note: Notebook, thumbnails: PageThumbnailCache, modifier: Modifier = Modifier) {
    val preview = if (note.pageCover) rememberNotebookPreview(note, thumbnails, with(LocalDensity.current) { 260.dp.roundToPx() }) else null
    val first = note.pages.firstOrNull()
    // Reserve the page's own aspect up front so the card never jumps when the preview
    // arrives a frame later; the decorative cover simply fills the same box until then.
    val aspect = first?.let { page ->
        val ratio = if (page.height > 0) page.width / page.height else 0.7f
        ratio.coerceIn(0.4f, 1.5f)
    } ?: 0.71f
    val bitmap = preview
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    if (note.pageCover && imageBitmap != null) {
        Box(
            modifier
                .aspectRatio(aspect)
                .clip(FolioShapes.shape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, FolioShapes.shape),
            contentAlignment = Alignment.Center
        ) {
            Image(imageBitmap, "First page preview of ${note.title}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    } else {
        NotebookCover(note, modifier.aspectRatio(aspect), compact = true)
    }
}

/** A compact list row's small preview, falling back to a type icon before one has been drawn. */
@Composable internal fun NotebookListThumbnail(note: Notebook, thumbnails: PageThumbnailCache, modifier: Modifier = Modifier) {
    val preview = rememberNotebookPreview(note, thumbnails, with(LocalDensity.current) { 44.dp.roundToPx() })
    val imageBitmap = remember(preview) { preview?.asImageBitmap() }
    val isPdf = remember(note.pages) { note.pages.any { it.pdfIndex != null } }
    Box(modifier.clip(FolioShapes.shape).background(Color.White), contentAlignment = Alignment.Center) {
        if (imageBitmap != null) Image(imageBitmap, "First page preview of ${note.title}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Icon(if (isPdf) FolioIcons.Pdf else FolioIcons.Book, if (isPdf) "PDF notebook ${note.title}" else "Notebook ${note.title}", tint = Color.DarkGray)
    }
}

/** The first page's preview, drawn once per revision and served from the cache after that. */
@Composable private fun rememberNotebookPreview(note: Notebook, thumbnails: PageThumbnailCache, widthPx: Int): Bitmap? {
    val first = note.pages.firstOrNull()
    var preview by remember(note.id, first?.id, widthPx) { mutableStateOf<Bitmap?>(null) }
    // Keep the previous preview until the new revision arrives so covers never flash blank.
    LaunchedEffect(note.id, first?.id, first?.revision, widthPx) {
        first?.let { preview = thumbnails.thumbnail(note.id, it, widthPx) }
    }
    return preview
}

@Composable fun NotebookCover(note: Notebook, modifier: Modifier = Modifier, compact: Boolean = false) {
    CoverFace(note.title, remember(note.pages) { note.pages.any { it.pdfIndex != null } }, note.cover, modifier, compact)
}
