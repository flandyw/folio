package com.folio.notes.editor.toolbar

import com.folio.notes.model.StrokeStyle
import com.folio.notes.model.Tool
import org.junit.Assert.assertEquals
import org.junit.Test

class ToolPresetsTest {
    private fun preset(id: String, name: String = id) = ToolPreset(
        id = id, name = name, tool = Tool.LINE, color = 0xFF123456.toInt(),
        width = 3.5f, opacity = 0.6f, style = StrokeStyle.DASHED
    )

    @Test fun movesSwapNeighborsAndRespectListBounds() {
        val first = preset("first")
        val middle = preset("middle")
        val last = preset("last")
        val saved = listOf(first, middle, last)

        assertEquals(listOf(middle, first, last), ToolPresets.moveUp(saved, middle.id))
        assertEquals(listOf(first, last, middle), ToolPresets.moveDown(saved, middle.id))
        assertEquals(saved, ToolPresets.moveUp(saved, first.id))
        assertEquals(saved, ToolPresets.moveDown(saved, last.id))
        assertEquals(listOf(first, middle, last), saved)
    }

    @Test fun unknownIdsLeaveTheListUnchanged() {
        val saved = listOf(preset("first"))
        assertEquals(saved, ToolPresets.moveUp(saved, "missing"))
        assertEquals(saved, ToolPresets.moveDown(saved, "missing"))
        assertEquals(saved, ToolPresets.duplicate(saved, "missing", "copy"))
    }

    @Test fun duplicateUsesFirstAvailableNameIgnoringCase() {
        val source = preset("line", "Line")
        val saved = listOf(source, preset("next", "Another line"))
        val copied = ToolPresets.duplicate(saved, source.id, "copy")
        assertEquals(saved + source.copy(id = "copy", name = "Line Copy"), copied)

        val withTakenNames = saved + listOf(preset("taken", "line copy"), preset("taken2", "LINE COPY 2"))
        assertEquals(
            withTakenNames + source.copy(id = "copy3", name = "Line Copy 3"),
            ToolPresets.duplicate(withTakenNames, source.id, "copy3")
        )
    }

    @Test fun duplicateFitsSuffixWithinNameLimitAndPreservesSettings() {
        val source = preset("line", "12345678901234567890")
        val first = ToolPresets.duplicate(listOf(source), source.id, "first")
        val second = ToolPresets.duplicate(first, source.id, "second")
        assertEquals(listOf(
            source,
            source.copy(id = "first", name = "123456789012345 Copy"),
            source.copy(id = "second", name = "1234567890123 Copy 2")
        ), second)
    }

    @Test fun duplicateCanFillLastSlotButNeverReplacesExistingPreset() {
        val saved = List(ToolPresets.MAX_PRESETS - 1) { preset("Preset $it") }
        val full = ToolPresets.duplicate(saved, saved.first().id, "copy")
        assertEquals(ToolPresets.MAX_PRESETS, full.size)
        assertEquals(saved, full.dropLast(1))
        assertEquals(full, ToolPresets.duplicate(full, saved.first().id, "overflow"))
    }

    @Test fun encodingRoundTripPreservesReorderedAndDuplicatedPresets() {
        val saved = listOf(preset("first"), preset("second"))
        val reordered = ToolPresets.moveUp(saved, "second")
        val duplicated = ToolPresets.duplicate(reordered, "first", "copy")

        assertEquals(duplicated, ToolPresets.decode(ToolPresets.encode(duplicated)))
    }
}
