package com.folio.notes.music

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicDurationSortTest {
    private val short = MusicScore("short", "Suite", 20, durationSeconds = 120)
    private val long = MusicScore("long", "Etude", 1, durationSeconds = 300)
    private val untimed = MusicScore("untimed", "Aria", 1)

    @Test fun recordedDurationOrdersScoresAndLeavesUntimedLast() {
        val shelf = listOf(untimed, long, short)

        assertEquals(listOf(short, long, untimed), organizeScores(shelf, "", MusicSort.SHORTEST_DURATION))
        assertEquals(listOf(long, short, untimed), organizeScores(shelf, "", MusicSort.LONGEST_DURATION))
    }

    @Test fun equalAndMissingDurationsBreakTiesByCaseInsensitiveTitle() {
        val tied = short.copy(id = "tied", title = "prelude")
        val alsoUntimed = untimed.copy(id = "alsoUntimed", title = "ballade")
        val shelf = listOf(alsoUntimed, short, untimed, tied)

        for (sort in listOf(MusicSort.SHORTEST_DURATION, MusicSort.LONGEST_DURATION)) {
            assertEquals(listOf(tied, short, untimed, alsoUntimed), organizeScores(shelf, "", sort))
        }
    }

    @Test fun searchNarrowsTheDurationOrderedShelf() {
        val shelf = listOf(untimed, short, long.copy(title = "Suite No. 2"))

        assertEquals(listOf("long", "short"), organizeScores(shelf, "suite", MusicSort.LONGEST_DURATION).map { it.id })
        assertEquals(emptyList<MusicScore>(), organizeScores(shelf, "no match", MusicSort.SHORTEST_DURATION))
    }
}
