package com.example.uptime

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.uptime.ui.AppNavigation
import com.example.uptime.ui.TimerViewModel
import com.example.uptime.ui.theme.AppTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TimerViewModel by viewModels {
        val app = application as App
        viewModelFactory { initializer { TimerViewModel(app.timerRepository, app.targetRepository) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyBars()
        setContent {
            // The phone can change between light and dark while the app is open
            LaunchedEffect(isSystemInDarkTheme()) { applyBars() }
            AppTheme { AppNavigation(viewModel) }
        }
    }

    /** The home screen may be next, so its widgets should be right. */
    override fun onStop() {
        super.onStop()
        (application as App).outsideApp.refresh()
    }

    private fun applyBars() {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
