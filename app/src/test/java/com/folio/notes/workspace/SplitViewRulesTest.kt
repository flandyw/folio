package com.folio.notes.workspace

import com.folio.notes.app.FolioState
import com.folio.notes.model.Notebook
import org.junit.Assert.*
import org.junit.Test

class SplitViewRulesTest {
    @Test fun keyboardTabCyclingSkipsPracticeNotebooksHiddenByTheStrip() {
        val a = Notebook(id = "a", title = "Methods notes")
        val practice = Notebook(id = "p", title = "Practice", mistakePractice = true)
        val b = Notebook(id = "b", title = "Chem SAC")
        val notes = listOf(a, practice, b)
        val state = FolioState(notes = notes, tabs = notes.map { EditorTab(it.id, it.id, "p1", it.title) }, activeId = a.id)
        assertEquals(b.id, state.cycleTab(a.id, back = false)?.notebookId)
        assertEquals(a.id, state.cycleTab(b.id, back = true)?.notebookId)
        assertNull(state.copy(tabs = state.tabs.dropLast(1)).cycleTab(a.id, back = false))
    }

    @Test fun aDropOpensOnThePhysicalSideItAdvertises() {
        // Left-to-right: the start half is the left, so the editor goes right (second).
        assertTrue(SplitPanes.editorSecond(documentAtStart = true, stacked = false, rightToLeft = false))
        assertFalse(SplitPanes.editorSecond(documentAtStart = false, stacked = false, rightToLeft = false))
        // Right-to-left: the start half is the right, so the editor goes left (first).
        assertFalse(SplitPanes.editorSecond(documentAtStart = true, stacked = false, rightToLeft = true))
        assertTrue(SplitPanes.editorSecond(documentAtStart = false, stacked = false, rightToLeft = true))
        // Stacked panes never mirror: start is the top either way.
        for (rtl in listOf(false, true)) {
            assertTrue(SplitPanes.editorSecond(documentAtStart = true, stacked = true, rightToLeft = rtl))
            assertFalse(SplitPanes.editorSecond(documentAtStart = false, stacked = true, rightToLeft = rtl))
        }
        // End to end: the half under the finger names the side the document lands on.
        for (rtl in listOf(false, true)) {
            val start = SplitPanes.dropsAtStart(10f, 50f, 0f, 0f, 100f, 100f, stacked = false, rightToLeft = rtl)
            val editorFirst = !SplitPanes.editorSecond(start, stacked = false, rightToLeft = rtl)
            assertEquals("left", SplitPanes.side(editor = false, editorFirst = editorFirst, stacked = false))
        }
        val top = SplitPanes.dropsAtStart(50f, 10f, 0f, 0f, 100f, 100f, stacked = true, rightToLeft = true)
        assertEquals("top", SplitPanes.side(editor = false, editorFirst = !SplitPanes.editorSecond(top, true, true), stacked = true))
    }

    @Test fun releaseCueNamesThePaneThatActuallyCloses() {
        assertEquals(SplitRelease.CloseEditor, SplitPanes.closing(SplitRelease.CloseEditor, paired = true))
        assertEquals(SplitRelease.CloseCompanion, SplitPanes.closing(SplitRelease.CloseCompanion, paired = true))
        // With only the chooser open, either edge closes the chooser and the editor stays.
        assertEquals(SplitRelease.CloseCompanion, SplitPanes.closing(SplitRelease.CloseEditor, paired = false))
        assertEquals(SplitRelease.CloseCompanion, SplitPanes.closing(SplitRelease.CloseCompanion, paired = false))
        assertNull(SplitPanes.closing(SplitRelease.Settle(0.5f), paired = true))
    }

    @Test fun releasingNearAnEdgeClosesTheSqueezedPane() {
        assertEquals(SplitRelease.CloseEditor, SplitPanes.release(0.1f))
        assertEquals(SplitRelease.CloseEditor, SplitPanes.release(SplitPanes.CLOSE_EDGE))
        assertEquals(SplitRelease.CloseCompanion, SplitPanes.release(0.9f))
        assertEquals(SplitRelease.Settle(0.5f), SplitPanes.release(0.53f))
        assertEquals(SplitRelease.Settle(SplitPanes.MIN_FRACTION), SplitPanes.release(0.16f))
        assertEquals(SplitRelease.Settle(SplitPanes.EQUAL), SplitPanes.release(Float.NaN))
    }

    @Test fun panesAreNamedByWhereTheyPhysicallySit() {
        assertEquals("left", SplitPanes.side(editor = true, editorFirst = true, stacked = false))
        assertEquals("right", SplitPanes.side(editor = false, editorFirst = true, stacked = false))
        assertEquals("left", SplitPanes.side(editor = false, editorFirst = false, stacked = false))
        assertEquals("right", SplitPanes.side(editor = true, editorFirst = false, stacked = false))
        assertEquals("top", SplitPanes.side(editor = true, editorFirst = true, stacked = true))
        assertEquals("bottom", SplitPanes.side(editor = true, editorFirst = false, stacked = true))
    }

    @Test fun aLiveDragTravelsPastTheResizeLimitsButNotOffScreen() {
        assertEquals(0.1f, SplitPanes.dragged(0.2f, -100f, 1000f), 1e-4f)
        assertEquals(SplitPanes.LIVE_MIN, SplitPanes.dragged(0.2f, -1000f, 1000f), 1e-4f)
        assertEquals(SplitPanes.LIVE_MAX, SplitPanes.dragged(0.8f, -1000f, 1000f, invert = true), 1e-4f)
        assertEquals(0.4f, SplitPanes.dragged(0.4f, 50f, 0f), 1e-4f)
    }

    @Test fun chooserOffersThisNotebookThenTabsThenRecentWork() {
        val active = Notebook(id = "a", title = "Methods notes", updated = 10)
        val tab = Notebook(id = "t", title = "Chem SAC", updated = 1)
        val newer = Notebook(id = "n", title = "Physics", updated = 30, tags = listOf("Unit 3"))
        val older = Notebook(id = "o", title = "English", updated = 20)
        val practice = Notebook(id = "p", title = "Practice", mistakePractice = true, updated = 99)
        val score = Notebook(id = "s", title = "Score", musicScoreId = "m", updated = 98)
        val tabs = listOf(EditorTab("a", "a", "p1", "Methods notes"), EditorTab("t", "t", "p1", "Chem SAC"))
        val all = listOf(active, tab, newer, older, practice, score)
        val choices = SplitChooser.choices(all, tabs, "a")
        assertEquals("a", choices.current?.id)
        assertEquals(listOf("t"), choices.tabs.map { it.id })
        assertEquals(listOf("n", "o"), choices.recent.map { it.id })
        assertEquals(listOf("n"), SplitChooser.choices(all, tabs, "a", "unit 3").recent.map { it.id })
        assertNull(SplitChooser.choices(all, tabs, "a", "chem").current)
        assertTrue(SplitChooser.choices(all, tabs, "a", "nothing like this").isEmpty)
    }
}
