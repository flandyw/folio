package com.folio.notes.vcaa

import com.folio.notes.ui.FilledTonalButton
import com.folio.notes.ui.FolioIcons
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.folio.notes.model.Notebook
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

internal fun vcaaPreviewDisplayPage(index: Int): Int = index + 1

internal fun vcaaPreviewPreviousIndex(index: Int): Int = (index - 1).coerceAtLeast(0)

internal fun vcaaPreviewNextIndex(index: Int, pageCount: Int): Int = (index + 1).coerceAtMost(pageCount - 1)

/** A downloaded paper held open for page-by-page rendering; `PdfRenderer` is single-threaded, so renders queue on [lock]. */
private class VcaaPreviewDocument(val file: File, private val descriptor: ParcelFileDescriptor, private val renderer: PdfRenderer) {
    private val lock = Mutex()
    val pageCount: Int = renderer.pageCount

    suspend fun render(index: Int, width: Int): Bitmap = withContext(Dispatchers.IO) {
        lock.withLock {
            renderer.openPage(index).use { page ->
                val height = (width * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(Color.WHITE)
                    page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }

    suspend fun aspect(index: Int): Float = withContext(Dispatchers.IO) {
        lock.withLock { renderer.openPage(index).use { it.height.toFloat() / it.width } }
    }

    /** Waits for a render already running on the renderer, so closing never pulls it out from under one. */
    suspend fun close() = withContext(NonCancellable + Dispatchers.IO) {
        lock.withLock {
            runCatching { renderer.close() }
            runCatching { descriptor.close() }
            file.delete()
        }
    }
}

/**
 * Look through an official paper before importing it. The PDF is fetched into the cache (the same
 * VCAA-only, size-bounded download the import uses), pages render as they scroll into view, and the
 * temporary copy is deleted when the preview closes. Nothing is added to the library until Import.
 */
@Composable
internal fun VcaaPreview(exam: VcaaExam, owned: Notebook?, canImport: Boolean, onImport: () -> Unit, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var failure by remember { mutableStateOf<String?>(null) }
    var document by remember { mutableStateOf<VcaaPreviewDocument?>(null) }
    // This effect owns the open document for its whole life: the renderer is recorded the moment it exists, and
    // closing the preview (or another paper or Retry) cancels the effect, whose finally closes whatever was opened,
    // even when cancellation lands between opening and handing the document to the page list.
    LaunchedEffect(exam.url, attempt) {
        failure = null
        val file = File(File(context.cacheDir, "vcaa-preview"), "${UUID.randomUUID()}.pdf")
        var opened: VcaaPreviewDocument? = null
        try {
            withContext(Dispatchers.IO) {
                check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs()) { "Could not prepare the preview folder" }
                downloadVcaaPdf(exam.url, file)
                ensureActive() // dismissed while downloading: do not open the renderer at all
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                opened = try { VcaaPreviewDocument(file, descriptor, PdfRenderer(descriptor)) } catch (e: Exception) { descriptor.close(); throw e }
            }
            document = opened
            awaitCancellation()
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { failure = e.message ?: "Could not load the preview" }
        finally {
            document = null
            opened?.close() ?: file.delete()
        }
    }

    FolioPanel(exam.title, onDismiss, actions = {
        if (owned != null) TextButton({ onDismiss(); onOpen() }) { Text("Open") }
        else FilledTonalButton({ onDismiss(); onImport() }, enabled = canImport) {
            Icon(FolioIcons.Download, null, Modifier.size(18.dp))
            Spacer(Modifier.width(FolioSpacing.dp8))
            Text("Import")
        }
    }) {
        val doc = document
        when {
            failure != null -> Column(Modifier.padding(FolioSpacing.dp16)) {
                Text(failure.orEmpty(), color = MaterialTheme.colorScheme.error)
                TextButton({ attempt++ }) { Text("Retry") }
            }
            doc == null -> Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                Text("Downloading the paper…", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            else -> key(exam.url) {
                val pages = rememberLazyListState()
                val focus = LocalFocusManager.current
                var pageNumber by remember { mutableStateOf("") }
                var invalidPage by remember { mutableStateOf(false) }
                fun go() {
                    val page = pageNumber.trim().toIntOrNull()
                    invalidPage = page == null || page !in 1..doc.pageCount
                    if (page != null && !invalidPage) {
                        focus.clearFocus()
                        pages.requestScrollToItem(page - 1)
                    }
                }

                Text("Preview only, not added to your library",
                    Modifier.padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp4),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (doc.pageCount > 0) {
                    val index = pages.firstVisibleItemIndex
                    val previous = vcaaPreviewPreviousIndex(index)
                    val next = vcaaPreviewNextIndex(index, doc.pageCount)
                    Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp24),
                        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), verticalAlignment = Alignment.CenterVertically) {
                        Text("Page ${vcaaPreviewDisplayPage(index)} of ${doc.pageCount}", Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge)
                        TextButton({ pages.requestScrollToItem(previous) }, enabled = previous != index) { Text("Previous") }
                        TextButton({ pages.requestScrollToItem(next) }, enabled = next != index) { Text("Next") }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp24),
                        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(pageNumber, { pageNumber = it; invalidPage = false }, Modifier.weight(1f),
                            label = { Text("Go to page") }, singleLine = true, shape = FolioShapes.shape,
                            isError = invalidPage,
                            supportingText = {
                                Text(if (invalidPage) "Enter a page from 1 to ${doc.pageCount}." else "Pages 1–${doc.pageCount}")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { go() }))
                        FilledTonalButton(::go, enabled = pageNumber.isNotBlank()) { Text("Go") }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    // Leave room to align a short last page at the top of the list.
                    val lastPageMinHeight = with(LocalDensity.current) {
                        (constraints.maxHeight - 2 * FolioSpacing.dp16.roundToPx()).coerceAtLeast(0).toDp()
                    }
                    LazyColumn(Modifier.fillMaxSize(), state = pages,
                        contentPadding = PaddingValues(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                        itemsIndexed(List(doc.pageCount) { it }, key = { _, page -> page }) { _, page ->
                            if (page == doc.pageCount - 1) {
                                Box(Modifier.heightIn(min = lastPageMinHeight)) { PreviewPage(doc, page) }
                            } else {
                                PreviewPage(doc, page)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewPage(doc: VcaaPreviewDocument, index: Int) {
    var bitmap by remember(doc, index) { mutableStateOf<Bitmap?>(null) }
    var aspect by remember(doc, index) { mutableStateOf(1.414f) }
    var failed by remember(doc, index) { mutableStateOf(false) }
    var attempt by remember(doc, index) { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.roundToPx() }.coerceIn(1, 1400)
        LaunchedEffect(doc, index, width, attempt) {
            failed = false
            try {
                aspect = doc.aspect(index)
                bitmap = doc.render(index, width)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { if (bitmap == null) failed = true }
        }
        DisposableEffect(doc, index) { onDispose { bitmap = null } }
        val image = bitmap
        Box(Modifier.fillMaxWidth().aspectRatio(1f / aspect)
            .background(if (failed && image == null) MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.White), contentAlignment = Alignment.Center) {
            when {
                image != null -> Image(image.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxSize())
                failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Could not show page ${index + 1}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error)
                    TextButton({ attempt++ }) { Text("Retry") }
                }
                else -> CircularProgressIndicator(Modifier.size(24.dp))
            }
        }
    }
}
