package com.teamodoro.widget

import com.teamodoro.domain.CalculateTimerUseCase
import com.teamodoro.domain.TimerPhase
import javax.inject.Inject

class PhaseWidgetUpdater @Inject constructor(private val timer: CalculateTimerUseCase) {
    fun refresh(
        widgetIds: IntArray,
        nowMillis: Long,
        render: (IntArray, TimerPhase, Long) -> Unit,
        setNextAlarm: (Long?) -> Unit,
    ) {
        if (widgetIds.isEmpty()) {
            setNextAlarm(null)
            return
        }

        val state = timer.calculate(nowMillis)
        val endsAt = nowMillis + state.remainingMillis
        render(widgetIds, state.phase, endsAt)
        setNextAlarm(endsAt)
    }
}
