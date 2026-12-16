package com.folio.notes.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionFilterTest {
    private val papers = listOf(
        paper("Biology", 2024, phase = "Revision"),
        paper("Chemistry", 2024, phase = "Revision"),
        paper("Biology", 2023, phase = "Revision"),
        paper("Biology", 2022, phase = "Practice"),
    )
    private val done = setOf(
        paperKey(paper("BIOLOGY", 2023)),
        paperKey(papers[1]),
        paperKey(paper("Biology", 2025)),
    )

    @Test fun filtersByCompletionWithoutChangingPlanIndexesOrCounts() {
        val expectedIndexes = mapOf(
            ProgressionFilter.ALL to listOf(0, 1, 2, 3),
            ProgressionFilter.REMAINING to listOf(0, 3),
            ProgressionFilter.DONE to listOf(1, 2),
        )
        for ((filter, indexes) in expectedIndexes) {
            val result = filterProgression(papers, done, ALL_SUBJECTS, "", filter)

            assertEquals(indexes, result.papers.map { it.index })
            assertEquals(indexes.map { papers[it] }, result.papers.map { it.value })
            assertEquals(listOf(4, 2, 2), ProgressionFilter.entries.map(result::count))
        }
    }

    @Test fun searchAndSubjectScopeBothRowsAndAllChipCounts() {
        val result = filterProgression(papers, done, "Biology", "  reVISION  ", ProgressionFilter.DONE)

        assertEquals(listOf(2), result.papers.map { it.index })
        assertEquals(listOf(2, 1, 1), ProgressionFilter.entries.map(result::count))
    }

    @Test fun emptyStatusKeepsOtherCountsAndUnmatchedSearchZerosAllCounts() {
        val noDone = filterProgression(papers, done, ALL_SUBJECTS, "Practice", ProgressionFilter.DONE)
        val noMatch = filterProgression(papers, done, ALL_SUBJECTS, "Unknown", ProgressionFilter.ALL)

        assertTrue(noDone.papers.isEmpty())
        assertEquals(listOf(1, 1, 0), ProgressionFilter.entries.map(noDone::count))
        assertTrue(noMatch.papers.isEmpty())
        assertEquals(listOf(0, 0, 0), ProgressionFilter.entries.map(noMatch::count))
    }

    @Test fun movingFilteredRowsSwapsVisiblePapersAndKeepsHiddenPapersInPlace() {
        val visible = filterProgression(papers, done, "Biology", "", ProgressionFilter.REMAINING).papers
        val expected = listOf(papers[3], papers[1], papers[2], papers[0])

        assertEquals(expected, moveVisibleProgressionPaper(papers, visible, 1, -1))
        assertEquals(expected, moveVisibleProgressionPaper(papers, visible, 0, 1))
        assertEquals(papers, moveVisibleProgressionPaper(papers, visible, 0, -1))
        assertEquals(papers, moveVisibleProgressionPaper(papers, visible, 1, 1))
    }

    private fun paper(subject: String, year: Int, phase: String = "") =
        ProgressionEdit.paper(subject, "VCAA", year, "Exam 1", 100.0, phase)
}
