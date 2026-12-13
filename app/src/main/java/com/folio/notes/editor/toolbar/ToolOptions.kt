package com.folio.notes.editor.toolbar

import android.content.SharedPreferences
import com.folio.notes.app.AppPrefs
import com.folio.notes.ink.LaserDuration
import com.folio.notes.ink.pen.PenPressure
import com.folio.notes.model.ShapePickerTools
import com.folio.notes.model.StrokeStyle
import com.folio.notes.model.Tool

data class ToolOptions(
    val color: Int, val width: Float, val opacity: Float, val pressure: Boolean,
    val pressureSensitivity: Float = 1f, val pressureVariation: Float = 1f,
    val style: StrokeStyle = StrokeStyle.SOLID,
    val pressureCurve: Float = 1f,
    val laserDuration: LaserDuration = LaserDuration.STANDARD
) {
    fun save(prefs: SharedPreferences, tool: Tool) {
        if (tool == Tool.LASER) {
            prefs.edit().putInt("LASER.color", color).putFloat(AppPrefs.LASER_SIZE, AppPrefs.laserSize(width))
                .putString(AppPrefs.LASER_DURATION, laserDuration.name).apply()
            return
        }
        prefs.edit().putInt("${tool.name}.color", color).putFloat("${tool.name}.width", width)
            .putFloat("${tool.name}.opacity", opacity).putBoolean("${tool.name}.pressure", pressure)
            .putFloat("${tool.name}.pressureSensitivity", PenPressure.sensitivity(pressureSensitivity))
            .putFloat("${tool.name}.pressureVariation", PenPressure.variation(pressureVariation))
            .putFloat("${tool.name}.pressureCurve", PenPressure.curve(pressureCurve))
            .putString("${tool.name}.style", style.name).apply()
    }
    companion object {
        /** The laser's colours: bright enough to read over ink and paper alike, in light or dark. */
        val LASER_COLORS = listOf(0xFFE53935.toInt(), 0xFF2E7D32.toInt(), 0xFF1E88E5.toInt(), 0xFFD81B60.toInt(), 0xFFFB8C00.toInt(), 0xFF8E24AA.toInt())
        val LASER_COLOR_NAMES = listOf("Red", "Green", "Blue", "Pink", "Orange", "Purple")
        /** Finer defaults for math: thin pen, tiny ruler-straight line, compact eraser. */
        fun defaults(tool: Tool) = ToolOptions(
            when (tool) { Tool.HIGHLIGHTER -> InkColors.swatches[2]; Tool.LASER -> LASER_COLORS.first(); else -> InkColors.swatches.first() },
            when (tool) { Tool.HIGHLIGHTER -> 18f; Tool.ERASER -> 26f; Tool.LASER -> AppPrefs.DEFAULT_LASER_SIZE; in ShapePickerTools -> 2f; else -> 2.2f },
            if (tool == Tool.HIGHLIGHTER) 72f / 255f else 1f, true)
        fun load(prefs: SharedPreferences, tool: Tool): ToolOptions {
            val d = defaults(tool)
            if (tool == Tool.LASER) return d.copy(
                color = prefs.getInt("LASER.color", d.color),
                width = AppPrefs.laserSize(prefs.getFloat(AppPrefs.LASER_SIZE, d.width)),
                laserDuration = AppPrefs.laserDuration(prefs.getString(AppPrefs.LASER_DURATION, null)),
            )
            return ToolOptions(prefs.getInt("${tool.name}.color", d.color), prefs.getFloat("${tool.name}.width", d.width),
                prefs.getFloat("${tool.name}.opacity", d.opacity), prefs.getBoolean("${tool.name}.pressure", d.pressure),
                PenPressure.sensitivity(prefs.getFloat("${tool.name}.pressureSensitivity", 1f)),
                PenPressure.variation(prefs.getFloat("${tool.name}.pressureVariation", 1f)),
                try { StrokeStyle.valueOf(prefs.getString("${tool.name}.style", "SOLID") ?: "SOLID") } catch (_: Exception) { StrokeStyle.SOLID },
                PenPressure.curve(prefs.getFloat("${tool.name}.pressureCurve", 1f)))
        }
    }
}

/** Quick switches shown in the editor as a row over the page. */
object EditorQuickPrefs {
    const val ERASER_SINGLE_STROKE = "eraserSingleStroke"
    const val PULL_TO_ADD_PAGE = "pullToAddPage"
    const val ERASER_PRESSURE = "eraserPressure"
    const val SCRIBBLE_TO_ERASE = "scribbleToErase"
    const val SCRIBBLE_SENSITIVITY = "scribbleSensitivity"
    const val SCRIBBLE_HOLD = "scribbleHold"
    const val ERASER_WHOLE_STROKE = "eraserWholeStroke"
    const val SHAPE_MEASUREMENTS = "shapeMeasurements"
    const val MULTI_TOUCH_UNDO = "multiTouchUndo"
}
