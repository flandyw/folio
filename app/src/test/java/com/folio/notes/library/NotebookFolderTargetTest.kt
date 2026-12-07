package com.folio.notes.library

import com.folio.notes.model.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotebookFolderTargetTest {
    private val folders = listOf(
        Folder("maths", "Maths"),
        Folder("maths-term", "Term 1", "maths"),
        Folder("music", "Music"),
        Folder("music-term", "Term 1", "music"),
    )

    @Test fun filedNotebookReturnsItsFolderFromLibraryOrAnotherFolder() {
        assertEquals("maths-term", notebookFolderTarget("maths-term", null, folders, false, false))
        assertEquals("maths-term", notebookFolderTarget("maths-term", "music-term", folders, false, false))
    }

    @Test fun descendantSearchResultReturnsTheChildNotTheCurrentFolder() {
        assertEquals("maths-term", notebookFolderTarget("maths-term", "maths", folders, false, false))
    }

    @Test fun currentMissingAndUnfiledFoldersHaveNoTarget() {
        assertNull(notebookFolderTarget("maths-term", "maths-term", folders, false, false))
        assertNull(notebookFolderTarget("missing", null, folders, false, false))
        assertNull(notebookFolderTarget(null, "maths", folders, false, false))
        assertNull(notebookFolderTarget(null, null, folders, false, false))
    }

    @Test fun selectionAndNotebookPickersHaveNoTarget() {
        assertNull(notebookFolderTarget("maths-term", null, folders, selecting = true, pickingNotebook = false))
        assertNull(notebookFolderTarget("maths-term", null, folders, selecting = false, pickingNotebook = true))
    }
}
