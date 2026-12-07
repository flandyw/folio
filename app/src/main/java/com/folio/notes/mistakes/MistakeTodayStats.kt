package com.folio.notes.mistakes

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One day of the Today forecast; [count] questions fall due on [date]. */
internal data class TodayForecastDay(val date: LocalDate, val cardIds: List<String>) {
    val count get() = cardIds.size
}

/**
 * What the Today view says about the user's day, free of Android types like the scheduler.
 * [laterToday] holds questions that fall due later today but are not due yet; [week] is the
 * six days after today; [nextDueAt] is the soonest not-yet-due question, for the caught-up state.
 */
internal data class TodayStats(
    val reviewedToday: Int,
    val streak: Int,
    val laterToday: TodayForecastDay,
    val week: List<TodayForecastDay>,
    val nextDueAt: String?,
)

internal object MistakeToday {
    const val FORECAST_DAYS = 6

    fun stats(
        mistakes: List<ExamTrackMistake>,
        schedules: Map<String, MistakeSchedule>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): TodayStats {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun day(iso: String): LocalDate? = runCatching { Instant.ofEpochMilli(timestamp(iso)).atZone(zone).toLocalDate() }.getOrNull()
        val reviewDays = HashSet<LocalDate>()
        // Distinct cards, like the daily ring and XP: repeating a card today does not count twice.
        val reviewedToday = HashSet<String>()
        mistakes.forEach { m ->
            m.reviewHistory.forEach { r ->
                val d = day(r.completedAt) ?: return@forEach
                reviewDays += d
                if (d == today) reviewedToday += m.id
            }
        }
        // A streak survives until the end of a day without reviews, so yesterday still counts.
        var cursor = if (today in reviewDays) today else today.minusDays(1)
        var streak = 0
        while (cursor in reviewDays) { streak++; cursor = cursor.minusDays(1) }
        val buckets = List(FORECAST_DAYS + 1) { mutableListOf<Pair<Long, String>>() }
        var next: Pair<Long, String>? = null
        mistakes.forEach { m ->
            if (m.suspended) return@forEach
            val dueAt = schedules[m.id]?.dueAt ?: return@forEach
            val at = runCatching { timestamp(dueAt) }.getOrNull() ?: return@forEach
            if (at <= now) return@forEach
            if (next == null || at < next!!.first) next = at to dueAt
            val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
            val offset = ChronoUnit.DAYS.between(today, date)
            if (offset in 0..FORECAST_DAYS) buckets[offset.toInt()].add(at to m.id)
        }
        val forecast = buckets.mapIndexed { offset, entries ->
            TodayForecastDay(today.plusDays(offset.toLong()), entries.sortedBy { it.first }.map { it.second })
        }
        return TodayStats(
            reviewedToday = reviewedToday.size,
            streak = streak,
            laterToday = forecast.first(),
            week = forecast.drop(1),
            nextDueAt = next?.second,
        )
    }

    /** Due questions per subject, largest first; blank subjects share one bucket. */
    fun subjects(due: List<ExamTrackMistake>, subjectOf: (ExamTrackMistake) -> String): List<Pair<String, Int>> =
        due.groupingBy { subjectOf(it).ifBlank { UNSORTED } }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }

    const val UNSORTED = "Other"
}
