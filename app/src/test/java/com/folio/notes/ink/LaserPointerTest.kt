package com.folio.notes.ink

import com.folio.notes.app.AppPrefs
import com.folio.notes.editor.toolbar.ToolOptions
import com.folio.notes.model.Tool
import org.junit.Assert.assertEquals
import org.junit.Test

class LaserPointerTest {
    @Test fun resetAndMissingSettingsUseTheOriginalPointer() {
        val defaults = ToolOptions.defaults(Tool.LASER)
        assertEquals(4f, defaults.width, 0f)
        assertEquals(LaserDuration.STANDARD, defaults.laserDuration)
        assertEquals(defaults.laserDuration, AppPrefs.laserDuration(null))
        assertEquals(defaults.laserDuration, AppPrefs.laserDuration("unknown"))
        assertEquals(defaults.width, AppPrefs.laserSize(Float.NaN), 0f)
        assertEquals(2f, AppPrefs.laserSize(-1f), 0f)
        assertEquals(12f, AppPrefs.laserSize(100f), 0f)
    }

    @Test fun trailDurationChangesBothTheMovingTailAndTheFadeAfterLift() {
        for (duration in LaserDuration.entries) {
            assertEquals(duration, AppPrefs.laserDuration(duration.name))
            assertEquals(1f, duration.alpha(0, -1, duration.tailMs), 0f)
            assertEquals(0f, duration.alpha(0, -1, duration.tailMs + duration.fadeMs), 0f)
            assertEquals(0f, duration.alpha(0, 0, duration.lingerMs + duration.fadeMs), 0f)
        }
        assertEquals(0f, LaserDuration.SHORT.alpha(0, 0, 675), 0f)
        assertEquals(0.5f, LaserDuration.STANDARD.alpha(0, 0, 675), 0f)
        assertEquals(1f, LaserDuration.LONG.alpha(0, 0, 675), 0f)
    }
}
