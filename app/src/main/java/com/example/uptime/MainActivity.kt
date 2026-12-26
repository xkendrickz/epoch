package com.example.uptime

import android.app.UiModeManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.uptime.ui.AppNavigation
import com.example.uptime.ui.TimerViewModel
import com.example.uptime.ui.theme.AppTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TimerViewModel by viewModels {
        val app = application as App
        viewModelFactory { initializer { TimerViewModel(app.timerRepository, app.themeRepository) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemTheme(viewModel.isDark.value)

        setContent {
            val isDark by viewModel.isDark.collectAsStateWithLifecycle()
            LaunchedEffect(isDark) { applySystemTheme(isDark) }
            AppTheme(isDark) { AppNavigation(viewModel) }
        }
    }

    /** Matches the status bar icons, and the screen Android shows while the app opens, to the theme. */
    private fun applySystemTheme(isDark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(UiModeManager::class.java).setApplicationNightMode(
                if (isDark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
            )
        }
    }
}
