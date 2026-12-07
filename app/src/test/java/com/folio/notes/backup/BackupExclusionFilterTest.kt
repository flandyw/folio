package com.folio.notes.backup

import com.folio.notes.model.Notebook
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupExclusionFilterTest {
    private val notes = listOf(
        Notebook(id = "z", title = "Physics Lab"),
        Notebook(id = "b", title = "Biology Lab"),
        Notebook(id = "a", title = "Algebra", tags = listOf("Lab")),
    )
    private val exclusions = setOf("z", "a")

    @Test fun scopesShowOnlyNotebooksInTheirBackupState() {
        assertEquals(listOf("a", "b", "z"), visibleIds(BackupExclusionFilter.ALL))
        assertEquals(listOf("b"), visibleIds(BackupExclusionFilter.INCLUDED))
        assertEquals(listOf("a", "z"), visibleIds(BackupExclusionFilter.EXCLUDED))
    }

    @Test fun eachScopeIntersectsWithTheExistingNotebookQuery() {
        assertEquals(listOf("a", "b", "z"), visibleIds(BackupExclusionFilter.ALL, query = "  LAB "))
        assertEquals(listOf("b"), visibleIds(BackupExclusionFilter.INCLUDED, query = "lab"))
        assertEquals(listOf("a", "z"), visibleIds(BackupExclusionFilter.EXCLUDED, query = "lab"))
        assertEquals(emptyList<String>(), visibleIds(BackupExclusionFilter.EXCLUDED, query = "biology"))
    }

    @Test fun quotedPhrasesAndNegativeTermsStillNarrowTheScope() {
        assertEquals(listOf("z"), visibleIds(BackupExclusionFilter.EXCLUDED, query = "\"physics lab\""))
        assertEquals(listOf("b", "z"), visibleIds(BackupExclusionFilter.ALL, query = "lab -algebra"))
    }

    @Test fun staleExclusionIdsCannotIntroduceRowsOrHidePresentNotebooks() {
        val staleExclusions = setOf("missing")
        assertEquals(listOf("a", "b", "z"), visibleIds(BackupExclusionFilter.ALL, staleExclusions))
        assertEquals(listOf("a", "b", "z"), visibleIds(BackupExclusionFilter.INCLUDED, staleExclusions))
        assertEquals(emptyList<String>(), visibleIds(BackupExclusionFilter.EXCLUDED, staleExclusions))
    }

    private fun visibleIds(
        filter: BackupExclusionFilter, excludedIds: Set<String> = exclusions, query: String = "",
    ): List<String> = filter.visibleNotes(notes, excludedIds, query).map { it.id }
}
