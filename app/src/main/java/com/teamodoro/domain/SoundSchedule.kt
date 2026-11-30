package com.teamodoro.domain

import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.EnumSet

data class SoundSchedule(
    val enabled: Boolean = false,
    val days: Set<DayOfWeek> = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
    val start: LocalTime = LocalTime.of(9, 0),
    val end: LocalTime = LocalTime.of(17, 0),
) {
    fun allowsSound(clock: Clock = Clock.systemDefaultZone()): Boolean {
        if (!enabled) return true
        val now = LocalDateTime.now(clock)
        val day = now.dayOfWeek
        val time = now.toLocalTime()
        return if (end < start) {
            // The early-morning part belongs to the day the window started.
            (day in days && time >= start) || (day.minus(1) in days && time < end)
        } else {
            day in days && time >= start && time < end
        }
    }
}
