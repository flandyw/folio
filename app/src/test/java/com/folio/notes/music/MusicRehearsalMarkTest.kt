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
}
