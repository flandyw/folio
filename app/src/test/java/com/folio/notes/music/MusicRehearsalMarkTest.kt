package com.folio.notes.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MusicRehearsalMarkTest {
    private val first = MusicMark(2, "Coda")
    private val second = MusicMark(0, "Intro")
    private val duplicate = first.copy()
    private val score = MusicScore("score", "Practice", pages = 3, page = 1, marks = listOf(first, duplicate, second))
    private val target = score.marks.withIndex().sortedBy { it.value.page }.last()

    @Test fun filterTrimsAndIgnoresCaseWithoutLosingDuplicateIndicesOrPageOrder() {
        val earlyCoda = MusicMark(0, "coda")
        val marks = score.marks + earlyCoda

        assertEquals(listOf(IndexedValue(3, earlyCoda), IndexedValue(0, first), IndexedValue(1, duplicate)),
            filterRehearsalMarks(marks, " \tOdA \n"))
        assertEquals(listOf(2, 3, 0, 1), filterRehearsalMarks(marks, " \t").map { it.index })
        assertEquals(emptyList<IndexedValue<MusicMark>>(), filterRehearsalMarks(marks, "missing"))
    }

    @Test fun editingAFilteredDuplicateUsesItsOriginalIndex() {
        val unsorted = score.copy(marks = listOf(second, first, duplicate))
        val hit = filterRehearsalMarks(unsorted.marks, "coda")[1]

        val renamed = unsorted.withRenamedMark(hit, "Finale")
        assertEquals(listOf(second, first, MusicMark(2, "Finale")), renamed.marks)
        assertSame(first, renamed.marks[1])

        val removed = unsorted.withRemovedMark(hit)
        assertEquals(listOf(second, first), removed.marks)
        assertSame(first, removed.marks[1])
        assertSame(renamed, renamed.withRemovedMark(hit))
    }

    @Test fun renameTrimsAndChangesOnlyTheSelectedOccurrenceInOriginalOrder() {
        val renamed = score.withRenamedMark(target, " \tFinale  \n")

        assertEquals(score.copy(marks = listOf(first, MusicMark(2, "Finale"), second)), renamed)
        assertSame(first, renamed.marks[0])
        assertSame(second, renamed.marks[2])
    }

    @Test fun blankAndUnchangedNamesAreNoOps() {
        assertSame(score, score.withRenamedMark(target, " \t\n"))
        assertSame(score, score.withRenamedMark(target, " Coda "))
    }

    @Test fun staleTargetDoesNotRenameAReplacementEvenIfItLooksTheSame() {
        val renamed = score.copy(marks = listOf(first, duplicate.copy(name = "Changed"), second))
        assertSame(renamed, renamed.withRenamedMark(target, "Finale"))
        val shifted = score.copy(marks = listOf(second, first, duplicate))
        assertSame(shifted, shifted.withRenamedMark(target, "Finale"))
    }

    @Test fun outOfBoundsTargetsAreNoOps() {
        assertSame(score, score.withRenamedMark(IndexedValue(-1, first), "Finale"))
        val removed = score.copy(marks = listOf(first))
        assertSame(removed, removed.withRenamedMark(target, "Finale"))
    }

    @Test fun filterTreatsAnyRunOfSpacesAsOneButKeepsThePhraseTogether() {
        val marks = listOf(MusicMark(3, "First\u00a0 Coda"), MusicMark(1, "First Coda"), MusicMark(2, "Coda First"))
        for (query in listOf("first coda", "First  Coda", " first\u2009coda ")) {
            assertEquals(query, listOf(1, 0), filterRehearsalMarks(marks, query).map { it.index })
        }
    }
}
