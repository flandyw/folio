package com.folio.notes.editor.toolbar

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import com.folio.notes.model.DrawingTools
import com.folio.notes.model.StrokeStyle
import com.folio.notes.model.Tool
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * A one-tap favorite tool setup, like GoodNotes' three pen slots: the drawing tool plus the
 * colour, width and opacity it writes with. Pressure and sensitivity stay with the tool itself,
 * so applying a preset never silently changes how the pen responds to pressure.
 */
data class ToolPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val tool: Tool,
    val color: Int,
    val width: Float,
    val opacity: Float,
    val style: StrokeStyle = StrokeStyle.SOLID
)

/**
 * Pure encoding and list rules for tool presets, free of Android types so the rules stay
 * JVM-testable. Persistence itself lives in [ToolPresetState].
 */
object ToolPresets {
    const val MAX_PRESETS = 8
    const val MAX_NAME = 20

    fun normalizedName(name: String): String = name.trim().take(MAX_NAME)

    fun renameError(presets: List<ToolPreset>, id: String, name: String): String? {
        val trimmed = normalizedName(name)
        return when {
            presets.none { it.id == id } -> "This preset no longer exists."
            trimmed.isEmpty() -> "Enter a preset name."
            presets.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) } ->
                "Another preset already has this name."
            else -> null
        }
    }

    fun rename(presets: List<ToolPreset>, id: String, name: String): List<ToolPreset>? {
        if (renameError(presets, id, name) != null) return null
        return presets.map { if (it.id == id) it.copy(name = normalizedName(name)) else it }
    }

    fun moveUp(presets: List<ToolPreset>, id: String): List<ToolPreset> = move(presets, id, -1)

    fun moveDown(presets: List<ToolPreset>, id: String): List<ToolPreset> = move(presets, id, 1)

    private fun move(presets: List<ToolPreset>, id: String, offset: Int): List<ToolPreset> {
        val index = presets.indexOfFirst { it.id == id }
        val target = index + offset
        if (index < 0 || target !in presets.indices) return presets
        return presets.toMutableList().apply { add(target, removeAt(index)) }
    }

    fun duplicate(presets: List<ToolPreset>, id: String, newId: String): List<ToolPreset> {
        if (presets.size >= MAX_PRESETS || presets.any { it.id == newId }) return presets
        val source = presets.firstOrNull { it.id == id } ?: return presets
        val name = generateSequence(1) { it + 1 }.map { number ->
            val suffix = if (number == 1) " Copy" else " Copy $number"
            source.name.take(MAX_NAME - suffix.length).trimEnd() + suffix
        }.first { candidate -> presets.none { it.name.equals(candidate, ignoreCase = true) } }
        return presets + source.copy(id = newId, name = name)
    }

    fun encode(presets: List<ToolPreset>): String = JSONArray().apply {
        presets.forEach { preset ->
            put(JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("tool", preset.tool.name)
                put("color", preset.color)
                put("width", preset.width.toDouble())
                put("opacity", preset.opacity.toDouble())
                if (preset.style != StrokeStyle.SOLID) put("style", preset.style.name)
            })
        }
    }.toString()

    fun decode(value: String?): List<ToolPreset> {
        if (value.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(value)
            (0 until array.length()).mapNotNull { index ->
                val entry = array.optJSONObject(index) ?: return@mapNotNull null
                val name = normalizedName(entry.optString("name"))
                val tool = try { Tool.valueOf(entry.optString("tool")) } catch (_: Exception) { return@mapNotNull null }
                if (name.isEmpty()) return@mapNotNull null
                // Only drawing tools make sense as presets; the eraser, lasso, text and hand
                // tools have no colour/width worth remembering.
                if (tool !in DrawingTools) return@mapNotNull null
                val id = entry.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                ToolPreset(
                    id = id,
                    name = name,
                    tool = tool,
                    color = entry.optInt("color", 0xFF303431.toInt()),
                    width = entry.optDouble("width", 2.2).toFloat().coerceIn(0.5f, 72f),
                    opacity = entry.optDouble("opacity", 1.0).toFloat().coerceIn(0.05f, 1f),
                    style = if (entry.isNull("style")) StrokeStyle.SOLID
                    else StrokeStyle.safeValueOf(entry.optString("style", "SOLID"))
                )
            }.take(MAX_PRESETS)
        } catch (_: Exception) { emptyList() }
    }

    /** Replaces any preset with the same name (ignoring case), newest last, capped. */
    fun upsert(presets: List<ToolPreset>, preset: ToolPreset): List<ToolPreset> =
        (presets.filterNot { it.name.equals(preset.name, ignoreCase = true) } + preset).takeLast(MAX_PRESETS)

    fun remove(presets: List<ToolPreset>, id: String): List<ToolPreset> =
        presets.filterNot { it.id == id }

    fun fromOptions(name: String, tool: Tool, options: ToolOptions, style: StrokeStyle = StrokeStyle.SOLID): ToolPreset? {
        val trimmed = normalizedName(name)
        if (trimmed.isEmpty()) return null
        if (tool !in DrawingTools) return null
        return ToolPreset(name = trimmed, tool = tool, color = options.color,
            width = options.width, opacity = options.opacity, style = style)
    }
}

/**
 * Live, persisted tool presets shared by the toolbar and the tool settings sheet, so saving in
 * one place is visible in the other immediately.
 */
@Stable
class ToolPresetState(private val prefs: SharedPreferences) {
    private val _presets = mutableStateListOf<ToolPreset>()

    val presets: List<ToolPreset> get() = _presets.toList()

    init {
        _presets.addAll(ToolPresets.decode(prefs.getString(KEY, null)))
    }

    fun save(name: String, tool: Tool, options: ToolOptions, style: StrokeStyle = StrokeStyle.SOLID): Boolean {
        val preset = ToolPresets.fromOptions(name, tool, options, style) ?: return false
        if (_presets.size >= ToolPresets.MAX_PRESETS &&
            _presets.none { it.name.equals(preset.name, ignoreCase = true) }
        ) return false
        replacePresets(ToolPresets.upsert(presets, preset))
        return true
    }

    fun rename(id: String, name: String): Boolean {
        val updated = ToolPresets.rename(presets, id, name) ?: return false
        replacePresets(updated)
        return true
    }

    fun moveUp(id: String) = replacePresets(ToolPresets.moveUp(presets, id))

    fun moveDown(id: String) = replacePresets(ToolPresets.moveDown(presets, id))

    fun duplicate(id: String) = replacePresets(ToolPresets.duplicate(presets, id, UUID.randomUUID().toString()))

    fun delete(id: String) {
        replacePresets(ToolPresets.remove(presets, id))
    }

    private fun replacePresets(updated: List<ToolPreset>) {
        if (updated == presets) return
        _presets.clear()
        _presets.addAll(updated)
        persist()
    }

    private fun persist() {
        prefs.edit().putString(KEY, ToolPresets.encode(_presets.toList())).apply()
    }

    private companion object {
        const val KEY = "toolPresets"
    }
}
