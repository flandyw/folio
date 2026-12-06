package com.folio.notes.workspace

import org.json.JSONArray
import org.json.JSONObject

internal object SavedWorkspaceList {
    data class Row(
        val index: Int,
        val snapshot: JSONObject,
        val name: String,
        val editorTitle: String?,
        val companionTitle: String?
    ) {
        val available: Boolean get() = editorTitle != null && companionTitle != null
    }

    fun search(items: List<JSONObject>, titlesById: Map<String, String>, query: String): List<Row> {
        val needle = query.trim()
        return items.mapIndexedNotNull { index, item ->
            val row = Row(index, item, item.optString("name"), titlesById[item.optString("editor")], titlesById[item.optString("companion")])
            row.takeIf {
                needle.isEmpty() || it.name.contains(needle, ignoreCase = true) ||
                    it.editorTitle?.contains(needle, ignoreCase = true) == true ||
                    it.companionTitle?.contains(needle, ignoreCase = true) == true
            }
        }
    }

    fun parse(raw: String?): List<JSONObject> {
        val array = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }

    fun renameError(items: List<JSONObject>, index: Int, name: String): String? = when {
        index !in items.indices -> "This workspace is no longer available."
        name.isBlank() -> "Enter a workspace name."
        items.indices.any { it != index && items[it].optString("name").trim().equals(name.trim(), true) } ->
            "A workspace with this name already exists."
        else -> null
    }

    fun rename(items: List<JSONObject>, index: Int, name: String): List<JSONObject> {
        require(renameError(items, index, name) == null)
        return items.mapIndexed { i, item ->
            if (i == index) JSONObject(item.toString()).put("name", name.trim()) else item
        }
    }

    fun move(items: List<JSONObject>, index: Int, offset: Int): List<JSONObject> {
        if (offset !in listOf(-1, 1) || index !in items.indices || index + offset !in items.indices) return items
        return items.toMutableList().apply { add(index + offset, removeAt(index)) }
    }
}
