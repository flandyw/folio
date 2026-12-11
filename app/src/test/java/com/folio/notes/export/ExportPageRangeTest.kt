package com.folio.notes.export

import org.junit.Assert.*
import org.junit.Test

class ExportPageRangeTest {
    @Test fun stickyPaperAndHandwrittenNotesCountAsPdfAnnotations() {
        val note = com.folio.notes.model.TextBox(x = 0f, y = 0f, stickyHeight = 120f)
        assertTrue(pageHasAnnotations(com.folio.notes.model.NotePage(texts = listOf(note))))
        assertFalse(pageHasAnnotations(com.folio.notes.model.NotePage(texts = listOf(note.copy(stickyHeight = 0f)))))
    }
    @Test fun liveRangeCanClearThePreviousSelection() {
        var selected = parsePageRange("1-3", 6).toSet()
        assertEquals(setOf(0, 1, 2), selected)
        selected = parsePageRange("not-a-page", 6).toSet()
        assertTrue(selected.isEmpty())
        assertTrue(parsePageRange("", 6).isEmpty())
    }

    @Test fun rangesStayInReadingOrderWithoutRepeatingPages() {
        assertEquals(listOf(0, 1, 2, 4), parsePageRange("3-1, 2, 5", 6))
        assertEquals("1–3, 5", formatExportSelection(parsePageRange("3-1, 2, 5", 6)))
    }

    @Test fun rangesCannotExportOutsideTheNotebook() {
        assertEquals(listOf(0, 1, 2), parsePageRange("1-99", 3))
        assertTrue(parsePageRange("99", 3).isEmpty())
        assertTrue(parsePageRange("1-3", 0).isEmpty())
    }

    @Test fun typedRangeRejectsTheWholeDraftAtTheFirstBadToken() {
        assertEquals(
            TypedPageRange.Invalid("nope", TypedPageRange.Reason.MALFORMED),
            parseTypedPageRange("1-3, nope, 99", 6)
        )
        assertEquals(
            TypedPageRange.Invalid("7", TypedPageRange.Reason.OUT_OF_BOUNDS),
            parseTypedPageRange("2;7;nope", 6)
        )
        for (token in listOf("3-", "1-2-3", "1—x")) {
            assertEquals(
                TypedPageRange.Invalid(token, TypedPageRange.Reason.MALFORMED),
                parseTypedPageRange("1, $token, 5", 6)
            )
        }
    }

    @Test fun typedRangeBoundsAreCheckedBeforeExpandingRanges() {
        for (token in listOf("0", "0-2", "1-99", "99–1", "2147483648", "1-2147483648")) {
            assertEquals(
                TypedPageRange.Invalid(token, TypedPageRange.Reason.OUT_OF_BOUNDS),
                parseTypedPageRange(token, 6)
            )
        }
        assertEquals(
            TypedPageRange.Invalid("1", TypedPageRange.Reason.OUT_OF_BOUNDS),
            parseTypedPageRange("1", 0)
        )
    }

    @Test fun typedRangesAcceptExistingDashesAndSeparatorsAndStayInReadingOrder() {
        assertEquals(
            TypedPageRange.Valid(listOf(0, 1, 2, 3, 4, 5)),
            parseTypedPageRange("6—5; 3–1,2\t5\n4-3", 6)
        )
    }

    @Test fun blankTypedDraftsAreValidWithoutSelectingPages() {
        for (draft in listOf("", " \t\n", ", ; \t\n")) {
            assertEquals(TypedPageRange.Valid(emptyList()), parseTypedPageRange(draft, 6))
        }
    }

    @Test fun annotatedPagesFollowPageIdsAndWaitForCurrentRevisions() {
        val ink = listOf(com.folio.notes.model.Stroke(com.folio.notes.model.Tool.PEN, 0, 2f, listOf(com.folio.notes.model.InkPoint(1f, 1f))))
        val a = com.folio.notes.model.NotePage(id = "a", revision = 2)
        val b = com.folio.notes.model.NotePage(id = "b", revision = 5)
        val loaded = listOf(a.copy(loaded = true), b.copy(loaded = true, strokes = ink))
        assertEquals(setOf(1), annotatedPageIndices(listOf(a, b), loaded))
        // Reordered since the load: the annotated page is found at its new position.
        assertEquals(setOf(0), annotatedPageIndices(listOf(b, a), loaded))
        // A newer revision, an added page, or no load yet means the load is stale.
        assertNull(annotatedPageIndices(listOf(a, b.copy(revision = 6)), loaded))
        assertNull(annotatedPageIndices(listOf(a, b, com.folio.notes.model.NotePage(id = "c")), loaded))
        assertNull(annotatedPageIndices(listOf(a, b), null))
        // A loaded copy may already carry a newer revision than an unloaded summary.
        assertEquals(setOf(1), annotatedPageIndices(listOf(a, b.copy(revision = 4)), loaded))
    }
}
