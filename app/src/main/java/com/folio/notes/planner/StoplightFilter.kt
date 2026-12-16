package com.folio.notes.planner

import java.time.Instant
import org.json.JSONObject

internal object StoplightFilter {
    private val whitespace = Regex("[\\s\\p{Z}\\u0085]+")

    fun terms(query: String): List<String> = query.split(whitespace).filter { it.isNotEmpty() }

    fun filter(
        items: List<JSONObject>, rating: String, terms: List<String>, now: Instant = Instant.now(),
    ): List<JSONObject> = items.filter { item ->
        val matchesRating = when (rating) {
            "Red", "Amber", "Green" -> item.optString("rating") == rating.lowercase()
            "Unrated" -> !item.has("rating")
            "Re-check" -> Planner.recheckDue(item, now)
            else -> true
        }
        matchesRating && (terms.isEmpty() || matchesQuery(item, terms))
    }

    private fun matchesQuery(item: JSONObject, terms: List<String>): Boolean {
        val fields = listOf(item.optString("name"), Planner.group(item), item.optString("check"), item.optString("type"))
        return terms.all { term -> fields.any { it.contains(term, ignoreCase = true) } }
    }
}
