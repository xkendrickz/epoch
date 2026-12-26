package com.example.uptime.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.uptime.R

private val LocalAppColors = staticCompositionLocalOf { LightColors }

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold)
)

private val BarlowSemiCondensed = FontFamily(
    Font(R.font.barlow_semi_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold)
)

/** The styles the screens use. Each screen only changes the color. */
object AppType {
    private val display = TextStyle(fontFamily = BarlowSemiCondensed, fontWeight = FontWeight.SemiBold)

    val action = display.copy(fontSize = 60.sp, lineHeight = 64.sp)
    val headline = display.copy(fontSize = 40.sp, lineHeight = 42.sp)
    val title = display.copy(fontSize = 32.sp, lineHeight = 36.sp)
    val panelTitle = display.copy(fontSize = 28.sp, lineHeight = 32.sp)
    val dial = display.copy(fontWeight = FontWeight.Medium)
    val dialBig = display

    val body = TextStyle(fontFamily = Barlow, fontSize = 16.sp, lineHeight = 22.sp)
    val bodyStrong = body.copy(fontWeight = FontWeight.SemiBold)
    val lead = body.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    val section = body.copy(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
    val chart = body.copy(fontSize = 14.sp, lineHeight = 18.sp)
}

/** The Material pickers and dialogs in the app's typeface. */
private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = BarlowSemiCondensed),
        displayMedium = displayMedium.copy(fontFamily = BarlowSemiCondensed),
        headlineLarge = headlineLarge.copy(fontFamily = BarlowSemiCondensed),
        titleLarge = titleLarge.copy(fontFamily = Barlow),
        titleMedium = titleMedium.copy(fontFamily = Barlow),
        titleSmall = titleSmall.copy(fontFamily = Barlow),
        bodyLarge = bodyLarge.copy(fontFamily = Barlow),
        bodyMedium = bodyMedium.copy(fontFamily = Barlow),
        labelLarge = labelLarge.copy(fontFamily = Barlow),
        labelMedium = labelMedium.copy(fontFamily = Barlow)
    )
}

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

@Composable
fun AppTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (isDark) DarkColors else LightColors
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = colors.main,
        onPrimary = colors.onMain,
        primaryContainer = colors.main,
        onPrimaryContainer = colors.onMain,
        background = colors.background,
        onBackground = colors.ink,
        surface = colors.background,
        onSurface = colors.ink,
        onSurfaceVariant = colors.inkSoft,
        surfaceContainerHigh = colors.background,
        surfaceContainerHighest = colors.soft,
        outline = colors.line,
        outlineVariant = colors.line,
        inverseSurface = colors.ink,
        inverseOnSurface = colors.background,
        inversePrimary = colors.background
    )
    MaterialTheme(scheme, typography = AppTypography) {
        CompositionLocalProvider(
            LocalAppColors provides colors,
            LocalContentColor provides colors.ink,
            LocalTextStyle provides AppType.body,
            content = content
        )
    }
}
