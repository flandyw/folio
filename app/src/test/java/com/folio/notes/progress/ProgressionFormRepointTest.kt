package com.folio.notes.progress

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressionFormRepointTest {
    private val papers = listOf(2024, 2023, 2022).map {
        ProgressionEdit.paper("Chemistry", "VCAA", it, "Exam 1", 100.0, "")
    }

    @Test fun followsTheEditedPaperWhenAnotherPaperMovesIntoItsSlot() {
        val moved = ProgressionEdit.move(papers, 1, -1)

        assertEquals(1, repointProgressionForm(0, papers, moved))
        assertEquals(0, repointProgressionForm(1, moved, papers))
    }

    @Test fun followsTheEditedPaperThroughAStatusFilteredMove() {
        val visible = listOf(IndexedValue(0, papers[0]), IndexedValue(2, papers[2]))
        val moved = moveVisibleProgressionPaper(papers, visible, 1, -1)

        assertEquals(2, repointProgressionForm(0, papers, moved))
    }

    @Test fun followsThePaperKeyAfterSortEvenWithNewObjects() {
        val sorted = ProgressionEdit.sortSubject(papers, "Chemistry", true).map { JSONObject(it.toString()) }

        assertEquals(2, repointProgressionForm(0, papers, sorted))
    }

    @Test fun leavesAddAndClosedFormStatesUnchanged() {
        val sorted = papers.reversed()

        assertEquals(-1, repointProgressionForm(-1, papers, sorted))
        assertEquals(-2, repointProgressionForm(-2, papers, sorted))
    }
}
