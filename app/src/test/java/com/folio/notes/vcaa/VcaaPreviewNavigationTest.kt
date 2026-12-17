package com.folio.notes.vcaa

import org.junit.Assert.assertEquals
import org.junit.Test

class VcaaPreviewNavigationTest {
    @Test fun displayPageIsOneBased() {
        assertEquals(1, vcaaPreviewDisplayPage(0))
        assertEquals(3, vcaaPreviewDisplayPage(2))
        assertEquals(8, vcaaPreviewDisplayPage(7))
    }

    @Test fun navigationTargetsAreAdjacentWithinThePaper() {
        assertEquals(1, vcaaPreviewPreviousIndex(2))
        assertEquals(3, vcaaPreviewNextIndex(2, 8))
    }

    @Test fun navigationStopsAtTheFirstAndLastPages() {
        assertEquals(0, vcaaPreviewPreviousIndex(0))
        assertEquals(1, vcaaPreviewNextIndex(0, 8))
        assertEquals(6, vcaaPreviewPreviousIndex(7))
        assertEquals(7, vcaaPreviewNextIndex(7, 8))
    }

    @Test fun singlePagePaperHasNoOtherTarget() {
        assertEquals(0, vcaaPreviewPreviousIndex(0))
        assertEquals(0, vcaaPreviewNextIndex(0, 1))
    }
}
