package com.folio.notes.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfOutlineTest {
    private val entries = listOf(
        PdfOutlineEntry("Chapter one", 0, 0),
        PdfOutlineEntry("Background", 1, 1),
        PdfOutlineEntry("Linear equations", 2, 1),
        PdfOutlineEntry("Worked example", 3, 2),
        PdfOutlineEntry("Chapter two", 4, 0),
        PdfOutlineEntry("More equations", 5, 1)
    )

    @Test fun matchesTitleSubstringsInReadingOrder() {
        assertEquals(listOf(entries[0], entries[2], entries[4], entries[5]), PdfOutline.filter(entries, "equation"))
    }

    @Test fun retainsAllAncestorsButNotSiblings() {
        assertEquals(listOf(entries[0], entries[2], entries[3]), PdfOutline.filter(entries, "example"))
    }

    @Test fun matchesCaseInsensitively() {
        assertEquals(listOf(entries[0], entries[1]), PdfOutline.filter(entries, "BACKground"))
    }

    @Test fun pastedOuterWhitespaceStillFindsHeadingsAndParents() {
        assertEquals(listOf(entries[0], entries[2], entries[3]), PdfOutline.filter(entries, "  EXAMPLE\n"))
        assertEquals(entries, PdfOutline.filter(entries, "   "))
    }

    @Test fun searchRunsOnceButANewPhraseMayReplaceIt() {
        assertTrue(PdfReference.canSearch("roots", active = "", searching = false))
        assertFalse(PdfReference.canSearch("  ", active = "", searching = false))
        // The same phrase (however padded) is not resubmitted while it, or its refinement, runs.
        assertFalse(PdfReference.canSearch(" roots ", active = "roots", searching = true))
        assertTrue(PdfReference.canSearch("roots", active = "roots", searching = false))
        assertTrue(PdfReference.canSearch("vertex", active = "roots", searching = true))
    }

    @Test fun emptyQueryRestoresFullOutline() {
        assertEquals(entries, PdfOutline.filter(entries, ""))
    }

    @Test fun unmatchedQueryReturnsNoResults() {
        assertEquals(emptyList<PdfOutlineEntry>(), PdfOutline.filter(entries, "missing"))
    }

    @Test fun emptyOutlineReturnsNoResults() {
        assertEquals(emptyList<PdfOutlineEntry>(), PdfOutline.filter(emptyList(), "example"))
    }

    @Test fun matchingParentDoesNotIncludeUnmatchedDescendants() {
        assertEquals(listOf(entries[4]), PdfOutline.filter(entries, "two"))
    }

    @Test fun skippedDepthsStillRetainContext() {
        val sparse = listOf(entries[0], entries[3], entries[4])
        assertEquals(sparse.take(2), PdfOutline.filter(sparse, "example"))
    }

    @Test fun expandingParentKeepsNestedBranchCollapsed() {
        assertEquals(entries.indices.toList(), PdfOutline.visibleIndices(entries, "", emptySet()))
        assertEquals(listOf(0, 1, 2, 4, 5), PdfOutline.visibleIndices(entries, "", setOf(2)))
        assertEquals(listOf(0, 4, 5), PdfOutline.visibleIndices(entries, "", setOf(0, 2)))
        assertEquals(listOf(0, 1, 2, 4, 5), PdfOutline.visibleIndices(entries, "", setOf(2)))
        assertEquals(entries.indices.toList(), PdfOutline.visibleIndices(entries, "", emptySet()))
    }

    @Test fun duplicateHeadingsAndDestinationsKeepTheirOwnBranchPositions() {
        val repeated = listOf(entries[0], entries[1], entries[0], entries[1])
        assertEquals(listOf(0, 2, 3), PdfOutline.visibleIndices(repeated, "", setOf(0)))
        assertEquals(listOf(0, 1, 2), PdfOutline.visibleIndices(repeated, "", setOf(2)))
        assertEquals(listOf(0, 1, 2, 3), PdfOutline.visibleIndices(repeated, "background", setOf(0, 2)))
    }

    @Test fun skippedDepthsStillFormBranches() {
        val sparse = listOf(entries[0], entries[3], entries[1], entries[4])
        assertTrue(PdfOutline.isBranch(sparse, 0))
        assertFalse(PdfOutline.isBranch(sparse, 1))
        assertFalse(PdfOutline.isBranch(sparse, 2))
        assertFalse(PdfOutline.isBranch(sparse, 3))
        assertEquals(listOf(0, 3), PdfOutline.visibleIndices(sparse, "", setOf(0)))
    }

    @Test fun searchingShowsHiddenMatchesAndAncestorsWithoutChangingCollapse() {
        val collapsed = setOf(0, 2)
        assertEquals(listOf(0, 4, 5), PdfOutline.visibleIndices(entries, "", collapsed))
        assertEquals(listOf(0, 2, 3), PdfOutline.visibleIndices(entries, "  EXAMPLE  ", collapsed))
        assertEquals(listOf(0, 4, 5), PdfOutline.visibleIndices(entries, "  ", collapsed))
    }
}
