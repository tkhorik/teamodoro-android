package com.teamodoro.service

import android.app.NotificationManager
import android.media.AudioManager
import com.teamodoro.data.SoundEvent
import com.teamodoro.domain.CalculateTimerUseCase
import com.teamodoro.domain.SoundSchedule
import com.teamodoro.domain.TimerPhase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ScheduledSoundsTest {
    // At 09:00 Monday in Auckland it's still Sunday in UTC.
    private val zone = ZoneId.of("Pacific/Auckland")
    private val weekdays = SoundSchedule(enabled = true)

    private fun clock(local: String): Clock =
        Clock.fixed(LocalDateTime.parse(local).atZone(zone).toInstant(), zone)

    private fun transitionAllowed(schedule: SoundSchedule, clock: Clock) =
        TransitionSoundPolicy.isPlaybackAllowed(
            true, NotificationManager.IMPORTANCE_HIGH, NotificationManager.INTERRUPTION_FILTER_ALL,
            AudioManager.RINGER_MODE_NORMAL, schedule, clock,
        )

    private fun tickAllowed(schedule: SoundSchedule, clock: Clock, phase: TimerPhase = TimerPhase.WORK) =
        TickSoundPolicy.shouldTick(
            true, true, phase, NotificationManager.INTERRUPTION_FILTER_ALL,
            AudioManager.RINGER_MODE_NORMAL, schedule, clock,
        )

    private fun checkBoth(schedule: SoundSchedule, local: String, expected: Boolean) {
        assertEquals("transition at $local", expected, transitionAllowed(schedule, clock(local)))
        assertEquals("tick at $local", expected, tickAllowed(schedule, clock(local)))
    }

    @Test
    fun `both policies use local weekdays and the same half-open boundaries`() {
        checkBoth(weekdays, "2026-11-23T08:59:59", false)
        checkBoth(weekdays, "2026-11-23T09:00", true)
        checkBoth(weekdays, "2026-11-23T16:59:59", true)
        checkBoth(weekdays, "2026-11-23T17:00", false)
        checkBoth(weekdays, "2026-11-28T12:00", false)
        checkBoth(weekdays.copy(enabled = false), "2026-11-28T12:00", true)
    }

    @Test
    fun `overnight hours belong to the start day and empty windows silence both cues`() {
        val friday = SoundSchedule(true, setOf(DayOfWeek.FRIDAY), LocalTime.of(22, 0), LocalTime.of(6, 0))
        checkBoth(friday, "2026-11-27T22:00", true)
        checkBoth(friday, "2026-11-28T05:59", true)
        checkBoth(friday, "2026-11-27T05:59", false)
        checkBoth(friday, "2026-11-28T06:00", false)
        checkBoth(weekdays.copy(days = emptySet()), "2026-11-23T12:00", false)
        checkBoth(weekdays.copy(end = weekdays.start), "2026-11-23T09:00", false)
    }

    @Test
    fun `alarm and ticker consume muted boundaries without replay after an edit`() {
        var now = clock("2026-11-23T08:29:59.900")
        var schedule = weekdays
        val notifications = mutableListOf<TimerPhase>()
        val sounds = mutableListOf<SoundEvent>()
        val timer = CalculateTimerUseCase()
        val alerts = TransitionAlerts(0, notifications::add) { event ->
            if (transitionAllowed(schedule, now)) sounds += event
        }

        // The alarm sees focus ahead of the actual clock; the decision uses playback time.
        val phase = timer.calculate(now.millis() + 250).phase
        assertEquals(TimerPhase.WORK, phase)
        assertEquals(true, alerts.postIfNew(1, phase))
        assertEquals(listOf(TimerPhase.WORK), notifications)
        assertEquals(emptyList<SoundEvent>(), sounds)
        now = clock("2026-11-23T08:30:01")
        assertEquals(false, tickAllowed(schedule, now))

        schedule = schedule.copy(start = LocalTime.of(8, 0))
        now = clock("2026-11-23T08:30:02")
        assertEquals(false, alerts.postIfNew(1, timer.calculate(now.millis()).phase))
        assertEquals(emptyList<SoundEvent>(), sounds)
        assertEquals(true, tickAllowed(schedule, now))

        now = clock("2026-11-23T08:55")
        val next = timer.calculate(now.millis()).phase
        assertEquals(true, alerts.postIfNew(2, next))
        assertEquals(false, alerts.postIfNew(2, next))
        assertEquals(false, tickAllowed(schedule, now, next))
        now = clock("2026-11-23T09:00")
        assertEquals(true, alerts.postIfNew(3, timer.calculate(now.millis()).phase))
        assertEquals(listOf(TimerPhase.WORK, TimerPhase.BREAK, TimerPhase.WORK), notifications)
        assertEquals(listOf(SoundEvent.FOCUS_END, SoundEvent.FOCUS_START), sounds)
    }
}
