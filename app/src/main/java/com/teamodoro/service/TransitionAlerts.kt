package com.teamodoro.service

import com.teamodoro.data.SoundEvent
import com.teamodoro.domain.TimerPhase

/** Both the ticker and the alarm can observe the same phase change. */
internal class TransitionAlerts(
    private var lastId: Long,
    private val notify: (TimerPhase) -> Unit,
    private val play: (SoundEvent) -> Unit,
) {
    fun postIfNew(id: Long, phase: TimerPhase): Boolean {
        if (id == lastId) return false
        // Consume the boundary independently of whether the player produces audio.
        lastId = id
        notify(phase)
        play(SoundEvent.forPhase(phase))
        return true
    }
}
