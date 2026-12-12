package com.folio.notes.editor.toolbar

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickBarTest {
    @Test fun accountsForControlsInEachGroup() {
        assertEquals(413f, quickBarWidth(40f, 3, 0, 5, true), .01f)
        assertEquals(493f, quickBarWidth(48f, 3, 0, 5, true), .01f)
        assertEquals(381f, quickBarWidth(40f, 0, 3, 5, false), .01f)
        assertEquals(425f, quickBarWidth(40f, 0, 4, 5, false), .01f)
    }
}
