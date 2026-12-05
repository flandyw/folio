package com.folio.notes.editor

import org.junit.Assert.*
import org.junit.Test

class EditorCommandSearchTest {
    private val undo = EditorCommand("Undo", "Ctrl + Z") {}
    private val paste = EditorCommand("Paste selection", "Ctrl + V", false, "Copy something first") {}
    private val commands = listOf(undo, paste)

    @Test fun exactActionAndShortcutLeadLongerMatches() {
        val history = EditorCommand("Undo history") {}
        val other = EditorCommand("Shortcut reference", reason = "Ctrl+Z") {}
        val catalog = listOf(history, other, undo)
        assertEquals(undo, matchingEditorCommands(catalog, "Undo").first())
        assertEquals(undo, matchingEditorCommands(catalog, "ctrl + z").first())
    }

    @Test fun compactAndSpacedShortcutsFindTheSameAction() {
        listOf("ctrl+z", "CTRL + Z", " Ctrl  +  Z ", "undo ctrl z").forEach {
            assertEquals(it, listOf(undo), matchingEditorCommands(commands, it))
        }
    }

    @Test fun unavailableActionsCanBeFoundByTheirExplanationButStayDisabled() {
        val result = matchingEditorCommands(commands, "first copy")
        assertEquals(listOf(paste), result)
        assertFalse(result.single().enabled)
    }

    @Test fun allTermsMustMatchAndBlankSearchPreservesOrder() {
        assertTrue(matchingEditorCommands(commands, "undo paste").isEmpty())
        assertEquals(commands, matchingEditorCommands(commands, " \t "))
    }

    @Test fun filteringNeverExecutesAnAction() {
        var called = false
        val command = EditorCommand("Delete") { called = true }
        assertEquals(listOf(command), matchingEditorCommands(listOf(command), "delete"))
        assertFalse(called)
    }

    @Test fun unicodeSpacesSplitWordsAndSurroundShortcutPlus() {
        listOf("Ctrl + Z", "ctrl +z", "undo ctrl z").forEach {
            assertEquals(it, listOf(undo), matchingEditorCommands(commands, it))
        }
        val result = matchingEditorCommands(commands, "copy first")
        assertEquals(listOf(paste), result)
        assertFalse(result.single().enabled)
        assertEquals(commands, matchingEditorCommands(commands, "  "))
        assertTrue(matchingEditorCommands(commands, "undo paste").isEmpty())
    }

    @Test fun enabledActionsAreNotFoundByTheirUnavailableExplanation() {
        val copy = EditorCommand("Copy selection", "Ctrl+C", true, "Select content first") {}
        val cut = EditorCommand("Cut selection", "Ctrl+X", false, "Select content first") {}
        assertEquals(listOf(cut), matchingEditorCommands(listOf(copy, cut), "content first"))
        assertEquals(listOf(copy, cut), matchingEditorCommands(listOf(copy, cut), "selection"))
    }

    @Test fun exactMultiwordTitleLeadsDespiteRepeatedOrUnicodeSpaces() {
        val history = EditorCommand("Undo edit history") {}
        val exact = EditorCommand("Undo edit") {}
        val catalog = listOf(history, exact)
        listOf("undo  edit", "Undo\u00A0edit", " undo \t edit ").forEach {
            assertEquals(it, exact, matchingEditorCommands(catalog, it).first())
        }
        val spacedTitle = EditorCommand("Undo  edit") {}
        assertEquals(spacedTitle, matchingEditorCommands(listOf(history, spacedTitle), "undo edit").first())
    }

    @Test fun arrowsCycleFromTheShownRowAfterTheListShrinks() {
        // Row 4 of 5 was highlighted, then two actions became unavailable: row 2 (the last) is shown.
        assertEquals(2, cycledCommandIndex(4, 3, 0))
        assertEquals(0, cycledCommandIndex(4, 3, 1))
        assertEquals(1, cycledCommandIndex(4, 3, -1))
        assertEquals(2, cycledCommandIndex(0, 3, -1))
        assertEquals(0, cycledCommandIndex(7, 0, 1))
    }

    @Test fun gestureSearchMatchesEveryWordAcrossTitleAndDetail() {
        val title = "Pen side button"
        val detail = "On supported pens, hold the primary side button before touching the page to erase."
        assertTrue(matchesGesture(title, detail, "pen erase"))
        assertTrue(matchesGesture(title, detail, "ERASE  pen"))
        assertFalse(matchesGesture(title, detail, "pen redo"))
        // The words are not glued together across the title/detail boundary.
        assertFalse(matchesGesture("Pages", "Long-press", "pageslong"))
        assertTrue(matchesGesture(title, detail, ""))
        assertTrue(matchesGesture(title, detail, " \u00a0 "))
    }
}
