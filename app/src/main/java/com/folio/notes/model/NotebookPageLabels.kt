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


/** An explicit label or name is exact. Keep duplicate matches available to pick from. */
internal fun browsePages(pages: List<NotePage>, labels: Map<Int, String>, query: String, filter: PageFilter): List<IndexedValue<NotePage>> {
    val text = query.trim()
    val labelOnly = text.startsWith("label:", true)
    val nameOnly = text.startsWith("name:", true)
    if (!labelOnly && !nameOnly) {
        val number = text.toIntOrNull()
        if (number != null && number in 1..pages.size) {
            val page = pages[number - 1]
            return if (page.matchesFilter(filter)) listOf(IndexedValue(number - 1, page)) else emptyList()
        }
        // Out-of-range numbers can still be titles or printed labels, never partial page positions.
        if (number != null) return pages.withIndex().filter { (_, page) ->
            page.matchesFilter(filter) && (page.title.contains(text) || page.pdfIndex?.let(labels::get) == text)
        }
        return organizePages(pages, text, filter, labels)
    }
    val wanted = text.substringAfter(':').trim()
    if (wanted.isBlank()) return emptyList()
    return pages.withIndex().filter { (_, page) ->
        val candidate = if (labelOnly) page.pdfIndex?.let(labels::get) else page.title.trim()
        page.matchesFilter(filter) && candidate.equals(wanted, ignoreCase = true)
    }
}
