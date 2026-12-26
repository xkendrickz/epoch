package com.example.uptime.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The widgets use the same colors, from res/values/colors.xml and res/values-night/colors.xml. */
@Immutable
data class AppColors(
    val background: Color,
    val ink: Color,
    val inkSoft: Color,
    val line: Color,
    /** Quiet buttons and panels. */
    val soft: Color,
    /** The Restart button and the running arc. */
    val main: Color,
    val onMain: Color,
    /** Only for now: the hand on the dial and the current run. */
    val hand: Color,
    val ring: Color,
    /** Past data in charts, and the ring once a full day has passed. */
    val dim: Color
)

val LightColors = AppColors(
    background = Color(0xFFFFFFFF),
    ink = Color(0xFF0A2036),
    inkSoft = Color(0xFF4F6579),
    line = Color(0xFFCBD7E1),
    soft = Color(0xFFE6EFF6),
    main = Color(0xFF0A5AA6),
    onMain = Color(0xFFFFFFFF),
    hand = Color(0xFFD93A1B),
    ring = Color(0xFFD3E2EF),
    dim = Color(0xFF8FB4D6)
)

val DarkColors = AppColors(
    background = Color(0xFF07192B),
    ink = Color(0xFFEAF3FA),
    inkSoft = Color(0xFF9DB3C6),
    line = Color(0xFF27435D),
    soft = Color(0xFF12304A),
    main = Color(0xFF8CC7F5),
    onMain = Color(0xFF07192B),
    hand = Color(0xFFFF7A55),
    ring = Color(0xFF1B3F5E),
    dim = Color(0xFF3F7099)
)
