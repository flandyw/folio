package com.folio.notes.study

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyBlockDisplayTest {
    @Test fun shortListsAlwaysShowEveryBlock() {
        for (total in 0..3) {
            val expected = StudyBlockDisplay(visible = total, remaining = 0)
            assertEquals(expected, studyBlockDisplay(total, expanded = false))
            assertEquals(expected, studyBlockDisplay(total, expanded = true))
        }
    }

    @Test fun collapsedListsShowThreeBlocksAndCountTheRest() {
        assertEquals(StudyBlockDisplay(visible = 3, remaining = 1), studyBlockDisplay(4, expanded = false))
        assertEquals(StudyBlockDisplay(visible = 3, remaining = 2), studyBlockDisplay(5, expanded = false))
    }

    @Test fun expandedListsShowAllBlocksWithNoneRemaining() {
        assertEquals(StudyBlockDisplay(visible = 4, remaining = 0), studyBlockDisplay(4, expanded = true))
        assertEquals(StudyBlockDisplay(visible = 5, remaining = 0), studyBlockDisplay(5, expanded = true))
    }
}
