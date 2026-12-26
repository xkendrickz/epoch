package com.example.uptime

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("uptime_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val KEY_EVENTS        = "events"
        private const val KEY_EVENTS_UNREADABLE = "events_unreadable_backup"
        private const val KEY_PAUSED_AT     = "paused_at"
        private const val KEY_TOTAL_PAUSED  = "total_paused_ms"
    }

    fun saveEvents(events: List<TimerEvent>) =
        prefs.edit().putString(KEY_EVENTS, gson.toJson(events)).apply()

    fun loadEvents(): MutableList<TimerEvent> {
        val json = prefs.getString(KEY_EVENTS, null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<TimerEvent>>() {}.type
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (e: Exception) {
            // Don't let the next save silently overwrite data we failed to read.
            // Keep the raw string around so it's at least recoverable later.
            prefs.edit().putString(KEY_EVENTS_UNREADABLE, json).apply()
            mutableListOf()
        }
    }

    fun savePauseState(pausedAt: Long, totalPausedMs: Long) {
        prefs.edit()
            .putLong(KEY_PAUSED_AT, pausedAt)
            .putLong(KEY_TOTAL_PAUSED, totalPausedMs)
            .apply()
    }

    fun clearPauseState() {
        prefs.edit()
            .putLong(KEY_PAUSED_AT, 0L)
            .apply()
    }

    fun loadPausedAt(): Long    = prefs.getLong(KEY_PAUSED_AT, 0L)
    fun loadTotalPausedMs(): Long = prefs.getLong(KEY_TOTAL_PAUSED, 0L)

    fun saveTotalPausedMs(ms: Long) = prefs.edit().putLong(KEY_TOTAL_PAUSED, ms).apply()
}
