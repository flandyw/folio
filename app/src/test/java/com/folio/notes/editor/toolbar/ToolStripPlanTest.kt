package com.folio.notes.editor.toolbar

import com.folio.notes.model.Tool
import org.junit.Assert.*
import org.junit.Test

class ToolStripPlanTest {
    @Test fun narrowPanesKeepActiveToolAndRespectHiddenSlots() {
        val layout = ToolbarLayout(hidden = setOf(ToolbarSlot.IMAGE))
        for (button in listOf(40f, 48f)) for (names in listOf(false, true)) {
            val pitch = if (names) 78f else button + 2
            for (width in 112..1400) {
                val plan = layout.planStrip(width.toFloat(), button, pitch - 2f, Tool.LASER, UndoButtons.BOTH, 2)
                assertFalse(ToolbarSlot.IMAGE in plan.primary)
                assertFalse(plan.redo && !plan.undo)
                if (width >= button * 2 + 11 + pitch) assertTrue(ToolbarSlot.LASER in plan.primary)
                val occupied = button * 2 + 11 + pitch * plan.primary.size +
                    (if (plan.undo) button + 11 else 0f) + (if (plan.redo) button + 2 else 0f) +
                    (if (plan.presets) 212 else 0)
                assertTrue(occupied <= width)
            }
        }
    }

    @Test fun savedOrderAndHistoryChoiceWin() {
        val layout = ToolbarLayout(order = listOf(ToolbarSlot.IMAGE, ToolbarSlot.PEN))
        val plan = layout.planStrip(700f, 48f, 76f, Tool.PEN, UndoButtons.NONE, 2)
        assertEquals(layout.order, plan.primary)
        assertTrue(plan.presets)
        assertFalse(plan.undo)
    }
}
