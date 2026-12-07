package com.folio.notes.editor

import com.folio.notes.pdf.PdfSearchHit
import org.junit.Assert.*
import org.junit.Test

class NoteSearchResultsTest {
    private val pages = listOf("a", "b", "c")
    private val results = NoteSearchResults("note", "cell", pages,
        listOf("Typed note" to PdfSearchHit(0, 1, "cell wall"), "PDF" to PdfSearchHit(2, 3, "cell division")))

    @Test fun validResultsStillResolveToTheirPages() {
        val hits = results.validFor("note", "cell", pages)!!
        assertEquals(listOf(0, 2), hits.map { it.second.pageIndex })
        assertEquals(listOf("a", "c"), hits.map { pages[it.second.pageIndex] })
    }

    @Test fun shrunkOrReorderedPageListDropsStaleHits() {
        assertNull(results.validFor("note", "cell", listOf("a", "b")))
        assertNull(results.validFor("note", "cell", listOf("c", "b", "a")))
        assertNull(results.validFor("note", "cell", listOf("a", "x", "c")))
    }

    @Test fun changedQueryOrDocumentDropsStaleHits() {
        assertNull(results.validFor("note", "cells", pages))
        assertNull(results.validFor("other", "cell", pages))
        assertNull(null.validFor("note", "cell", pages))
    }

    @Test fun sameQueryAfterPageReorderHasNoCopyableExcerpts() {
        val indexed = NoteSearchResults("note", "cell", pages, results.hits + ("Handwriting" to PdfSearchHit(1, 1, "cell membrane")))
        assertEquals(listOf("cell wall", "cell division", "cell membrane"),
            indexed.validFor("note", "cell", pages).orEmpty().map { it.second.snippet })
        assertTrue(indexed.validFor("note", "cell", listOf("c", "b", "a")).orEmpty().isEmpty())
    }

    @Test fun outOfRangeHitsNeverReachTheList() {
        val odd = NoteSearchResults("note", "x", pages, listOf("PDF" to PdfSearchHit(-1, 1, "x"), "PDF" to PdfSearchHit(3, 1, "x"), "PDF" to PdfSearchHit(1, 1, "x")))
        assertEquals(listOf(1), odd.validFor("note", "x", pages)!!.map { it.second.pageIndex })
    }

    @Test fun completedSearchWithNoHitsRemainsValid() {
        val empty = NoteSearchResults("note", "missing", pages, emptyList())
        assertEquals(emptyList<Pair<String, PdfSearchHit>>(), empty.validFor("note", "missing", pages))
    }
}
