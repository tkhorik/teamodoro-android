package com.teamodoro.data

import android.content.Context
import android.content.SharedPreferences
import com.teamodoro.domain.SoundSchedule
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** Both sound choices at one moment. */
data class SoundChoices(
    val focusStart: TransitionSound,
    val focusEnd: TransitionSound,
) {
    operator fun get(event: SoundEvent): TransitionSound = when (event) {
        SoundEvent.FOCUS_START -> focusStart
        SoundEvent.FOCUS_END -> focusEnd
    }
}

/**
 * The sound the user picked for each phase boundary, and whether the quiet tick
 * plays every second during focus (off by default).
 *
 * SharedPreferences, like [TimerPreferences]: the service reads these
 * synchronously while posting a notification or on each tick, which DataStore
 * can't do.
 */
@Singleton
class SoundPreferences internal constructor(
    private val prefs: SharedPreferences,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun get(event: SoundEvent): TransitionSound =
        TransitionSoundRules.decode(prefs.getString(keyFor(event), null))

    fun set(event: SoundEvent, sound: TransitionSound) {
        prefs.edit().putString(keyFor(event), TransitionSoundRules.encode(sound)).apply()
    }

    /** Emits the current choices immediately, then on every change. */
    val choicesFlow: Flow<SoundChoices> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_FOCUS_START || key == KEY_FOCUS_END) trySend(currentChoices())
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(currentChoices())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /** Whether the focus tick is on. Read fresh each second by the service. */
    fun isFocusTickEnabled(): Boolean = prefs.getBoolean(KEY_FOCUS_TICK, false)

    fun setFocusTickEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FOCUS_TICK, enabled).apply()
    }

    /** Emits the current focus-tick setting immediately, then on every change. */
    val focusTickEnabledFlow: Flow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_FOCUS_TICK) trySend(isFocusTickEnabled())
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(isFocusTickEnabled())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun getSchedule(): SoundSchedule {
        // One snapshot, including when a settings edit changes multiple values.
        val stored = prefs.all
        val days = stored[KEY_DAYS] as? Set<*>
        return SoundSchedule(
            enabled = stored[KEY_ENABLED] == true,
            days = days?.let { DayOfWeek.values().filterTo(mutableSetOf()) { day -> day.name in it } }
                ?: DEFAULT_SCHEDULE.days,
            start = storedTime(stored[KEY_START], DEFAULT_SCHEDULE.start),
            end = storedTime(stored[KEY_END], DEFAULT_SCHEDULE.end),
        )
    }

    fun setSchedule(schedule: SoundSchedule) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, schedule.enabled)
            .putStringSet(KEY_DAYS, schedule.days.mapTo(mutableSetOf()) { it.name })
            .putInt(KEY_START, schedule.start.toSecondOfDay() / 60)
            .putInt(KEY_END, schedule.end.toSecondOfDay() / 60)
            .apply()
    }

    val scheduleFlow: Flow<SoundSchedule> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in SCHEDULE_KEYS) trySend(getSchedule())
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(getSchedule())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun storedTime(value: Any?, fallback: LocalTime): LocalTime {
        val minute = value as? Int ?: return fallback
        return if (minute in 0 until 24 * 60) LocalTime.of(minute / 60, minute % 60) else fallback
    }

    private fun currentChoices() = SoundChoices(
        focusStart = get(SoundEvent.FOCUS_START),
        focusEnd = get(SoundEvent.FOCUS_END),
    )

    private fun keyFor(event: SoundEvent): String = when (event) {
        SoundEvent.FOCUS_START -> KEY_FOCUS_START
        SoundEvent.FOCUS_END -> KEY_FOCUS_END
    }

    private companion object {
        val DEFAULT_SCHEDULE = SoundSchedule()
        const val KEY_ENABLED = "schedule_enabled"
        const val KEY_DAYS = "schedule_days"
        const val KEY_START = "schedule_start_minute"
        const val KEY_END = "schedule_end_minute"
        val SCHEDULE_KEYS = setOf(KEY_ENABLED, KEY_DAYS, KEY_START, KEY_END)
        const val PREFS_NAME = "teamodoro_sound_prefs"
        const val KEY_FOCUS_START = "focus_start_sound"
        const val KEY_FOCUS_END = "focus_end_sound"
        const val KEY_FOCUS_TICK = "focus_tick_enabled"
    }
}
