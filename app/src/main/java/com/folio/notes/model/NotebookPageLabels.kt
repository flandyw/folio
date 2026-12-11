package com.folio.notes.model

/** User page names and embedded PDF labels refer back to notebook page ids; no index format change. */
internal fun resolvePageLabel(pages: List<NotePage>, pdfLabels: Map<Int, String>, query: String): Int? {
    val text = query.trim()
    if (text.isEmpty()) return null
    val labelOnly = text.startsWith("label:", true)
    val nameOnly = text.startsWith("name:", true)
    val wanted = if (labelOnly || nameOnly) text.substringAfter(':').trim() else text
    if (wanted.isEmpty()) return null
    if (!labelOnly && !nameOnly) text.toIntOrNull()?.takeIf { it in 1..pages.size }?.let { return it - 1 }
    return pages.indices.filter { index -> (!labelOnly && pages[index].title.trim().equals(wanted, true)) || (!nameOnly && pages[index].pdfIndex?.let { pdfLabels[it]?.equals(wanted, true) } == true) }.singleOrNull()
}


/**
 * The page browser's search. A plain number is that physical page, and `name:`/`label:` is the
 * exact page they resolve to, so "12" never also finds 112 and page 1 never brings 10–19 along.
 * Other text keeps its partial title search, plus a page whose PDF label it names exactly.
 */
internal fun browsePages(pages: List<NotePage>, pdfLabels: Map<Int, String>, query: String, filter: PageFilter): List<IndexedValue<NotePage>> {
    val text = query.trim()
    val resolved = resolvePageLabel(pages, pdfLabels, text)
    val prefixed = text.startsWith("label:", true) || text.startsWith("name:", true)
    val resolvedHit = listOfNotNull(resolved?.let { IndexedValue(it, pages[it]) })
    val number = text.toIntOrNull()
    val hits = when {
        prefixed || (number != null && resolved != null) -> resolvedHit
        // A number that is no page here searches titles only ("2012"), so "0" never finds "Page 10".
        number != null -> pages.withIndex().filter { it.value.title.contains(text, ignoreCase = true) }
        else -> (organizePages(pages, text) + resolvedHit).distinctBy { it.index }.sortedBy { it.index }
    }
    return hits.filter { (filter != PageFilter.BOOKMARKED || it.value.bookmarked) && (filter != PageFilter.REDO || it.value.redoFlag) }
}
