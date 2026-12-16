package com.folio.notes.planner

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class StoplightFilterTest {
    private val now = Instant.parse("2026-06-01T00:00:00Z")

    @Test fun allTermsMustMatchAcrossSearchableFields() {
        val item = JSONObject().put("name", "Differentiate polynomials")
            .put("group", "Calculus").put("check", "Find a tangent").put("type", "Skill")
        val distractor = JSONObject(item.toString()).put("type", "Knowledge")

        assertEquals(listOf(item), StoplightFilter.filter(listOf(item, distractor), "All",
            StoplightFilter.terms("skILL CALC different tangent"), now))
    }

    @Test fun splitsUnicodeWhitespaceAndIgnoresEmptyTerms() {
        assertEquals(listOf("curve", "normal", "slope", "line", "point"),
            StoplightFilter.terms("\tcurve\u00a0normal\u202fslope\u0085line\u3000point\n"))
        assertEquals(emptyList<String>(), StoplightFilter.terms("\u00a0\u0085\n"))
    }

    @Test fun searchIntersectsEveryRatingFilter() {
        val red = item("Graph intercepts", "red")
        val amber = item("Graph gradients", "amber")
        val green = item("Graph curves", "green", "2026-05-01T00:00:00Z")
        val freshGreen = item("Graph points", "green", "2026-05-25T00:00:00Z")
        val unrated = item("Graph normals")
        val unrelated = item("Solve equations", "green", "2026-05-01T00:00:00Z")
        val items = listOf(red, amber, green, freshGreen, unrated, unrelated)
        val terms = StoplightFilter.terms("graph")

        assertEquals(listOf(red, amber, green, freshGreen, unrated), StoplightFilter.filter(items, "All", terms, now))
        assertEquals(listOf(red), StoplightFilter.filter(items, "Red", terms, now))
        assertEquals(listOf(amber), StoplightFilter.filter(items, "Amber", terms, now))
        assertEquals(listOf(green, freshGreen), StoplightFilter.filter(items, "Green", terms, now))
        assertEquals(listOf(amber, green), StoplightFilter.filter(items, "Re-check", terms, now))
        assertEquals(listOf(unrated), StoplightFilter.filter(items, "Unrated", terms, now))
        assertEquals(listOf(green, freshGreen, unrelated), StoplightFilter.filter(items, "Green", emptyList(), now))
    }

    private fun item(name: String, rating: String? = null, ratedAt: String = "2026-05-01T00:00:00Z") =
        JSONObject().put("name", name).apply {
            if (rating != null) put("rating", rating).put("ratedAt", ratedAt)
        }
}
