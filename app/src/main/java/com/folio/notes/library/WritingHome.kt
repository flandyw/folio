@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.library

import com.folio.notes.ui.ExpressiveMark
import com.folio.notes.ui.MarkTone
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.FolioIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.editor.page.PageThumbnailCache
import com.folio.notes.model.Notebook
import com.folio.notes.ui.FolioShapes
import com.folio.notes.workspace.NotebookPositionCodec

/** The home shelf only needs notebook summaries. Scores load on demand in their own collection. */
@Composable internal fun WritingHome(
    notes: List<Notebook>, thumbnails: PageThumbnailCache, roomy: Boolean, enabled: Boolean,
    open: (String) -> Unit, quickNote: () -> Unit, canvas: () -> Unit, importPdf: () -> Unit,
) {
    val recent = remember(notes) { notes.maxByOrNull { it.updated } }
    @Composable fun Actions(modifier: Modifier) {
        Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
            HomeAction("Quick note", FolioIcons.EditNote, MarkTone.Primary, enabled, quickNote)
            HomeAction("Canvas", FolioIcons.Infinity, MarkTone.Secondary, enabled, canvas)
            HomeAction("Import PDF", FolioIcons.Pdf, MarkTone.Tertiary, enabled, importPdf)
        }
    }
    if (roomy && recent != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            ResumeNotebook(recent, thumbnails, open, Modifier.weight(1f))
            Actions(Modifier.width(360.dp))
        }
    } else {
        Actions(Modifier.fillMaxWidth())
        if (recent != null) ResumeNotebook(recent, thumbnails, open, Modifier.fillMaxWidth())
    }
}

@Composable private fun RowScope.HomeAction(
    title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: MarkTone,
    enabled: Boolean, run: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val primary = tone == MarkTone.Primary
    Surface(run, Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp), enabled = enabled,
        shape = FolioShapes.shape, color = if (primary) colors.primary else colors.surfaceContainer,
        contentColor = if (primary) colors.onPrimary else colors.onSurface) {
        Column(Modifier.padding(FolioSpacing.dp8), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4, Alignment.CenterVertically)) {
            ExpressiveMark(icon, 48.dp, tone)
            Text(title, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable private fun ResumeNotebook(note: Notebook, thumbnails: PageThumbnailCache, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // The page the notebook was left on, from the per-notebook position store the editor writes.
    val pageId = remember(note.id, note.pages) {
        NotebookPositionCodec.decode(context.getSharedPreferences("notebook_positions", 0).getString(note.id, null))?.pageId
    }
    val index = remember(note.pages, pageId) { (note.pages.indexOfFirst { it.id == pageId }).coerceAtLeast(0) }
    val page = note.pages.getOrNull(index)
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.roundToPx() }
    var preview by remember(note.id, page?.id, page?.revision, widthPx) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(note.id, page?.id, page?.revision, widthPx) { page?.let { preview = thumbnails.thumbnail(note.id, it, widthPx) } }
    val image = remember(preview) { preview?.asImageBitmap() }
    Surface({ onOpen(note.id) }, modifier, shape = FolioShapes.shape, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Row(Modifier.heightIn(min = 104.dp).padding(FolioSpacing.dp12), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(48.dp).height(64.dp).clip(FolioShapes.shape).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outlineVariant, FolioShapes.shape), contentAlignment = Alignment.Center) {
                if (image != null) Image(image, "Preview of page ${index + 1} of ${note.title}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else Icon(FolioIcons.Book, null, tint = Color.DarkGray)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                Text("Continue writing", style = MaterialTheme.typography.labelLarge)
                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Page ${index + 1} of ${note.pages.size} · ${libraryLastEditedLabel(note.updated)}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(FolioIcons.Forward, null)
        }
    }
}
