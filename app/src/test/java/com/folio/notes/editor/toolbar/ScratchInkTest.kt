package com.folio.notes.editor.toolbar

import com.folio.notes.model.*
import org.junit.Assert.*
import org.junit.Test

class ScratchInkTest {
    @Test fun erasingAndResetAreReversibleAndLocal() {
        val pad = ScratchInk(Tool.ERASER)
        val initial = pad.page
        assertTrue(initial.strokes.isNotEmpty())
        pad.replace(emptyList())
        assertTrue(pad.page.strokes.isEmpty())
        pad.reset()
        assertEquals(initial.strokes, pad.page.strokes)
        pad.undo()
        assertTrue(pad.page.strokes.isEmpty())
        pad.undo()
        assertEquals(initial.strokes, pad.page.strokes)
        assertFalse(pad.canUndo)
        assertEquals(4, pad.page.revision)
        assertNotEquals(initial.id, ScratchInk(Tool.ERASER).page.id)
    }

    @Test fun ignoresNoOpsAndLimitsUndo() {
        val pad = ScratchInk(Tool.PEN)
        pad.reset()
        assertFalse(pad.canUndo)
        repeat(20) { i ->
            pad.replace(listOf(Stroke(Tool.PEN, i, 2f, listOf(InkPoint(5f, 6f)))))
        }
        repeat(15) { pad.undo() }
        assertFalse(pad.canUndo)
        assertEquals(7, pad.page.strokes.single().color)
        assertTrue(ScratchInk(Tool.HIGHLIGHTER).page.strokes.isEmpty())
    }
}
