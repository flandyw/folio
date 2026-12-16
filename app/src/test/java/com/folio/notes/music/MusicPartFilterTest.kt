package com.folio.notes.music

import org.junit.Assert.*
import org.junit.Test

class MusicPartFilterTest {
    private val cello = MusicScore("cello", "Suite No. 1", 6, composer = "Bach", part = "Cello", starred = true)
    private val violin = MusicScore("violin", "Partita", 8, composer = "Bach", part = "Violin I")
    private val violinLower = MusicScore("violin2", "Spring", 4, composer = "Vivaldi", part = " violin i ",
        ink = listOf(MusicStroke(0, emptyList())))
    private val piano = MusicScore("piano", "Nocturne", 3, composer = "Chopin", part = "Piano")
    private val unassigned = MusicScore("none", "Etude", 2, composer = "Chopin")
    private val shelf = listOf(cello, violin, violinLower, piano, unassigned)

    private fun ids(filter: MusicFilter, query: String = "") =
        organizeScores(shelf, query, MusicSort.TITLE, filter).map { it.id }.toSet()

    @Test fun partMatchingIgnoresCaseAndSurroundingSpace() {
        assertEquals(setOf("violin", "violin2"), ids(MusicFilter(part = "VIOLIN I")))
        assertEquals(setOf("violin", "violin2"), ids(MusicFilter(part = "  violin i")))
        assertEquals(setOf("cello"), ids(MusicFilter(part = "cello")))
    }

    @Test fun partMatchIsWholeNameNotSubstring() {
        assertTrue(ids(MusicFilter(part = "Violin")).isEmpty())
    }

    @Test fun blankPartKeepsWholeShelf() {
        assertEquals(shelf.map { it.id }.toSet(), ids(MusicFilter(part = "  ")))
        assertFalse(MusicFilter(part = " ").active)
    }

    @Test fun partNamesAreDistinctSortedAndBlankFree() {
        assertEquals(listOf("Cello", "Piano", "Violin I"), partNames(shelf))
        assertTrue(partNames(listOf(unassigned)).isEmpty())
    }

    @Test fun pickingSamePartClearsFilter() {
        val picked = MusicFilter().withPart("Cello")
        assertEquals(MusicFilter(part = "Cello"), picked)
        assertTrue(picked.active)
        assertEquals(MusicFilter(), picked.withPart("cello"))
        assertEquals(MusicFilter(part = "Piano"), picked.withPart("Piano"))
    }

    @Test fun withPartKeepsOtherFilters() {
        val filter = MusicFilter(favoritesOnly = true, composer = "Bach").withPart("Cello")
        assertEquals(MusicFilter(favoritesOnly = true, composer = "Bach", part = "Cello"), filter)
    }

    @Test fun combinesWithComposerFavouritesAndAnnotated() {
        assertEquals(setOf("violin"), ids(MusicFilter(composer = "Bach", part = "Violin I")))
        assertEquals(setOf("violin2"), ids(MusicFilter(composer = "Vivaldi", part = "Violin I")))
        assertTrue(ids(MusicFilter(composer = "Chopin", part = "Cello")).isEmpty())
        assertEquals(setOf("cello"), ids(MusicFilter(favoritesOnly = true, part = "Cello")))
        assertTrue(ids(MusicFilter(favoritesOnly = true, part = "Violin I")).isEmpty())
        assertEquals(setOf("violin2"), ids(MusicFilter(annotatedOnly = true, part = "violin i")))
    }

    @Test fun combinesWithSearchQuery() {
        assertEquals(setOf("violin2"), ids(MusicFilter(part = "Violin I"), "spring"))
    }

    @Test fun clearingFiltersDropsPart() {
        val cleared = MusicFilter(favoritesOnly = true, annotatedOnly = true, composer = "Bach", part = "Cello")
            .copy(favoritesOnly = false, annotatedOnly = false, unfinishedOnly = false, composer = "", part = "")
        assertEquals(MusicFilter(), cleared)
        assertFalse(cleared.active)
        assertEquals(shelf.size, ids(cleared).size)
    }
}
