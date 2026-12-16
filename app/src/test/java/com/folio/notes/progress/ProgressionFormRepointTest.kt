package com.folio.notes.progress

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProgressionFormRepointTest {
    private val papers = listOf(2024, 2023, 2022).map {
        ProgressionEdit.paper("Chemistry", "VCAA", it, "Exam 1", 100.0, "")
    }
    private val editingKey = paperKey(papers[0])

    @Test fun followsTheEditedPaperWhenAnotherPaperMovesIntoItsSlot() {
        val moved = ProgressionEdit.move(papers, 1, -1)

        assertEquals(1, progressionFormIndex(moved, editingKey, adding = false))
        assertEquals(0, progressionFormIndex(papers, editingKey, adding = false))
    }

    @Test fun followsTheEditedPaperThroughAStatusFilteredMove() {
        val visible = listOf(IndexedValue(0, papers[0]), IndexedValue(2, papers[2]))
        val moved = moveVisibleProgressionPaper(papers, visible, 1, -1)

        assertEquals(2, progressionFormIndex(moved, editingKey, adding = false))
    }

    @Test fun followsThePaperKeyAfterSortEvenWithNewObjects() {
        val sorted = ProgressionEdit.sortSubject(papers, "Chemistry", true).map { JSONObject(it.toString()) }

        assertEquals(2, progressionFormIndex(sorted, editingKey, adding = false))
    }

    @Test fun removingTheEditedPaperClosesTheFormAndUndoAllowsReopeningThatPaper() {
        val removed = papers.drop(1)

        assertEquals(-2, progressionFormIndex(removed, editingKey, adding = false))
        assertEquals(-2, progressionFormIndex(papers, null, adding = false))
        assertEquals(0, progressionFormIndex(papers, editingKey, adding = false))
    }

    @Test fun removingAndRestoringAnotherPaperDoesNotRetargetTheDraft() {
        val otherKey = paperKey(papers[1])

        assertEquals(0, progressionFormIndex(papers.drop(1), otherKey, adding = false))
        assertEquals(1, progressionFormIndex(papers, otherKey, adding = false))
    }

    @Test fun leavesAddAndClosedFormStatesUnchanged() {
        val sorted = papers.reversed()

        assertEquals(-1, progressionFormIndex(sorted, null, adding = true))
        assertEquals(-2, progressionFormIndex(sorted, null, adding = false))
    }

    @Test fun rejectsDuplicatePapersWithDifferentNumericYearRepresentations() {
        val raw = """
            {"version":1,"name":"Chemistry","exams":[
                {"subject":"Chemistry","provider":"VCAA","examYear":2024.0,"paper":"Exam 1","marks":100},
                {"subject":"Chemistry","provider":"VCAA","examYear":2024,"paper":"Exam 1","marks":100}
            ]}
        """.trimIndent()

        val error = assertThrows(IllegalArgumentException::class.java) { validatePlan(raw) }
        assertEquals("Remove duplicate subject/provider/year/paper combinations.", error.message)
    }

    @Test fun deduplicatesAnAppendedPaperAgainstSavedWholeAndDecimalYears() {
        val raw = """
            {"version":1,"name":"Chemistry","exams":[
                {"subject":"Chemistry","provider":"VCAA","examYear":"2024.0","paper":"Exam 1","marks":100}
            ]}
        """.trimIndent()
        val imported = validatePlan(raw).getJSONArray("exams").getJSONObject(0)
        assertEquals("2024.0", imported.optString("examYear"))

        for (savedYear in listOf(2024, "2024.0")) {
            val saved = JSONObject(papers[0].toString()).put("examYear", savedYear)
            assertEquals(listOf(saved), listOf(saved, imported).distinctBy(::paperKey))
        }
    }

    @Test fun keepsTheOriginalYearTextForNonWholeYears() {
        val paper = JSONObject(papers[0].toString()).put("examYear", "2024.00000000000001")

        assertEquals("2024.00000000000001", paperKey(paper).split('\u0000')[2])
    }
}
