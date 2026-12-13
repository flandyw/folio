@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, kotlinx.coroutines.FlowPreview::class)
package com.folio.notes.editor.page

import com.folio.notes.ui.FolioIcons
import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.notes.editor.follow.WritingFollowControl
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.semanticsLabel
import com.folio.notes.model.NotePage
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.PopoverGroup
import com.folio.notes.ui.PopoverRow

@Composable internal fun PageNavigator(
    index: Int, count: Int, singlePage: Boolean, onTurn: (forward: Boolean) -> Unit, onJumpToEnd: (last: Boolean) -> Unit,
    /** Null where there is no single-page view to switch to (split view's other pane). */
    onToggleView: (() -> Unit)?, onBrowse: () -> Unit, modifier: Modifier = Modifier,
) {
    // The writing-follow bar, repurposed: the same floating toolbar container, 44dp height and 40dp circular controls.
    // A second tap inside the settle window is a bounce or a resting palm, not a deliberate turn.
    var lastTap by remember { mutableLongStateOf(0L) }
    fun settled(): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        return (now - lastTap >= 125L).also { if (it) lastTap = now }
    }
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier.height(44.dp).semantics { contentDescription = "Page ${index + 1} of $count" },
        contentPadding = PaddingValues(horizontal = FolioSpacing.dp4, vertical = FolioSpacing.dp2),
    ) {
        if (onToggleView != null) WritingFollowControl(if (singlePage) FolioIcons.Agenda else FolioIcons.Carousel,
            if (singlePage) "Switch to continuous scroll" else "Switch to single page view",
            active = singlePage, onClick = { if (settled()) onToggleView() })
        PageNavigationArrow(false, index > 0, { if (settled()) onTurn(false) }, { if (settled()) onJumpToEnd(false) })
        // Sized for the widest label ("12 / 12") with tabular digits, so the arrows never shift as the page changes.
        val counter = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
        TooltipBox(positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text("Browse pages") } }, state = rememberTooltipState()) {
            // Clipped like its neighbours, so the press ripple is a pill instead of a hard rectangle.
            Box(Modifier.height(40.dp).widthIn(min = 44.dp).clip(FolioShapes.shape)
                .clickable(onClickLabel = "Browse notebook pages", onClick = onBrowse).padding(horizontal = FolioSpacing.dp4),
                contentAlignment = Alignment.Center) {
                Text("$count / $count", style = counter, color = Color.Transparent)
                Text("${index + 1} / $count", textAlign = TextAlign.Center, style = counter, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PageNavigationArrow(true, index < count - 1, { if (settled()) onTurn(true) }, { if (settled()) onJumpToEnd(true) })
    }
}

/** Study and insert/find actions shared by the floating and stacked editor chrome. */
@Composable internal fun NotebookOptionsContent(
    dismiss: () -> Unit, hasPdf: Boolean, saveFailed: Boolean, onRetry: () -> Unit,
    onExam: () -> Unit, onRecordMark: () -> Unit, onTimer: () -> Unit, onInsertImage: () -> Unit,
    onContents: () -> Unit, onSearchNotes: () -> Unit, onFindAction: () -> Unit,
) {
    val run: (() -> Unit) -> Unit = { dismiss(); it() }
    PopoverGroup("Study") {
        PopoverRow(FolioIcons.FactCheck, "Exam details") { run(onExam) }
        PopoverRow(FolioIcons.Grading, "Record a mark") { run(onRecordMark) }
        PopoverRow(FolioIcons.Timer, "Timer & stopwatch") { run(onTimer) }
    }
    PopoverGroup("Insert & find") {
        PopoverRow(FolioIcons.FindInPage, "Find an action") { run(onFindAction) }
        PopoverRow(FolioIcons.ImageAdd, "Insert picture") { run(onInsertImage) }
        // On a PDF page the bar's search looks through the PDF, so typed notes need their own row.
        if (hasPdf) {
            PopoverRow(FolioIcons.FindInPage, "Find in notes") { run(onSearchNotes) }
            PopoverRow(FolioIcons.Bullets, "Contents") { run(onContents) }
        }
    }
    if (saveFailed) PopoverRow(FolioIcons.Save, "Retry save") { run(onRetry) }
}

/**
 * A page preview from the shared cache. The key carries the page's revision, so editing a page
 * simply fetches a new preview, and a preview that was drawn before is shown without reading the
 * page file at all.
 */
@Composable internal fun PageThumbnail(noteId: String, page: NotePage, thumbnails: PageThumbnailCache, modifier: Modifier = Modifier, previewWidth: Dp = 64.dp) {
    val widthPx = with(LocalDensity.current) { previewWidth.roundToPx() }
    var preview by remember(noteId, page.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(noteId, page.id, page.revision, page.loaded, widthPx) {
        preview = thumbnails.thumbnail(noteId, page, widthPx)
    }
    Surface(modifier, shape = FolioShapes.shape, color = Color.White, shadowElevation = 1.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val bitmap = preview
            if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            else if (!page.loaded) LoadingIndicator(Modifier.size(20.dp).semanticsLabel("Loading preview"))
        }
    }
}
