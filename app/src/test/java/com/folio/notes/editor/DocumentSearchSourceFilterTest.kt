package com.folio.notes.editor

import com.folio.notes.editor.DocumentSearchSourceFilter.*
import com.folio.notes.pdf.PdfSearchHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSearchSourceFilterTest {
    private val pdf = PDF to PdfSearchHit(1, 2, "potential energy")
    private val typed = TYPED_NOTES to PdfSearchHit(2, 1, "energy notes")
    private val handwritten = HANDWRITING to PdfSearchHit(2, 1, "kinetic energy")
    private val anotherPdf = PDF to PdfSearchHit(0, 1, "energy transfer")
    private val hits = listOf(pdf, typed, handwritten, anotherPdf)

    @Test fun filtersMixedHitsWithoutExcludingOtherSourcesOnTheSamePageFromAll() {
        assertEquals(hits, hits.filterBySource(ALL))
        assertEquals(listOf(pdf, anotherPdf), hits.filterBySource(PDF))
        assertEquals(listOf(typed), hits.filterBySource(TYPED_NOTES))
        assertEquals(listOf(handwritten), hits.filterBySource(HANDWRITING))
    }

    @Test fun noHitsForTheSelectedSourceOrAnEmptySearch() {
        assertTrue(listOf(pdf, typed).filterBySource(HANDWRITING).isEmpty())
        for (filter in DocumentSearchSourceFilter.entries) {
            assertTrue(emptyList<Pair<DocumentSearchSourceFilter, PdfSearchHit>>().filterBySource(filter).isEmpty())
        }
    }

    @Test fun matchArrowsUseOnlyFilteredPagesInOriginalOrderWithoutDuplicates() {
        assertEquals(listOf(1, 2, 0), hits.filterBySource(ALL).matchingPages())
        assertEquals(listOf(1, 0), hits.filterBySource(PDF).matchingPages())
        assertEquals(listOf(2), hits.filterBySource(TYPED_NOTES).matchingPages())
        assertTrue(listOf(pdf, typed).filterBySource(HANDWRITING).matchingPages().isEmpty())
    }
}
