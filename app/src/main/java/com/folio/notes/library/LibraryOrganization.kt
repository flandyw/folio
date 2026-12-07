package com.folio.notes.library

import com.folio.notes.model.Folder
import com.folio.notes.model.Notebook
import com.folio.notes.storage.LibraryFolders
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class LibrarySort(val label: String) {
    RECENT("Last edited"), OLDEST("Oldest edited"), NAME("Name A–Z"), NAME_DESC("Name Z–A"), PAGES("Most pages"), BOOKMARKS("Most bookmarks")
}

enum class LibraryKind(val label: String) { ALL("All types"), NOTEBOOKS("Notebooks"), PDFS("PDFs") }

fun organizeNotebooks(
    notes: List<Notebook>, folderId: String? = null, starred: Boolean = false,
    unfiled: Boolean = false, query: String = "", kind: LibraryKind = LibraryKind.ALL,
    sort: LibrarySort = LibrarySort.RECENT
): List<Notebook> {
    val matches = libraryQueryMatcher(query)
    val filtered = notes.filter { note ->
        (folderId == null || note.folderId == folderId) && (!starred || note.starred) &&
            (!unfiled || note.folderId == null) && matches(note) &&
            when (kind) {
                LibraryKind.ALL -> true
                LibraryKind.NOTEBOOKS -> note.pages.none { it.pdfIndex != null }
                LibraryKind.PDFS -> note.pages.any { it.pdfIndex != null }
            }
    }
    val byName = compareBy<Notebook> { it.title.lowercase(Locale.ROOT) }.thenBy { it.id }
    return filtered.sortedWith(when (sort) {
        LibrarySort.RECENT -> compareByDescending<Notebook> { it.updated }.then(byName)
        LibrarySort.OLDEST -> compareBy<Notebook> { it.updated }.then(byName)
        LibrarySort.NAME -> byName
        LibrarySort.NAME_DESC -> byName.reversed()
        LibrarySort.BOOKMARKS -> compareByDescending<Notebook> { it.pages.count { page -> page.bookmarked } }.then(byName)
        LibrarySort.PAGES -> compareByDescending<Notebook> { it.pages.size }.then(byName)
    })
}

/** Where the library is looking when no folder is open. A tag or an open folder overrides it. */
enum class LibraryPlace(val label: String) { ALL("All notebooks"), FAVORITES("Favourites"), UNFILED("Unfiled") }

enum class LibraryPinScope { ALL, FOLDER }

/**
 * The one library view's scope rules, shared by the shelf, its sidebar and the smoke check.
 * An open folder is spatial (its own notebooks and subfolders) until a search widens it to the
 * whole subtree; a tag or Favorites looks across the library and shows no folders.
 */
object LibraryBrowse {
    /** The pin action and ordering share the current view’s scope. */
    fun pinScope(note: Notebook, place: LibraryPlace, folderId: String?, tag: String?): LibraryPinScope? = when {
        tag != null -> null
        folderId != null -> if (note.folderId == folderId) LibraryPinScope.FOLDER else null
        place == LibraryPlace.ALL -> LibraryPinScope.ALL
        else -> null
    }

    fun isPinned(note: Notebook, place: LibraryPlace, folderId: String?, tag: String?): Boolean =
        when (pinScope(note, place, folderId, tag)) {
            LibraryPinScope.ALL -> note.pinned
            LibraryPinScope.FOLDER -> note.pinnedInFolder
            null -> false
        }

    fun notebooks(
        notes: List<Notebook>, folders: List<Folder>, place: LibraryPlace, folderId: String?, tag: String?,
        query: String = "", kind: LibraryKind = LibraryKind.ALL, sort: LibrarySort = LibrarySort.RECENT,
    ): List<Notebook> {
        val open = folderId?.takeIf { id -> folders.any { it.id == id } }
        val scope = open?.let { if (query.isBlank()) setOf(it) else LibraryFolders.descendants(folders, it) }
        return organizeNotebooks(notes, query = query, kind = kind, sort = sort,
            starred = tag == null && open == null && place == LibraryPlace.FAVORITES,
            unfiled = tag == null && open == null && place == LibraryPlace.UNFILED)
            .filter { note ->
                if (tag != null) note.tags.any { it.equals(tag, true) }
                else scope == null || note.folderId in scope
            }
            .sortedByDescending { isPinned(it, place, open, tag) }
    }

    fun folders(folders: List<Folder>, place: LibraryPlace, folderId: String?, tag: String?, query: String = ""): List<Folder> {
        if (tag != null) return emptyList()
        val open = folderId?.takeIf { id -> folders.any { it.id == id } }
        if (open == null && place == LibraryPlace.FAVORITES) return emptyList()
        val term = query.trim()
        val shown = if (term.isEmpty()) folders.filter { it.parentId == open }
            else (open?.let { LibraryFolders.descendants(folders, it) - it }?.let { ids -> folders.filter { it.id in ids } } ?: folders)
                .filter { folder -> term.split(Regex("[\\s\\p{Z}]+")).all { folder.name.contains(it, true) } }
        return shown.sortedWith(compareBy<Folder> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
    }

    /** Depth-first rows of the folder tree; children appear only under expanded folders. */
    fun tree(folders: List<Folder>, expanded: Set<String>): List<Pair<Folder, Int>> {
        val children = folders.groupBy { it.parentId }.mapValues { (_, list) -> list.sortedWith(compareBy<Folder> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id }) }
        val rows = mutableListOf<Pair<Folder, Int>>()
        val seen = mutableSetOf<String>()
        fun visit(parent: String?, depth: Int) {
            children[parent].orEmpty().forEach { folder ->
                if (!seen.add(folder.id)) return@forEach
                rows += folder to depth
                if (folder.id in expanded) visit(folder.id, depth + 1)
            }
        }
        visit(null, 0)
        return rows
    }
}

/**
 * Short recency label for a notebook's last-edited moment: "Today 14:32" (with the clock time,
 * so several edits today read apart), Yesterday, "N days ago" within the last week, otherwise
 * "d MMM" ("4 Sep") this year or "d MMM yyyy" ("4 Sep 2024").
 * Future timestamps (clock skew) read as Today. Pure and JVM-testable via [now].
 */
fun libraryLastEditedLabel(updated: Long, now: Long = System.currentTimeMillis()): String {
    val zone = ZoneId.systemDefault()
    val editedDate = Instant.ofEpochMilli(updated).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    // Calendar days, not 24-hour periods: daylight-saving days can be 23 or 25 hours.
    val days = ChronoUnit.DAYS.between(editedDate, today).coerceAtLeast(0)
    return when {
        days == 0L -> "Today " + SimpleDateFormat("H:mm", Locale.getDefault()).format(java.util.Date(updated))
        days == 1L -> "Yesterday"
        days < 7 -> "$days days ago"
        else -> {
            val pattern = if (editedDate.year == today.year) "d MMM" else "d MMM yyyy"
            SimpleDateFormat(pattern, Locale.getDefault()).format(java.util.Date(updated))
        }
    }
}
