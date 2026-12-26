package com.example.uptime.data

import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.uptime.domain.TimerEvent
import com.example.uptime.domain.TimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * The one owner of the timer and its history. Everything that shows or changes the timer goes
 * through here, so a change made in one place shows up everywhere.
 *
 * The preference keys and the JSON layout match what every earlier version saved.
 */
class TimerRepository(private val prefs: SharedPreferences) {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val _state = MutableStateFlow(load())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    /** Applies a change and saves it. Returns the new state. */
    @Synchronized
    fun update(change: (TimerState) -> TimerState): TimerState {
        val before = _state.value
        val after = change(before)
        if (after != before) {
            save(after)
            _state.value = after
        }
        return after
    }

    private fun load(): TimerState {
        val events = loadEvents().sortedBy { it.timestamp }
        if (events.isEmpty()) return TimerState(emptyList())
        return TimerState(
            events = events,
            totalPausedMs = prefs.getLong(KEY_TOTAL_PAUSED, 0L),
            pausedAt = prefs.getLong(KEY_PAUSED_AT, NOT_PAUSED).takeIf { it != NOT_PAUSED }
        )
    }

    private fun loadEvents(): List<TimerEvent> {
        val saved = prefs.getString(KEY_EVENTS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<TimerEvent>>(saved)
        } catch (_: IllegalArgumentException) {
            // Keep the text we couldn't read, so the next save doesn't destroy it
            prefs.edit { putString(KEY_EVENTS_UNREADABLE, saved) }
            emptyList()
        }
    }

    /** One edit for all keys, so entries and pause state can't end up out of step. */
    private fun save(state: TimerState) = prefs.edit {
        putString(KEY_EVENTS, json.encodeToString(state.events))
        putLong(KEY_TOTAL_PAUSED, state.totalPausedMs)
        putLong(KEY_PAUSED_AT, state.pausedAt ?: NOT_PAUSED)
    }

    private companion object {
        const val KEY_EVENTS = "events"
        const val KEY_EVENTS_UNREADABLE = "events_unreadable_backup"
        const val KEY_PAUSED_AT = "paused_at"
        const val KEY_TOTAL_PAUSED = "total_paused_ms"
        const val NOT_PAUSED = 0L
    }
}
