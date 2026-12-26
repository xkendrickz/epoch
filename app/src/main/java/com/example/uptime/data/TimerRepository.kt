package com.example.uptime.data

import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.uptime.domain.LastRestart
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
 * The preference keys and the JSON layout match what every earlier version saved. [onChange] runs
 * after every saved change, so that widgets can keep up while the app is closed.
 */
class TimerRepository(private val prefs: SharedPreferences, private val onChange: () -> Unit = {}) {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val _state = MutableStateFlow(load())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    /** The latest restart while it can still be undone or moved earlier. */
    private val _lastRestart = MutableStateFlow(loadLastRestart())
    val lastRestart: StateFlow<LastRestart?> = _lastRestart.asStateFlow()

    /** Applies a change and saves it. Returns the new state. */
    @Synchronized
    fun update(change: (TimerState) -> TimerState): TimerState {
        val after = change(_state.value)
        val last = _lastRestart.value?.takeIf { it.eventId == after.events.lastOrNull()?.id }
        set(after, last)
        return after
    }

    /** Begins the next run, or the first one. A second press within a second is a double tap. */
    @Synchronized
    fun restart(now: Long) {
        val before = _state.value
        val pressedAt = _lastRestart.value?.pressedAt
        if (pressedAt != null && now - pressedAt in 0 until DOUBLE_TAP_MS) return
        val after = before.restart(now)
        val last = before.events.lastOrNull()?.let {
            LastRestart(after.events.last().id, it.id, now, before.totalPausedMs, before.pausedAt)
        }
        set(after, last)
    }

    @Synchronized
    fun undoRestart() {
        val last = _lastRestart.value ?: return
        set(_state.value.undo(last), null)
    }

    /** Moves the latest restart back to when it really happened. False if that time can't be used. */
    @Synchronized
    fun moveLastRestart(timestamp: Long): Boolean {
        val last = _lastRestart.value ?: return false
        val current = _state.value
        val before = current.undo(last)
        if (timestamp > last.pressedAt || timestamp <= (before.events.lastOrNull()?.timestamp ?: return false)) return false
        val redone = before.restart(timestamp)
        set(
            current.copy(events = redone.events.dropLast(1) + redone.events.last().copy(id = last.eventId)),
            last
        )
        return true
    }

    private fun set(state: TimerState, last: LastRestart?) {
        if (state == _state.value && last == _lastRestart.value) return
        save(state, last)
        _state.value = state
        _lastRestart.value = last
        onChange()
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

    private fun loadLastRestart(): LastRestart? {
        val saved = prefs.getString(KEY_LAST_RESTART, null) ?: return null
        return try {
            json.decodeFromString<LastRestart>(saved)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** One edit for all keys, so entries and pause state can't end up out of step. */
    private fun save(state: TimerState, last: LastRestart?) = prefs.edit {
        putString(KEY_EVENTS, json.encodeToString(state.events))
        putLong(KEY_TOTAL_PAUSED, state.totalPausedMs)
        putLong(KEY_PAUSED_AT, state.pausedAt ?: NOT_PAUSED)
        if (last != null) putString(KEY_LAST_RESTART, json.encodeToString(last)) else remove(KEY_LAST_RESTART)
    }

    private companion object {
        const val KEY_EVENTS = "events"
        const val KEY_EVENTS_UNREADABLE = "events_unreadable_backup"
        const val KEY_PAUSED_AT = "paused_at"
        const val KEY_TOTAL_PAUSED = "total_paused_ms"
        const val KEY_LAST_RESTART = "last_restart"
        const val NOT_PAUSED = 0L
        const val DOUBLE_TAP_MS = 1_000L
    }
}
