package com.folio.notes.vcaa

import com.folio.notes.exam.ExamType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class VcaaFilterShortcutsTest {
    private val methods = VcaaFilterShortcut("Methods", VcaaFilterSet(
        study = "Mathematical Methods",
        year = 2024,
        type = ExamType.EXAM_1,
        query = "methods",
        provider = "VCAA",
        availability = VcaaAvailability.NOT_IMPORTED,
        reportsOnly = true,
        sort = VcaaSort.OLDEST,
    ))
    private val physics = VcaaFilterShortcut("Physics", VcaaFilterSet(query = "physics"))
    private val shortcuts = listOf(methods, physics)

    @Test fun renameTrimsTheNameAndPreservesTheFiltersAndPosition() {
        val renamed = VcaaFilterShortcuts.rename(shortcuts, "Methods", "  Methods exams  ")
        assertEquals(listOf(methods.copy(name = "Methods exams"), physics), renamed)
    }

    @Test fun renameRejectsBlankLongAndCollidingNames() {
        for (name in listOf("  ", "x".repeat(VcaaFilterShortcuts.MAX_NAME_LENGTH + 1), "  pHYSICS ")) {
            assertSame(shortcuts, VcaaFilterShortcuts.rename(shortcuts, "Methods", name))
        }
        assertSame(shortcuts, VcaaFilterShortcuts.rename(shortcuts, "Missing", "New name"))
    }

    @Test fun renameIgnoresItsOwnNameAndDoesNotWriteAnUnchangedName() {
        assertNull(VcaaFilterShortcuts.nameError("  Methods ", shortcuts, "Methods"))
        assertSame(shortcuts, VcaaFilterShortcuts.rename(shortcuts, "Methods", "  Methods "))
        assertEquals(listOf(methods.copy(name = "METHODS"), physics),
            VcaaFilterShortcuts.rename(shortcuts, "Methods", "METHODS"))
    }

    @Test fun moveUpAndDownAndKeepTheListWhenTheDestinationIsOutOfBounds() {
        val reordered = listOf(physics, methods)
        assertEquals(reordered, VcaaFilterShortcuts.move(shortcuts, "Physics", -1))
        assertEquals(reordered, VcaaFilterShortcuts.move(shortcuts, "Methods", 1))
        assertSame(shortcuts, VcaaFilterShortcuts.move(shortcuts, "Methods", -1))
        assertSame(shortcuts, VcaaFilterShortcuts.move(shortcuts, "Physics", 1))
        assertSame(shortcuts, VcaaFilterShortcuts.move(shortcuts, "Missing", 1))
    }

    @Test fun codecRoundTripsRenamedAndReorderedShortcuts() {
        val renamed = VcaaFilterShortcuts.rename(shortcuts, "Methods", "Methods exams")
        val moved = VcaaFilterShortcuts.move(renamed, "Methods exams", 1)
        assertEquals(listOf(physics, methods.copy(name = "Methods exams")),
            VcaaFilterShortcuts.decode(VcaaFilterShortcuts.encode(moved)))
    }
}
