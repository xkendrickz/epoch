package com.example.uptime.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val card: Color,
    val divider: Color,
    val accent: Color,
    val accentDim: Color,
    val accentGlow: Color,
    val accentText: Color,
    val pauseText: Color,
    val danger: Color,
    val dangerDim: Color,
    val restart: Color,
    val restartDim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textHint: Color
)

val DarkColors = AppColors(
    isDark = true,
    background = Color(0xFF060B16),
    surface = Color(0xFF0E1728),
    surfaceElevated = Color(0xFF18253D),
    card = Color(0xFF111D34),
    divider = Color(0xFF1A273D),
    accent = Color(0xFF4EEFC8),
    accentDim = Color(0xFF0C3D30),
    accentGlow = Color(0xFF1A5C48),
    accentText = Color(0xFF4EEFC8),
    pauseText = Color(0xFFFCD34D),
    danger = Color(0xFFF87171),
    dangerDim = Color(0xFF3D1010),
    restart = Color(0xFFB4ACF5),
    restartDim = Color(0xFF211E42),
    textPrimary = Color(0xFFEDF2FF),
    textSecondary = Color(0xFF8499BC),
    textHint = Color(0xFF788DB2)
)

val LightColors = AppColors(
    isDark = false,
    background = Color(0xFFF0F4FF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE8EEF8),
    card = Color(0xFFFFFFFF),
    divider = Color(0xFFDDE3F0),
    accent = Color(0xFF00A878),
    accentDim = Color(0xFFC8EDE5),
    accentGlow = Color(0xFFA8DDD4),
    accentText = Color(0xFF00704F),
    pauseText = Color(0xFF945104),
    danger = Color(0xFFDC2626),
    dangerDim = Color(0xFFFEE2E2),
    restart = Color(0xFF4E45C9),
    restartDim = Color(0xFFE3E1FA),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textHint = Color(0xFF59698A)
)
