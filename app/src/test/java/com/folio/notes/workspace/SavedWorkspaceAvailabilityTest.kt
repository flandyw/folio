package com.folio.notes.workspace

import com.folio.notes.workspace.SavedWorkspaceList.Availability
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SavedWorkspaceAvailabilityTest {
    private val items = listOf(
        workspace("Lecture", "a", "c"),
        workspace("Review Z", "a", "b"),
        workspace("Review A", "a", "c"),
        workspace("Practice", "d", "a"),
        workspace("Study", "e", "c"),
        workspace("Summary", "a", "e"),
        workspace("Archive", "a", "b")
    )
    private val titles = mapOf("a" to "A", "c" to "C", "e" to "Review notes")

    @Test fun availabilityIntersectsSearchWithoutChangingOrderOrIndexes() {
        fun indexes(availability: Availability) = SavedWorkspaceList.filter(items, titles, " rEvIeW ", availability)
            .map { row ->
                assertSame(items[row.index], row.snapshot)
                row.index
            }

        assertEquals(listOf(1, 2, 4, 5), indexes(Availability.ALL))
        assertEquals(listOf(2, 4, 5), indexes(Availability.READY))
        assertEquals(listOf(1), indexes(Availability.MISSING))
    }

    @Test fun eitherMissingNotebookPreventsOpeningUntilRestored() {
        fun indexes(availability: Availability, notebookTitles: Map<String, String>) =
            SavedWorkspaceList.filter(items, notebookTitles, "", availability).map { it.index }

        assertEquals(listOf(1, 3, 6), indexes(Availability.MISSING, titles))
        val restored = titles + ("b" to "B")
        assertEquals(listOf(3), indexes(Availability.MISSING, restored))
        assertEquals(listOf(0, 1, 2, 4, 5, 6), indexes(Availability.READY, restored))
    }

    private fun workspace(name: String, editorId: String, companionId: String) =
        JSONObject().put("name", name).put("editor", editorId).put("companion", companionId)
}
