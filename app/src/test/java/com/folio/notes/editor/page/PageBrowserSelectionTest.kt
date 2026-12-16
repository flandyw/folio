package com.folio.notes.editor.page

import com.folio.notes.model.NotePage
import com.folio.notes.model.PageFilter
import com.folio.notes.model.browsePages
import org.junit.Assert.assertEquals
import org.junit.Test

class PageBrowserSelectionTest {
    private val pages = listOf(
        NotePage(id = "a", title = "Review", bookmarked = true),
        NotePage(id = "b", title = "Review", bookmarked = true, redoFlag = true),
        NotePage(id = "c", title = "Review", redoFlag = true),
        NotePage(id = "d", title = "Notes", bookmarked = true),
    )

    @Test fun invertAllPagesTwiceRestoresSelection() {
        val ids = pages.map { it.id }
        val selected = setOf("a")
        val inverted = invertPageSelection(selected, ids)
        assertEquals(setOf("b", "c", "d"), inverted)
        assertEquals(selected, invertPageSelection(inverted, ids))
    }

    @Test fun invertOnlyChangesPagesVisibleUnderFilterAndQuery() {
        val ids = browsePages(pages, emptyMap(), "name:Review", PageFilter.BOOKMARKED).map { it.value.id }
        assertEquals(setOf("b", "c", "d"), invertPageSelection(setOf("a", "c", "d"), ids))
        assertEquals(setOf("a"), invertPageSelection(setOf("a"), emptyList()))
    }

    @Test fun countsUseQueryButNotActiveChipAndIncludeOverlappingFilters() {
        fun counts(query: String) = pageFilterCounts(browsePages(pages, emptyMap(), query, PageFilter.ALL))
        assertEquals(mapOf(PageFilter.ALL to 4, PageFilter.BOOKMARKED to 3, PageFilter.REDO to 2), counts(""))
        assertEquals(mapOf(PageFilter.ALL to 3, PageFilter.BOOKMARKED to 2, PageFilter.REDO to 2), counts("name:Review"))
        assertEquals(mapOf(PageFilter.ALL to 0, PageFilter.BOOKMARKED to 0, PageFilter.REDO to 0), counts("missing"))
    }
}
