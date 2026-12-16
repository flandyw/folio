package com.folio.notes.backup

import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupExclusionTypeFilterTest {
    @Test fun typeUsesAnyPdfBackedPageEvenWhenOnlyItsSummaryIsLoaded() {
        val imported = Notebook(title = "Zebra", pages = listOf(NotePage(), NotePage(pdfIndex = 0, loaded = false)))
        val blank = Notebook(title = "algebra.pdf")
        val notes = listOf(imported, blank)

        assertEquals(listOf(blank, imported),
            BackupExclusionFilter.ALL.visibleNotes(notes, emptySet(), "", BackupExclusionTypeFilter.ALL))
        assertEquals(listOf(imported),
            BackupExclusionFilter.ALL.visibleNotes(notes, emptySet(), "", BackupExclusionTypeFilter.IMPORTED_PDFS))
        assertEquals(listOf(blank),
            BackupExclusionFilter.ALL.visibleNotes(notes, emptySet(), "", BackupExclusionTypeFilter.OTHER_NOTEBOOKS))
    }

    @Test fun searchInclusionAndTypeAllConstrainVisibleRows() {
        val match = Notebook(title = "Chapter 1", tags = listOf("Review"), pages = listOf(NotePage(pdfIndex = 0)))
        val notes = listOf(
            match,
            Notebook(title = "Chapter 2", pages = listOf(NotePage(pdfIndex = 0))),
            Notebook(title = "Chapter 3", tags = listOf("Review")),
            Notebook(title = "Chapter 4", tags = listOf("Review"), pages = listOf(NotePage(pdfIndex = 0))),
        )
        val excludedIds = setOf(notes.last().id)
        val type = BackupExclusionTypeFilter.IMPORTED_PDFS

        assertEquals(listOf(match), BackupExclusionFilter.INCLUDED.visibleNotes(notes, excludedIds, "REVIEW", type))
        assertEquals(listOf(notes.last()), BackupExclusionFilter.EXCLUDED.visibleNotes(notes, excludedIds, "REVIEW", type))
    }

    @Test fun emptyTypeResultsDoNotReduceLibraryProtectionTotals() {
        val imported = Notebook(title = "Worksheet", pages = listOf(NotePage(pdfIndex = 0), NotePage(pdfIndex = 1)))
        val blank = Notebook(title = "Notes")
        val notes = listOf(blank, imported)
        val excludedIds = BackupExclusionFilter.ALL.visibleNotes(notes, emptySet(), "", BackupExclusionTypeFilter.IMPORTED_PDFS)
            .map { it.id }.toSet()

        assertEquals(setOf(imported.id), excludedIds)
        assertEquals(emptyList<Notebook>(),
            BackupExclusionFilter.EXCLUDED.visibleNotes(notes, excludedIds, "", BackupExclusionTypeFilter.OTHER_NOTEBOOKS))
        assertEquals(BackupExclusionImpact(1, 1, 1, 2), BackupExclusionImpact.of(notes, excludedIds))
    }

    @Test fun emptyLibraryHasNoMatches() {
        assertEquals(emptyList<Notebook>(), BackupExclusionFilter.ALL.visibleNotes(
            emptyList(), setOf("removed"), "", BackupExclusionTypeFilter.ALL,
        ))
    }
}
