package com.example.uptime

import android.app.Application
import android.app.UiModeManager
import android.os.Build
import androidx.core.content.edit
import com.example.uptime.data.TargetRepository
import com.example.uptime.data.TimerRepository
import com.example.uptime.system.OutsideApp

/** Holds the objects that live as long as the process. */
class App : Application() {

    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }

    val timerRepository: TimerRepository by lazy { TimerRepository(prefs) { outsideApp.refresh() } }
    val targetRepository: TargetRepository by lazy { TargetRepository(prefs) { outsideApp.refresh() } }

    /** Widgets, the Quick Settings tile and the target notification. */
    val outsideApp: OutsideApp by lazy { OutsideApp(this, timerRepository, targetRepository) }

    override fun onCreate() {
        super.onCreate()
        followPhoneTheme()
    }

    /** Version 2.0 had its own light and dark switch, and Android remembers that choice until told otherwise. */
    private fun followPhoneTheme() {
        if (!prefs.contains(KEY_OLD_THEME)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(UiModeManager::class.java).setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO)
        }
        prefs.edit { remove(KEY_OLD_THEME) }
    }

    private companion object {
        /** Holds the saved history. Renaming it would lose that history. */
        const val PREFS_NAME = "uptime_prefs"
        const val KEY_OLD_THEME = "theme_mode"
    }
}
