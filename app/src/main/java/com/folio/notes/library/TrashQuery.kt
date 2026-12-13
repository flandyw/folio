package com.folio.notes.library

import com.folio.notes.storage.TrashedNotebook

internal enum class TrashSort(val label: String) {
    NEWEST("Deleted: newest first"),
    OLDEST("Deleted: oldest first"),
    NAME_ASC("Name: A–Z"),
    NAME_DESC("Name: Z–A")
}

internal fun queryTrash(
    entries: List<TrashedNotebook>,
    query: String = "",
    sort: TrashSort = TrashSort.NEWEST
): List<TrashedNotebook> {
    val matching = entries.filter { it.notebook.title.contains(query.trim(), ignoreCase = true) }
    return when (sort) {
        TrashSort.NEWEST -> matching.sortedByDescending { it.deletedAt }
        TrashSort.OLDEST -> matching.sortedBy { it.deletedAt }
        TrashSort.NAME_ASC -> matching.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.notebook.title })
        TrashSort.NAME_DESC -> matching.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.notebook.title })
    }
}

internal fun selectedTrashIds(
    selected: Set<String>,
    visible: List<TrashedNotebook>,
    available: Set<String>
): Set<String> = visible.mapNotNullTo(mutableSetOf()) { entry ->
    entry.notebook.id.takeIf { it in selected && it in available }
}

/** What a delete confirmation would remove now: the requested notebooks still in Trash and not busy, and how many the list hides. */
internal class TrashDeleteTargets(val entries: List<TrashedNotebook>, val hidden: Int)

internal fun trashDeleteTargets(
    requested: Set<String>,
    trash: List<TrashedNotebook>,
    busy: Set<String>,
    visible: List<TrashedNotebook>
): TrashDeleteTargets {
    val entries = trash.filter { it.notebook.id in requested && it.notebook.id !in busy }
    val shown = visible.mapTo(mutableSetOf()) { it.notebook.id }
    return TrashDeleteTargets(entries, entries.count { it.notebook.id !in shown })
}
