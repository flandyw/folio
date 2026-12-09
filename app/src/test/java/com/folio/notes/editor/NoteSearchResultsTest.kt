package com.folio.notes.editor

import com.folio.notes.pdf.PdfSearchHit
import org.junit.Assert.*
import org.junit.Test

class NoteSearchResultsTest {
    private fun source(vararg ids: String, handwriting: Boolean = false) = NoteSearchSource(ids.map { it to 1 }, handwriting)
    private val pages = source("a", "b", "c")
    private val results = NoteSearchResults("note", "cell", pages,
        listOf("Typed note" to PdfSearchHit(0, 1, "cell wall"), "PDF" to PdfSearchHit(2, 3, "cell division")))

    @Test fun validResultsStillResolveToTheirPages() {
        val hits = results.validFor("note", "cell", pages)!!
        assertEquals(listOf(0, 2), hits.map { it.second.pageIndex })
        assertEquals(listOf("a", "c"), hits.map { pages.pages[it.second.pageIndex].first })
    }

    @Test fun shrunkOrReorderedPageListDropsStaleHits() {
        assertNull(results.validFor("note", "cell", source("a", "b")))
        assertNull(results.validFor("note", "cell", source("c", "b", "a")))
        assertNull(results.validFor("note", "cell", source("a", "x", "c")))
    }

    @Test fun inPlaceEditWithSamePageIdsDropsStaleHits() {
        val edited = NoteSearchSource(listOf("a" to 1, "b" to 2, "c" to 1), handwriting = false)
        assertNull(results.validFor("note", "cell", edited))
    }

    @Test fun turningHandwritingOffDropsHandwritingResults() {
        val withInk = NoteSearchResults("note", "cell", source("a", "b", "c", handwriting = true),
            results.hits + ("Handwriting" to PdfSearchHit(1, 1, "cell membrane")))
        assertEquals(3, withInk.validFor("note", "cell", source("a", "b", "c", handwriting = true))!!.size)
        assertNull(withInk.validFor("note", "cell", source("a", "b", "c", handwriting = false)))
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
        assertTrue(indexed.validFor("note", "cell", source("c", "b", "a")).orEmpty().isEmpty())
    }

    @Test fun outOfRangeHitsNeverReachTheList() {
        val odd = NoteSearchResults("note", "x", pages, listOf("PDF" to PdfSearchHit(-1, 1, "x"), "PDF" to PdfSearchHit(3, 1, "x"), "PDF" to PdfSearchHit(1, 1, "x")))
        assertEquals(listOf(1), odd.validFor("note", "x", pages)!!.map { it.second.pageIndex })
    }

    @Test fun completedSearchWithNoHitsRemainsValid() {
        val empty = NoteSearchResults("note", "missing", pages, emptyList())
        assertEquals(emptyList<Pair<String, PdfSearchHit>>(), empty.validFor("note", "missing", pages))
    }

    @Test fun snapshotMustMatchTheSourcePagesAndNotBeOlder() {
        assertTrue(pages.describes(listOf("a" to 1, "b" to 1, "c" to 1)))
        assertTrue(pages.describes(listOf("a" to 1, "b" to 3, "c" to 1)))
        assertFalse(pages.describes(listOf("a" to 1, "b" to 0, "c" to 1)))
        assertFalse(pages.describes(listOf("a" to 1, "c" to 1, "b" to 1)))
        assertFalse(pages.describes(listOf("a" to 1, "b" to 1)))
    }
}
