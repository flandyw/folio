package com.folio.notes.backup

import com.folio.notes.library.libraryQueryMatcher
import com.folio.notes.model.Notebook

internal enum class BackupExclusionFilter(val label: String) {
    ALL("All"), INCLUDED("Included"), EXCLUDED("Excluded");

    fun visibleNotes(
        notes: List<Notebook>, excludedIds: Set<String>, query: String, type: BackupExclusionTypeFilter,
    ): List<Notebook> {
        val matches = libraryQueryMatcher(query)
        return notes.filter { note ->
            val inScope = when (this) {
                ALL -> true
                INCLUDED -> note.id !in excludedIds
                EXCLUDED -> note.id in excludedIds
            }
            inScope && type.matches(note) && matches(note)
        }.sortedBy { it.title.lowercase() }
    }
}

internal enum class BackupExclusionTypeFilter(val label: String) {
    ALL("All types"), IMPORTED_PDFS("Imported PDFs"), OTHER_NOTEBOOKS("Other notebooks");

    fun matches(note: Notebook): Boolean = when (this) {
        ALL -> true
        IMPORTED_PDFS -> note.pages.any { it.pdfIndex != null }
        OTHER_NOTEBOOKS -> note.pages.none { it.pdfIndex != null }
    }
}
