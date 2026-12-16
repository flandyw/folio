package com.folio.notes.editor.page

import com.folio.notes.model.NotePage
import com.folio.notes.model.PageFilter
import com.folio.notes.model.matchesFilter

internal fun invertPageSelection(selected: Set<String>, visibleIds: Iterable<String>): Set<String> = buildSet {
    addAll(selected)
    for (id in visibleIds) {
        if (id in selected) remove(id) else add(id)
    }
}

internal fun pageFilterCounts(searchResults: List<IndexedValue<NotePage>>): Map<PageFilter, Int> =
    PageFilter.entries.associateWith { filter -> searchResults.count { it.value.matchesFilter(filter) } }
