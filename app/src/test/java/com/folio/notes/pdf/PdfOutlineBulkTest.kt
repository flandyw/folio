package com.folio.notes.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfOutlineBulkTest {
    private val entries = listOf(
        PdfOutlineEntry("Chapter A", 1, 0),
        PdfOutlineEntry("Exercises", 3, 1),
        PdfOutlineEntry("Review", 4, 2),
        PdfOutlineEntry("Summary", 6, 1),
        PdfOutlineEntry("Chapter B", 10, 0),
        PdfOutlineEntry("Exercises", 12, 1),
        PdfOutlineEntry("Review", 15, 2),
        PdfOutlineEntry("Appendix", 21, 0),
    )

    @Test fun collapseAllIncludesNestedBranchesWithDuplicateTitles() {
        val collapsed = PdfOutline.branchIndices(entries)

        assertEquals(setOf(0, 1, 4, 5), collapsed)
        assertEquals(listOf(0, 4, 7), PdfOutline.visibleIndices(entries, "", collapsed))
        assertEquals(listOf(0, 1, 3, 4, 7), PdfOutline.visibleIndices(entries, "", collapsed - 0))
    }

    @Test fun expandAllClearsTheBranchStateAndRevealsEveryHeadingInOrder() {
        val collapsed = PdfOutline.branchIndices(entries)
        val expanded = emptySet<Int>()

        assertEquals(listOf(0, 4, 7), PdfOutline.visibleIndices(entries, "", collapsed))
        assertEquals(entries.indices.toList(), PdfOutline.visibleIndices(entries, "", expanded))
    }

    @Test fun searchRevealsNestedMatchesWithoutChangingCollapsedBranches() {
        val collapsed = PdfOutline.branchIndices(entries).toMutableSet()

        assertEquals(listOf(0, 1, 2, 4, 5, 6), PdfOutline.visibleIndices(entries, " review ", collapsed))
        assertEquals(setOf(0, 1, 4, 5), collapsed)
        assertEquals(listOf(0, 4, 7), PdfOutline.visibleIndices(entries, " ", collapsed))
    }

    @Test fun unmatchedSearchLeavesPartiallyCollapsedBranchesIntact() {
        val collapsed = mutableSetOf(1, 4)

        assertTrue(PdfOutline.visibleIndices(entries, "missing", collapsed).isEmpty())
        assertEquals(setOf(1, 4), collapsed)
        assertEquals(listOf(0, 1, 3, 4, 7), PdfOutline.visibleIndices(entries, "", collapsed))
    }

    @Test fun emptyAndFlatOutlinesHaveNoBranches() {
        assertTrue(PdfOutline.branchIndices(emptyList()).isEmpty())
        assertTrue(PdfOutline.branchIndices(entries.filter { it.depth == 0 }).isEmpty())
    }
}
