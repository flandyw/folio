package com.folio.notes.backup

import com.folio.notes.model.Notebook

internal enum class BackupExclusionFilter(val label: String) {
    ALL("All"), INCLUDED("Included"), EXCLUDED("Excluded");

    fun visibleNotes(notes: List<Notebook>, excludedIds: Set<String>, query: String): List<Notebook> {
        val titleQuery = query.trim()
        return notes.filter { note ->
            val inScope = when (this) {
                ALL -> true
                INCLUDED -> note.id !in excludedIds
                EXCLUDED -> note.id in excludedIds
            }
            inScope && note.title.contains(titleQuery, ignoreCase = true)
        }.sortedBy { it.title.lowercase() }
    }
}
