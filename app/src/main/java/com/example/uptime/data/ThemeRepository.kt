package com.example.uptime.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The light or dark choice. Dark until the user picks light. */
class ThemeRepository(private val prefs: SharedPreferences) {

    private val _isDark = MutableStateFlow(prefs.getInt(KEY_THEME, DARK) != LIGHT)
    val isDark: StateFlow<Boolean> = _isDark.asStateFlow()

    fun toggle() {
        val dark = !_isDark.value
        prefs.edit { putInt(KEY_THEME, if (dark) DARK else LIGHT) }
        _isDark.value = dark
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val LIGHT = 1
        const val DARK = 2
    }
}
