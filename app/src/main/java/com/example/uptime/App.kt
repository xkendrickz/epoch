package com.example.uptime

import android.app.Application
import com.example.uptime.data.ThemeRepository
import com.example.uptime.data.TimerRepository

/** Holds the objects that live as long as the process. */
class App : Application() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }

    val timerRepository by lazy { TimerRepository(prefs) }
    val themeRepository by lazy { ThemeRepository(prefs) }

    private companion object {
        /** Holds the saved history. Renaming it would lose that history. */
        const val PREFS_NAME = "uptime_prefs"
    }
}
