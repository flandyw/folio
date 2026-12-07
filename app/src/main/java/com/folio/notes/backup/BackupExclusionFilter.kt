package com.folio.notes.backup

import com.folio.notes.library.libraryQueryMatcher
import com.folio.notes.model.Notebook

internal enum class BackupExclusionFilter(val label: String) {
    ALL("All"), INCLUDED("Included"), EXCLUDED("Excluded");

    fun visibleNotes(notes: List<Notebook>, excludedIds: Set<String>, query: String): List<Notebook> {
        val matches = libraryQueryMatcher(query)
        return notes.filter { note ->
            val inScope = when (this) {
                ALL -> true
                INCLUDED -> note.id !in excludedIds
                EXCLUDED -> note.id in excludedIds
            }
            inScope && matches(note)
        }.sortedBy { it.title.lowercase() }
    }
}
