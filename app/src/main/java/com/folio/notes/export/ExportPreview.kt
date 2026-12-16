@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.folio.notes.app.AppPrefs
import com.folio.notes.app.FolioViewModel
import com.folio.notes.settings.rememberPref
import com.folio.notes.settings.rememberPrefs
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Preview a real one-page export through the selected exporter, rather than an editor thumbnail. */
@Composable internal fun ExportPreview(request: PageExportRequest, model: FolioViewModel) {
    val indices = remember(request.indices, request.note.pages.size) {
        normalizeExportIndices(request.indices, request.note.pages.size)
    }
    var open by remember { mutableStateOf(false) }
    TextButton({ open = true }, enabled = indices.isNotEmpty()) { Text("Preview exported appearance") }
    if (!open || indices.isEmpty()) return
    var position by remember(request.note.id, indices) { mutableIntStateOf(0) }
    val pageIndex = indices[position]
    val prefs = rememberPrefs()
    val scale by rememberPref(prefs, AppPrefs.EXPORT_PNG_SCALE) { AppPrefs.pngScale(it.getFloat(AppPrefs.EXPORT_PNG_SCALE, AppPrefs.DEFAULT_PNG_SCALE)) }
    val sample = request.copy(indices = listOf(pageIndex))
    FolioPanel("Export preview · page ${pageIndex + 1}", { open = false }) {
        Column(Modifier.fillMaxWidth().weight(1f, false).padding(FolioSpacing.dp16)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ if (position > 0) position-- }, enabled = position > 0) { Text("Previous") }
                TextButton({ if (position < indices.lastIndex) position++ }, enabled = position < indices.lastIndex) { Text("Next") }
            }
            key(sample, scale) { ExportPreviewSample(sample, model, scale) }
        }
    }
}

@Composable private fun ExportPreviewSample(request: PageExportRequest, model: FolioViewModel, scale: Float) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var bytes by remember { mutableLongStateOf(0) }
    LaunchedEffect(Unit) {
        var rendered: Bitmap? = null
        try {
            val fileBytes = withContext(Dispatchers.IO) {
                val file = File.createTempFile("export-preview-", if (request.format == PageExportFormat.PDF) ".pdf" else ".png", context.cacheDir)
                try {
                    file.outputStream().use { NoteExporter(model.repository).write(it, request, scale, context.applicationContext) }
                    if (request.format == PageExportFormat.PDF) {
                        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                            pdf.openPage(0).use { page ->
                                val factor = minOf(840f / page.width, 1200f / page.height)
                                Bitmap.createBitmap((page.width * factor).toInt().coerceAtLeast(1), (page.height * factor).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { image ->
                                    rendered = image
                                    image.eraseColor(android.graphics.Color.WHITE)
                                    page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                        }
                    } else {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(file.path, bounds)
                        var sample = 1; while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1600) sample *= 2
                        rendered = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: error("Could not render preview")
                    }
                    file.length()
                } finally { file.delete() }
            }
            bitmap = rendered
            bytes = fileBytes
            rendered = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Preview failed"
        } finally {
            rendered?.recycle()
        }
    }
    DisposableEffect(Unit) { onDispose { bitmap?.recycle() } }
    val settings = if (request.format == PageExportFormat.PDF) request.pdfMode else "$scale×"
    val sampleSize = if (bitmap != null) " · sample file ${bytes / 1024} KB" else ""
    Text("${request.format} · $settings$sampleSize", style = MaterialTheme.typography.labelMedium)
    Box(Modifier.fillMaxWidth().height(560.dp), contentAlignment = Alignment.Center) {
        val message = error
        val image = bitmap
        when {
            message != null -> Text(message, color = MaterialTheme.colorScheme.error)
            image != null -> Image(image.asImageBitmap(), "Exported sample with paper, PDF background and annotations", Modifier.fillMaxSize())
            else -> Text("Rendering the exported sample…")
        }
    }
}
