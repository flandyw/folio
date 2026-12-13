package com.folio.notes.editor.toolbar

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.folio.notes.app.AppPrefs
import com.folio.notes.editor.applyTool
import com.folio.notes.ink.InkView
import com.folio.notes.input.LocalStylusActivity
import com.folio.notes.model.*
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton

/** Owned by the open tool panel. No document id, writer, recognition job or persisted history. */
internal class ScratchInk(tool: Tool) {
    private val initial = if (tool == Tool.ERASER) List(3) { row ->
        val y = 42f + 48f * row
        Stroke(Tool.PEN, 0xff254fc3.toInt(), 4f, List(65) { i ->
            InkPoint(32f + 4f * i, y + 12f * kotlin.math.sin(i * .24f))
        })
    } else emptyList()
    var page by mutableStateOf(NotePage(width = 320f, height = 180f, strokes = initial))
        private set
    private val history = ArrayDeque<List<Stroke>>()
    val canUndo get() = history.isNotEmpty()

    fun replace(strokes: List<Stroke>) {
        if (strokes == page.strokes) return
        if (history.size == 12) history.removeFirst()
        history.addLast(page.strokes)
        update(strokes)
    }

    fun undo() { history.removeLastOrNull()?.let(::update) }
    fun reset() = replace(initial)
    private fun update(strokes: List<Stroke>) {
        page = page.copy(strokes = strokes, revision = page.revision + 1)
    }
}

@Composable internal fun ToolPractice(tool: Tool, options: ToolOptions, scratch: ScratchInk, prefs: SharedPreferences) {
    val input = LocalStylusActivity.current
    val erasing = tool == Tool.ERASER
    val page = scratch.page
    val background = if (erasing) Color.White else inkPreviewPaper(Color(options.color))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Practice", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        IconButton(scratch::undo, enabled = scratch.canUndo) { Icon(FolioIcons.Undo, "Undo practice stroke") }
        TextButton(scratch::reset) { Text(if (erasing) "Restore ink" else "Clear") }
    }
    AndroidView(
        modifier = Modifier.fillMaxWidth().aspectRatio(page.width / page.height).clip(FolioShapes.shape).background(background),
        factory = { context ->
            InkView(context).apply {
                contentDescription = "Tool practice area"
                paperless = true
                fingerDrawing = true
                snapEnabled = false
                multiTouchUndo = false
                shapeRecognition = false
                scribbleToErase = false
                scribbleHold = false
                penSmoothing = AppPrefs.penSmoothing(prefs.getFloat(AppPrefs.PEN_SMOOTHING, AppPrefs.DEFAULT_PEN_SMOOTHING))
                eraserWholeStroke = prefs.getBoolean(EditorQuickPrefs.ERASER_WHOLE_STROKE, false)
                eraserPressureEnabled = prefs.getBoolean(EditorQuickPrefs.ERASER_PRESSURE, true)
            }
        },
        update = { view ->
            view.inputStylusActivity = input
            if (view.page !== page) view.bind(page, null)
            view.applyTool(tool, options)
            view.onStrokesChanged = scratch::replace
        },
    )
    Text("Change settings and come back to compare. Closing this panel clears your practice.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
