package com.folio.notes.model

/** Named pages keep their physical page numbers when the browser is filtered. */
enum class PageFilter(val label: String) { ALL("All pages"), BOOKMARKED("Bookmarks"), REDO("Redo") }

fun NotePage.displayTitle(index: Int): String = title.ifBlank { "Page ${index + 1}" }

internal fun NotePage.matchesFilter(filter: PageFilter) = when (filter) {
    PageFilter.ALL -> true
    PageFilter.BOOKMARKED -> bookmarked
    PageFilter.REDO -> redoFlag
}

private val pageWordBreak = Regex("[\\s\\p{Z}]+")

fun organizePages(pages: List<NotePage>, query: String = "", filter: PageFilter = PageFilter.ALL,
    labels: Map<Int, String> = emptyMap()): List<IndexedValue<NotePage>> {
    val words = query.trim().split(pageWordBreak).filter { it.isNotBlank() }
    return pages.withIndex().filter { (index, page) ->
        if (!page.matchesFilter(filter)) return@filter false
        if (words.isEmpty()) return@filter true
        val label = page.pdfIndex?.let(labels::get).orEmpty()
        val title = "Page ${index + 1} ${page.title} $label"
        words.all { title.contains(it, ignoreCase = true) }
    }
}

/** A disk read supplies content only; organisation may have changed while it was in flight. */
fun NotePage.withLoadedContent(content: NotePage): NotePage = copy(
    strokes = content.strokes, texts = content.texts, images = content.images, layers = content.layers,
    revision = maxOf(revision, content.revision), loaded = true
)
