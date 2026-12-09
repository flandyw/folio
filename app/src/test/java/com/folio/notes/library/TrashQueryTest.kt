package com.folio.notes.library

import com.folio.notes.model.Notebook
import com.folio.notes.storage.TrashedNotebook
import org.junit.Assert.assertEquals
import org.junit.Test

class TrashQueryTest {
    private val entries = listOf(
        TrashedNotebook(Notebook(id = "z", title = "Zoology", pages = emptyList()), 20),
        TrashedNotebook(Notebook(id = "a", title = "algebra", pages = emptyList()), 30),
        TrashedNotebook(Notebook(id = "b", title = "Biology", pages = emptyList()), 10)
    )

    @Test fun sortsByDeletedDateByDefaultAndOldestFirst() {
        assertEquals(listOf("a", "z", "b"), queryTrash(entries).map { it.notebook.id })
        assertEquals(listOf("b", "z", "a"), queryTrash(entries, sort = TrashSort.OLDEST).map { it.notebook.id })
    }

    @Test fun sortsNamesIgnoringCaseInBothDirections() {
        assertEquals(listOf("a", "b", "z"), queryTrash(entries, sort = TrashSort.NAME_ASC).map { it.notebook.id })
        assertEquals(listOf("z", "b", "a"), queryTrash(entries, sort = TrashSort.NAME_DESC).map { it.notebook.id })
    }

    @Test fun filtersTitleSubstringsIgnoringCaseAndTrimsQuery() {
        assertEquals(listOf("b", "z"), queryTrash(entries, " OLoG ", TrashSort.NAME_ASC).map { it.notebook.id })
        assertEquals(emptyList<TrashedNotebook>(), queryTrash(entries, "missing"))
    }

    @Test fun handlesEmptyInputsAndBlankQueriesWithoutChangingSource() {
        TrashSort.entries.forEach { sort ->
            assertEquals(emptyList<TrashedNotebook>(), queryTrash(emptyList(), "anything", sort))
            assertEquals(3, queryTrash(entries, "  ", sort).size)
        }
        assertEquals(listOf("z", "a", "b"), entries.map { it.notebook.id })
    }

    @Test fun equalSortKeysKeepTheirOriginalOrder() {
        val tied = entries.map { it.copy(deletedAt = 1, notebook = it.notebook.copy(title = "Same")) }
        TrashSort.entries.forEach { assertEquals(tied, queryTrash(tied, sort = it)) }
    }

    @Test fun selectionKeepsOnlySelectedVisibleAvailableIds() {
        val visible = queryTrash(entries, "ology")
        assertEquals(setOf("z"), selectedTrashIds(setOf("a", "b", "z", "stale"), visible, setOf("a", "z", "stale")))
        assertEquals(emptySet<String>(), selectedTrashIds(setOf("a"), visible, setOf("a", "z", "stale")))
    }

    @Test fun removedOrBusyRowsAreDroppedFromSelection() {
        val visible = queryTrash(entries.filterNot { it.notebook.id == "a" })
        assertEquals(setOf("b"), selectedTrashIds(setOf("a", "b", "z"), visible, setOf("b")))
    }

    @Test fun narrowingAndClearingQueryDoesNotRestoreHiddenSelections() {
        val available = setOf("a", "b", "z")
        val narrowed = selectedTrashIds(setOf("b", "z"), queryTrash(entries, "bio"), available)
        assertEquals(setOf("b"), narrowed)
        assertEquals(setOf("b"), selectedTrashIds(narrowed, queryTrash(entries), available))
    }
}

class TrashDeleteTargetsTest {
    private val entries = listOf(
        TrashedNotebook(Notebook(id = "a", title = "algebra", pages = emptyList()), 30),
        TrashedNotebook(Notebook(id = "b", title = "Biology", pages = emptyList()), 10),
        TrashedNotebook(Notebook(id = "c", title = "Chemistry", pages = emptyList()), 20)
    )

    @Test fun countsOnlyRequestedNotebooksStillInTrashAndNotBusy() {
        val targets = trashDeleteTargets(setOf("a", "b", "gone"), entries, busy = setOf("b"), visible = entries)
        assertEquals(listOf("a"), targets.entries.map { it.notebook.id })
        assertEquals(0, targets.hidden)
    }

    @Test fun hiddenCountsOnlyTargetsTheSearchHides() {
        val visible = queryTrash(entries, "bio")
        assertEquals(2, trashDeleteTargets(setOf("a", "b", "c"), entries, emptySet(), visible).hidden)
        // A search alone does not imply hidden targets: deleting the one visible notebook hides nothing.
        assertEquals(0, trashDeleteTargets(setOf("b"), entries, emptySet(), visible).hidden)
        // Hidden but busy is not a target.
        assertEquals(1, trashDeleteTargets(setOf("a", "b", "c"), entries, setOf("c"), visible).hidden)
    }

    @Test fun nothingLeftToDeleteIsEmpty() {
        val targets = trashDeleteTargets(setOf("a"), entries, setOf("a"), entries)
        assertEquals(0, targets.entries.size)
    }
}
