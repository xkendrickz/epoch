package com.example.uptime.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The optional target length for a run, in days. 0 means no target. */
class TargetRepository(private val prefs: SharedPreferences, private val onChange: () -> Unit = {}) {

    private val _days = MutableStateFlow(prefs.getInt(KEY_TARGET, 0))
    val days: StateFlow<Int> = _days.asStateFlow()

    fun set(days: Int) {
        if (days == _days.value) return
        prefs.edit { putInt(KEY_TARGET, days) }
        _days.value = days
        onChange()
    }

    private companion object {
        const val KEY_TARGET = "target_days"
    }
}
