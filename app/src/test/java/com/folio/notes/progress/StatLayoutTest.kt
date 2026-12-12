package com.folio.notes.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatLayoutTest {
    @Test fun respectsPaneWidthAndReadingSize() {
        assertEquals(1, statColumns(4, 250f, 1f))
        assertEquals(2, statColumns(4, 360f, 1f))
        assertEquals(2, statColumns(4, 560f, 1f))
        assertEquals(4, statColumns(4, 640f, 1f))
        assertEquals(2, statColumns(4, 640f, 2f))
        assertEquals(3, statColumns(3, 640f, 1f))
        for (count in 1..16) for (width in 0..1500 step 20) {
            assertTrue(statColumns(count, width.toFloat(), 1f) in 1..minOf(count, 4))
        }
    }
}
