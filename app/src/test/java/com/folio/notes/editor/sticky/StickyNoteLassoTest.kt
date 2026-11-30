package com.folio.notes.editor.sticky

import com.folio.notes.model.InkPoint
import com.folio.notes.model.Stroke
import com.folio.notes.model.TextBox
import com.folio.notes.model.Tool
import org.junit.Assert.*
import org.junit.Test

class StickyNoteLassoTest {
    private val note = TextBox(x = 100f, y = 100f, width = 200f, stickyHeight = 200f,
        stickyInk = listOf(dash(20f), dash(120f)))

    /** A short note-local stroke at ([x], [x]). */
    private fun dash(x: Float) = Stroke(Tool.PEN, 0xFF000000.toInt(), 2f, listOf(InkPoint(x, x), InkPoint(x + 10f, x + 10f)))
    private fun square(l: Float, t: Float, r: Float, b: Float) = listOf(InkPoint(l, t), InkPoint(r, t), InkPoint(r, b), InkPoint(l, b))

    @Test fun loopInsideNoteSelectsOnlyTheInkItEncloses() {
        val loop = square(110f, 110f, 150f, 150f)
        assertTrue(StickyNotes.surrounds(note, loop))
        assertFalse(StickyNotes.lassoTakes(loop, floatArrayOf(110f, 110f, 150f, 150f), note))
        assertEquals(listOf(StickyNotes.toPage(note, note.stickyInk[0])), StickyNotes.lassoInk(note, loop))
    }

    @Test fun loopCrossingOrEnclosingTheNoteTakesTheWholeNote() {
        val crossing = square(50f, 50f, 150f, 150f)
        assertFalse(StickyNotes.surrounds(note, crossing))
        assertTrue(StickyNotes.lassoTakes(crossing, floatArrayOf(50f, 50f, 150f, 150f), note))
        assertTrue(StickyNotes.lassoTakes(square(0f, 0f, 400f, 400f), floatArrayOf(0f, 0f, 400f, 400f), note))
        assertFalse(StickyNotes.lassoTakes(square(0f, 0f, 50f, 50f), floatArrayOf(0f, 0f, 50f, 50f), note))
    }

    @Test fun editInkSwapsInPlaceOrRemoves() {
        val picked = listOf(StickyNotes.toPage(note, note.stickyInk[0]))
        val moved = StickyNotes.editInk(note, picked) { ink -> ink.map { s -> s.copy(points = s.points.map { InkPoint(it.x + 5f, it.y) }) } }
        assertEquals(2, moved.stickyInk.size)
        assertEquals(25f, moved.stickyInk[0].points[0].x, 1e-4f)
        assertSame(note.stickyInk[1], moved.stickyInk[1])
        assertEquals(listOf(note.stickyInk[1]), StickyNotes.editInk(note, picked) { emptyList() }.stickyInk)
        assertSame(note, StickyNotes.editInk(note, listOf(dash(999f))) { emptyList() })
    }
}
