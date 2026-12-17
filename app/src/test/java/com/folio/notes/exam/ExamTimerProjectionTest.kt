package com.folio.notes.exam

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExamTimerProjectionTest {
    private val zone = ZoneId.of("Australia/Melbourne")
    private val preset = ExamTimerPreset("Custom", writingSeconds = 600, readingSeconds = 120)
    private val start = Instant.parse("2026-06-01T02:00:30Z")

    private fun clock(at: Instant) = Clock.fixed(at, zone)

    @Test fun finishIncludesBothPhasesAndTheirAdjustments() {
        val reading = ExamTimerState().start(preset, clock(start).millis())
        val duringReading = clock(start.plusSeconds(30))
        assertEquals(start.plusSeconds(720), reading.tick(duringReading.millis()).projectedFinish(duringReading)?.finishAt)

        val extended = reading.adjust(300, duringReading.millis())
        assertEquals(start.plusSeconds(1020), extended.projectedFinish(duringReading)?.finishAt)

        val duringWriting = clock(start.plusSeconds(450))
        val shorter = extended.adjust(-60, duringWriting.millis())
        assertEquals(ExamTimerPhase.WRITING, shorter.phase)
        assertEquals(start.plusSeconds(960), shorter.projectedFinish(duringWriting)?.finishAt)
    }

    @Test fun projectionIsHiddenUntilResumeAndIncludesEveryPause() {
        val reading = ExamTimerState().start(preset, clock(start).millis())
        val paused = reading.pause(clock(start.plusSeconds(20)).millis())
        val firstResume = clock(start.plusSeconds(85))
        assertNull(paused.projectedFinish(firstResume))
        val resumed = paused.unpause(firstResume.millis())
        assertEquals(start.plusSeconds(785), resumed.projectedFinish(firstResume)?.finishAt)

        val pausedAgain = resumed.pause(clock(start.plusSeconds(100)).millis(), auto = true)
        val secondResume = clock(start.plusSeconds(175))
        assertNull(pausedAgain.projectedFinish(secondResume))
        assertEquals(start.plusSeconds(860), pausedAgain.unpause(secondResume.millis()).projectedFinish(secondResume)?.finishAt)
    }

    @Test fun idleAndDoneHaveNoProjection() {
        assertNull(ExamTimerState().projectedFinish(clock(start)))
        val finish = clock(start.plusSeconds(720))
        val done = ExamTimerState().start(preset, clock(start).millis()).tick(finish.millis())
        assertEquals(ExamTimerPhase.DONE, done.phase)
        assertNull(done.projectedFinish(finish))
    }

    @Test fun wallClockCorrectionMovesTheProjectionWithoutAffectingTheCountdown() {
        val timer = ExamTimerState().start(preset, start.toEpochMilli())
        val timerNow = start.plusSeconds(30)
        val running = timer.tick(timerNow.toEpochMilli())
        val correctedNow = clock(timerNow.plusSeconds(300))

        assertEquals(90, running.remaining)
        assertEquals(start.plusSeconds(720), running.projectedFinish(clock(timerNow))?.finishAt)
        assertEquals(start.plusSeconds(1020), running.projectedFinish(correctedNow)?.finishAt)

        val newTimer = ExamTimerState().start(preset, timerNow.toEpochMilli())
        assertEquals(correctedNow.instant().plusSeconds(720), newTimer.projectedFinish(correctedNow)?.finishAt)
    }

    @Test fun finishCrossesLocalMidnightEvenThoughUtcDateDoesNotChange() {
        val beforeMidnight = clock(Instant.parse("2026-06-01T13:55:00Z"))
        val timer = ExamTimerState().start(preset, beforeMidnight.millis())
        val finish = Instant.parse("2026-06-01T14:07:00Z")
        assertEquals(ExamTimerProjection(finish, 1), timer.projectedFinish(beforeMidnight))

        val afterMidnight = clock(Instant.parse("2026-06-01T14:01:00Z"))
        assertEquals(ExamTimerProjection(finish, 0), timer.tick(afterMidnight.millis()).projectedFinish(afterMidnight))
    }
}
