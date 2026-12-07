package com.folio.notes.mistakes

import com.folio.notes.mistakes.review.retryLabel
import com.folio.notes.mistakes.sync.ExamTrackMistakeCodec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import com.folio.notes.mistakes.MistakeLibrarySort as MistakeSort

class MistakeWorkflowTest {
    private val now = 1_800_000_000_000L / 86_400_000L * 86_400_000L + 12 * 3_600_000L
    private val day = 86_400_000L

    private fun card(id: String, due: Long = now, created: Long = now, marksLost: Double? = null,
        reviews: List<Long> = emptyList()): ExamTrackMistake =
        requireNotNull(ExamTrackMistakeCodec.decode(JSONObject().put("id", id).put("attemptId", "")
            .put("question", "Q $id").put("category", "Concept").put("explanation", "").put("correction", "")
            .put("createdAt", isoTime(created)).put("updatedAt", isoTime(created)).put("dueAt", isoTime(due))
            .apply { marksLost?.let { put("marksLost", it) } }
            .put("reviewHistory", JSONArray(reviews.mapIndexed { i, at ->
                JSONObject().put("id", "$id-$i").put("completedAt", isoTime(at)).put("result", "good")
            })).toString()))

    @Test fun librarySortOrdersByDueRecencyAndMarks() {
        val a = card("a", due = now + 2 * day, created = now - 3 * day, marksLost = 1.0)
        val b = card("b", due = now - day, created = now - day, marksLost = 4.0)
        val c = card("c", due = now + day, created = now)
        val cards = listOf(a, b, c)
        val schedules = cards.associate { it.id to MistakeScheduler.getMistakeSchedule(it) }
        assertEquals(listOf("b", "c", "a"), MistakeSort.DUE.sorted(cards, schedules).map { it.id })
        assertEquals(listOf("c", "b", "a"), MistakeSort.NEWEST.sorted(cards, schedules).map { it.id })
        // Cards without marks go last.
        assertEquals(listOf("b", "a", "c"), MistakeSort.MARKS.sorted(cards, schedules).map { it.id })
        assertEquals(MistakeSort.DUE, MistakeSort.parse("nonsense"))
        assertEquals(MistakeSort.MARKS, MistakeSort.parse("MARKS"))
    }

    @Test fun labelsReadNaturally() {
        assertEquals("1 question", countLabel(1, "question"))
        assertEquals("0 questions", countLabel(0, "question"))
        assertEquals("2 Again · 1 Good", ratingTally(listOf("again", "good", "again")))
        assertEquals("", ratingTally(emptyList()))
        fun interval(days: Double) = intervalLabel(MistakeSchedule(ReviewState.REVIEW, isoTime(now), days, 2.5, 1, 0, false))
        assertEquals("10 min", interval(10.0 / 1440))
        assertEquals("4 h", interval(4.0 / 24))
        assertEquals("5 days", interval(5.0))
        assertEquals("10 minutes", retryLabel(1f / 6))
        assertEquals("1 hour", retryLabel(1f))
        assertEquals("24 hours", retryLabel(24f))
        assertEquals("3 days", retryLabel(72f))
        assertEquals("1 Jan 2026", localDateLabel("2026-01-01T10:00:00.000Z", ZoneOffset.UTC))
    }

    @Test fun reviewedTodayCountsDistinctCards() {
        val zone = ZoneOffset.UTC
        val twice = card("twice", reviews = listOf(now - 3_600_000, now - 1_800_000))
        val once = card("once", reviews = listOf(now - 600_000))
        val cards = listOf(twice, once)
        val stats = MistakeToday.stats(cards, cards.associate { it.id to MistakeScheduler.getMistakeSchedule(it) }, now, zone)
        assertEquals(2, stats.reviewedToday)
        assertEquals(1, stats.streak)
    }

    @Test fun forecastCountsExactlyItsFutureCardIdsByLocalDateAndDueTime() {
        val zone = ZoneId.of("America/Los_Angeles")
        val today = LocalDate.of(2026, 3, 7)
        fun atMidnight(offset: Long) = today.plusDays(offset).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = Instant.parse("2026-03-08T07:30:00Z").toEpochMilli() // 23:30 on March 7 locally
        val tonight = card("tonight", due = now + 60_000)
        val beforeMidnight = card("before-midnight", due = atMidnight(1) - 1)
        val midnight = card("midnight", due = atMidnight(1))
        val tomorrow = card("tomorrow", due = atMidnight(1) + 60_000)
        val daysTwoThroughSix = (2L..6L).map { card("day-$it", due = atMidnight(it)) }
        val cards = listOf(beforeMidnight, tomorrow, tonight, midnight) + daysTwoThroughSix + listOf(
            card("due-now", due = now),
            card("already-due", due = now - 1),
            card("suspended", due = now + 1).copy(suspended = true),
            card("missing-schedule", due = now + 1),
            card("invalid-schedule", due = now + 1),
            card("day-7", due = atMidnight(7)),
        )
        val schedules = cards.filterNot { it.id == "missing-schedule" }.associate { card ->
            val schedule = MistakeScheduler.getMistakeSchedule(card)
            card.id to if (card.id == "invalid-schedule") schedule.copy(dueAt = "invalid") else schedule
        }

        val stats = MistakeToday.stats(cards, schedules, now, zone)
        val forecast = listOf(stats.laterToday) + stats.week
        assertEquals((0L..6L).map(today::plusDays), forecast.map { it.date })
        assertEquals(
            listOf(listOf("tonight", "before-midnight"), listOf("midnight", "tomorrow")) +
                daysTwoThroughSix.map { listOf(it.id) },
            forecast.map { it.cardIds },
        )
        assertEquals(listOf(2, 2, 1, 1, 1, 1, 1), forecast.map { it.count })
        assertEquals(schedules.getValue(tonight.id).dueAt, stats.nextDueAt)

        val afterMidnight = MistakeToday.stats(cards, schedules, atMidnight(1), zone)
        assertEquals(today.plusDays(1), afterMidnight.laterToday.date)
        assertEquals(listOf("tomorrow"), afterMidnight.laterToday.cardIds)
        assertEquals(1, afterMidnight.laterToday.count)
    }

    @Test fun emptyForecastDaysDoNotHideTheNextDueCardBeyondTheWeek() {
        val future = card("outside", due = now + 7 * day)
        val schedule = MistakeScheduler.getMistakeSchedule(future)
        val stats = MistakeToday.stats(listOf(future), mapOf(future.id to schedule), now, ZoneOffset.UTC)

        assertEquals(6, stats.week.size)
        assertTrue((listOf(stats.laterToday) + stats.week).all { it.count == 0 && it.cardIds.isEmpty() })
        assertEquals(schedule.dueAt, stats.nextDueAt)
    }
}
