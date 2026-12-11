package com.folio.notes.model

import org.junit.Assert.*
import org.junit.Test

class PageOrganizationTest {
    @Test fun journalRevisionSurvivesLoadingAlongsideNewerPageOrganisation() {
        val summary = NotePage(id = "page", revision = 3, loaded = false,
            title = "Renamed", bookmarked = true, redoFlag = true, height = 1600f)
        val disk = summary.copy(revision = 8, loaded = true, title = "Old name", bookmarked = false,
            redoFlag = false, height = 1188f, texts = listOf(TextBox(x = 1f, y = 2f, text = "Recovered ink")))
        val loaded = summary.withLoadedContent(disk)
        assertEquals(8, loaded.revision)
        assertTrue(loaded.loaded)
        assertSame(disk.texts, loaded.texts)
        assertEquals("Renamed", loaded.title)
        assertTrue(loaded.bookmarked)
        assertTrue(loaded.redoFlag)
        assertEquals(1600f, loaded.height, 0f)
        assertEquals(9, summary.copy(revision = 9).withLoadedContent(disk).revision)
    }

    @Test fun pageSearchSplitsOnUnicodeSpacesAndKeepsPageNumbersAndFilters() {
        val pages = listOf(NotePage(id = "a", title = "Linear algebra", bookmarked = true),
            NotePage(id = "b", title = "Calculus"), NotePage(id = "c", title = "Algebra linear review", redoFlag = true))
        listOf("linear algebra", "LINEAR algebra", " linear  \talgebra ").forEach {
            assertEquals(it, listOf(0, 2), organizePages(pages, it).map { hit -> hit.index })
        }
        assertEquals(listOf(0), organizePages(pages, "linear algebra", PageFilter.BOOKMARKED).map { it.index })
        assertEquals(listOf(2), organizePages(pages, "linear algebra", PageFilter.REDO).map { it.index })
        assertEquals(listOf(1), organizePages(pages, "page 2").map { it.index })
        assertEquals(listOf(0, 1, 2), organizePages(pages, "  ").map { it.index })
        assertTrue(organizePages(pages, "linear calculus").isEmpty())
    }

    @Test fun browserNumberAndPrefixedSearchesFindOnlyTheExactPage() {
        val pages = List(120) { NotePage(id = "p$it") }.toMutableList()
        pages[4] = pages[4].copy(title = "12", bookmarked = true)
        pages[6] = pages[6].copy(title = "Quadratics", redoFlag = true, pdfIndex = 0)
        pages[7] = pages[7].copy(title = "Quadratics review")
        pages[8] = pages[8].copy(title = "Exam 2012")
        val labels = mapOf(0 to "iv")
        fun found(query: String, filter: PageFilter = PageFilter.ALL) = browsePages(pages, labels, query, filter).map { it.index }
        assertEquals(listOf(0), found("1"))
        assertEquals(listOf(11), found(" 12 "))
        assertEquals(listOf(4), found("name:12"))
        assertEquals(listOf(6), found("label:IV"))
        assertEquals(emptyList<Int>(), found("label:12"))
        assertEquals(emptyList<Int>(), found("12", PageFilter.BOOKMARKED))
        assertEquals(listOf(4), found("name:12", PageFilter.BOOKMARKED))
        assertEquals(emptyList<Int>(), found("label:iv", PageFilter.BOOKMARKED))
        assertEquals(listOf(6), found("iv", PageFilter.REDO))
        // Plain text keeps its partial search, and a number past the last page still searches titles.
        assertEquals(listOf(6, 7), found("quadratics"))
        assertEquals(listOf(8), found("2012"))
        assertEquals(listOf(8), found("0"))
        assertEquals(pages.indices.toList(), found(""))
    }

    @Test fun aSelectedBlockCanOnlyStartAfterThePagesLeftOutsideIt() {
        val ids = listOf("a", "b", "c", "d", "e")
        assertEquals(4, lastPageBlockStart(ids.size, 2))
        assertEquals(listOf("a", "c", "e", "b", "d"), reorderedPageBlock(ids, setOf("b", "d"), lastPageBlockStart(ids.size, 2) - 1))
        assertEquals(listOf("b", "d", "a", "c", "e"), reorderedPageBlock(ids, setOf("b", "d"), 0))
        assertEquals(1, lastPageBlockStart(5, 5))
        assertEquals(6, lastPageBlockStart(5, 0))
    }
}
