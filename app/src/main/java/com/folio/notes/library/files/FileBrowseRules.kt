package com.folio.notes.library.files

import com.folio.notes.storage.NotebookTags

private val fileQueryWhitespace = Regex("[\\s\\p{Z}]+")

/** Split once per filter pass, then match each name with [matchesFileWords]. */
internal fun fileQueryWords(query: String): List<String> = query.trim().split(fileQueryWhitespace).filter { it.isNotBlank() }

internal fun matchesFileWords(name: String, words: List<String>): Boolean = words.all { name.contains(it, ignoreCase = true) }

/** Notebook archives Folio imports: `.folio` notebooks and `.zip` backups. */
internal fun isFolioArchiveName(name: String): Boolean = name.endsWith(".folio", true) || name.endsWith(".zip", true)

/** Selection kept across a reload: prune only once the folder's list has loaded, never against a transient empty one. */
internal fun keptSelection(selected: List<String>, visible: List<String>, loaded: Boolean): List<String> =
    if (loaded) selected.filter { it in visible } else selected

internal data class FolderSummary(val fileCount: Int, val folderCount: Int, val totalBytes: Long)

internal fun <T> summarizeFolder(visible: Iterable<T>, isDirectory: (T) -> Boolean, size: (T) -> Long): FolderSummary {
    var fileCount = 0
    var folderCount = 0
    var totalBytes = 0L
    for (entry in visible) {
        if (isDirectory(entry)) folderCount++
        else {
            fileCount++
            totalBytes += size(entry).coerceAtLeast(0L)
        }
    }
    return FolderSummary(fileCount, folderCount, totalBytes)
}

internal fun <T> selectedFileBytes(selection: Iterable<T>, size: (T) -> Long): Long =
    selection.sumOf { size(it).coerceAtLeast(0L) }

internal fun <T> importablePdfs(visible: Iterable<T>, isPdf: (T) -> Boolean, isImportable: (T) -> Boolean): List<T> =
    visible.filter { isPdf(it) && isImportable(it) }

/*
 * The tag panel's draft. Tags are one tag whatever their case (NotebookTags.normalize), so every
 * membership check here ignores case too; [count] is how many of the [total] notebooks carry the tag.
 */
private fun List<String>.hasTag(label: String) = any { it.equals(label, true) }
private fun List<String>.withoutTag(label: String) = filterNot { it.equals(label, true) }

internal fun tagChipActive(label: String, count: Int, added: List<String>, removed: List<String>): Boolean =
    added.hasTag(label) || (count > 0 && !removed.hasTag(label))

/** Untouched tags on only some notebooks show as mixed. */
internal fun tagChipMixed(label: String, count: Int, total: Int, added: List<String>, removed: List<String>): Boolean =
    count in 1 until total && !added.hasTag(label) && !removed.hasTag(label)

/** The (added, removed) draft after tapping [label]'s chip. */
internal fun toggleTagDraft(label: String, count: Int, total: Int, added: List<String>, removed: List<String>): Pair<List<String>, List<String>> = when {
    added.hasTag(label) -> added.withoutTag(label) to if (count > 0) removed.withoutTag(label) + label else removed
    removed.hasTag(label) -> added + label to removed.withoutTag(label)
    count == total -> added to removed + label
    else -> added + label to removed
}

/** Whether saving would change any notebook's tags, so closing the panel would lose something. */
internal fun tagDraftChanges(tags: List<List<String>>, pending: List<String>, removed: List<String>): Boolean =
    tags.any { NotebookTags.edit(it, pending, removed) != NotebookTags.normalize(it) }
