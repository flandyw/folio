package com.folio.notes.vcaa

import com.folio.notes.exam.ExamType
import org.json.JSONArray
import org.json.JSONObject

internal data class VcaaFilterSet(
    val study: String? = null,
    val year: Int? = null,
    val type: ExamType? = null,
    val query: String = "",
    val provider: String? = null,
    val availability: VcaaAvailability = VcaaAvailability.ALL,
    val reportsOnly: Boolean = false,
    val sort: VcaaSort = VcaaSort.NEWEST,
) {
    val isEmpty: Boolean get() = study == null && year == null && type == null && query.isBlank() &&
        provider == null && availability == VcaaAvailability.ALL && !reportsOnly && sort == VcaaSort.NEWEST
}

internal data class VcaaFilterShortcut(val name: String, val filters: VcaaFilterSet)

internal object VcaaFilterShortcuts {
    const val MAX_NAME_LENGTH = 60

    fun nameError(name: String, shortcuts: List<VcaaFilterShortcut>, editingName: String? = null): String? = when {
        name.isBlank() -> "Enter a name."
        name.trim().length > MAX_NAME_LENGTH -> "Use $MAX_NAME_LENGTH characters or fewer."
        shortcuts.any { it.name != editingName && it.name.equals(name.trim(), ignoreCase = true) } ->
            "A saved filter already has this name."
        else -> null
    }

    fun rename(shortcuts: List<VcaaFilterShortcut>, oldName: String, name: String): List<VcaaFilterShortcut> {
        val index = shortcuts.indexOfFirst { it.name == oldName }
        val trimmed = name.trim()
        if (index < 0 || oldName == trimmed || nameError(name, shortcuts, oldName) != null) return shortcuts
        return shortcuts.toMutableList().apply { this[index] = this[index].copy(name = trimmed) }
    }

    fun move(shortcuts: List<VcaaFilterShortcut>, name: String, offset: Int): List<VcaaFilterShortcut> {
        val from = shortcuts.indexOfFirst { it.name == name }
        val to = from + offset
        if (from < 0 || to !in shortcuts.indices || from == to) return shortcuts
        return shortcuts.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun encode(shortcuts: List<VcaaFilterShortcut>): String = JSONArray(shortcuts.map { (name, filters) ->
        JSONObject().put("name", name)
            .put("study", filters.study)
            .put("year", filters.year)
            .put("type", filters.type?.name)
            .put("query", filters.query)
            .put("provider", filters.provider)
            .put("availability", filters.availability.name)
            .put("reportsOnly", filters.reportsOnly)
            .put("sort", filters.sort.name)
    }).toString()

    fun decode(raw: String?): List<VcaaFilterShortcut> {
        val entries = raw?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
        return buildList {
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val name = (entry.opt("name") as? String)?.trim() ?: continue
                val study = if (entry.isNull("study")) null else (entry.opt("study") as? String)
                    ?.takeIf { it.isNotBlank() } ?: continue
                val year = if (entry.isNull("year")) null else (entry.opt("year") as? Int)
                    ?.takeIf { it > 0 } ?: continue
                val type = if (entry.isNull("type")) null else ExamType.safeValueOf(entry.opt("type") as? String)
                    ?.takeIf { it.isExam } ?: continue
                val availability = entry.opt("availability")
                val sort = entry.opt("sort")
                val filters = VcaaFilterSet(
                    study = study,
                    year = year,
                    type = type,
                    query = entry.opt("query") as? String ?: "",
                    provider = (entry.opt("provider") as? String)?.takeIf { it.isNotBlank() },
                    availability = VcaaAvailability.entries.firstOrNull { it.name == availability } ?: VcaaAvailability.ALL,
                    reportsOnly = entry.opt("reportsOnly") as? Boolean ?: false,
                    sort = VcaaSort.entries.firstOrNull { it.name == sort } ?: VcaaSort.NEWEST,
                )
                if (!filters.isEmpty && nameError(name, this) == null) add(VcaaFilterShortcut(name, filters))
            }
        }
    }
}
