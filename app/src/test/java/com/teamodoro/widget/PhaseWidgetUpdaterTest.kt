package com.teamodoro.widget

import com.teamodoro.domain.CalculateTimerUseCase
import com.teamodoro.domain.TimerPhase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class PhaseWidgetUpdaterTest {
    private val updater = PhaseWidgetUpdater(CalculateTimerUseCase())
    private val renders = mutableListOf<Render>()
    private val alarms = mutableListOf<Long?>()

    @Test
    fun `focus break focus show and schedule the same transition`() {
        assertUpdate("10:24:59", TimerPhase.WORK, "10:25:00")
        assertUpdate("10:25:00", TimerPhase.BREAK, "10:30:00")
        assertUpdate("10:30:00", TimerPhase.WORK, "10:55:00")
    }

    @Test
    fun `late delivery and a backward clock change recalculate from the delivery time`() {
        assertUpdate("10:24:59", TimerPhase.WORK, "10:25:00")
        assertUpdate("11:02:00", TimerPhase.WORK, "11:25:00")
        assertUpdate("10:27:00", TimerPhase.BREAK, "10:30:00")
    }

    @Test
    fun `remaining instances share one alarm and stale deliveries after removal cancel it`() {
        assertUpdate("10:00:00", TimerPhase.WORK, "10:25:00", 8, 9)
        assertUpdate("10:25:00", TimerPhase.BREAK, "10:30:00", 9)

        refresh("10:26:00", intArrayOf())
        assertEquals(emptyList<Render>(), renders)
        assertEquals(listOf<Long?>(null), alarms)

        refresh("10:30:00", intArrayOf())
        assertEquals(emptyList<Render>(), renders)
        assertEquals(listOf<Long?>(null), alarms)
    }

    private fun assertUpdate(now: String, phase: TimerPhase, end: String, vararg ids: Int = intArrayOf(1)) {
        refresh(now, ids)
        assertEquals(listOf(Render(ids.toList(), phase, utc(end))), renders)
        assertEquals(listOf(utc(end)), alarms)
    }

    private fun refresh(now: String, ids: IntArray) {
        renders.clear()
        alarms.clear()
        updater.refresh(
            ids, utc(now),
            render = { activeIds, phase, end -> renders.add(Render(activeIds.toList(), phase, end)) },
            setNextAlarm = { alarms.add(it) },
        )
    }

    private fun utc(time: String) = Instant.parse("2026-01-01T${time}Z").toEpochMilli()
    private data class Render(val ids: List<Int>, val phase: TimerPhase, val endsAt: Long)
}
