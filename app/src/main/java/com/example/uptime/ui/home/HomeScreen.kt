package com.example.uptime.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.R
import com.example.uptime.domain.HistoryRow
import com.example.uptime.domain.StatsCalculator
import com.example.uptime.ui.ClockUiState
import com.example.uptime.ui.HomeUiState
import com.example.uptime.ui.components.HistoryRowItem
import com.example.uptime.ui.components.StatColumn
import com.example.uptime.ui.theme.AppTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val sinceFmt = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm")

/** [clock] is read only by the timer itself, so a passing second redraws nothing else. */
@Composable
fun HomeScreen(
    home: HomeUiState,
    clock: () -> ClockUiState,
    onStart: () -> Unit,
    onRestart: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenEntry: (String) -> Unit
) {
    var restarts by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        TopBar(home, onOpenInsights, onToggleTheme)
        Timer(clock, home.startedAt, restarts)

        if (home.stats != null) StatsCard(home.stats)

        Controls(
            home = home,
            onStart = onStart,
            onRestart = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                restarts++
                onRestart()
            },
            onTogglePause = onTogglePause
        )

        if (home.hasTimer) {
            HorizontalDivider(color = AppTheme.colors.divider)
            RecentHeader(onOpenHistory)
            home.recent.forEach { row -> HistoryRowItem(row, onClick = { onOpenEntry(row.eventId) }) }
        } else {
            Text(
                "Tap START to begin",
                Modifier.fillMaxWidth().padding(top = 64.dp, bottom = 32.dp),
                color = AppTheme.colors.textHint,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TopBar(home: HomeUiState, onOpenInsights: () -> Unit, onToggleTheme: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.app_name), Modifier.weight(1f), color = colors.textSecondary, fontSize = 14.sp)
        if (home.hasTimer) {
            Text(
                if (home.isPaused) "⏸  PAUSED" else "●  RUNNING",
                Modifier.padding(end = 8.dp),
                color = if (home.isPaused) colors.pauseText else colors.accentText,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                fontFamily = FontFamily.Monospace
            )
            IconButton(onOpenInsights) {
                Icon(painterResource(R.drawable.ic_chart), "View insights", tint = colors.textSecondary)
            }
        }
        IconButton(onToggleTheme) {
            Icon(painterResource(R.drawable.ic_theme), "Toggle theme", tint = colors.textSecondary)
        }
    }
}

@Composable
private fun Timer(clock: () -> ClockUiState, startedAt: Long?, restarts: Int) {
    val colors = AppTheme.colors
    val time = clock()
    val turn = remember { Animatable(0f) }
    val dip = remember { Animatable(1f) }

    LaunchedEffect(restarts) {
        if (restarts == 0) return@LaunchedEffect
        turn.snapTo(0f)
        turn.animateTo(360f, tween(500))
    }

    var shownDays by remember { mutableStateOf(time.totalDays) }
    LaunchedEffect(time.totalDays) {
        val isNewDay = time.totalDays > shownDays
        shownDays = time.totalDays
        if (isNewDay) {
            dip.animateTo(1.12f, tween(250))
            dip.animateTo(1f, tween(250))
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (time.yearsAndMonths.isNotEmpty()) {
            Text(
                time.yearsAndMonths,
                Modifier.padding(bottom = 4.dp),
                color = colors.accentText,
                fontSize = 18.sp,
                letterSpacing = 1.4.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Row {
            Text(
                time.hero,
                Modifier
                    .alignByBaseline()
                    .graphicsLayer {
                        rotationZ = turn.value
                        scaleX = dip.value
                        scaleY = dip.value
                    },
                color = colors.textPrimary,
                fontSize = 58.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            if (time.mid.isNotEmpty()) {
                Text(
                    time.mid,
                    Modifier.alignByBaseline().padding(start = 10.dp),
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                time.small,
                Modifier.alignByBaseline().padding(start = 8.dp),
                color = colors.textHint,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Text(
            startedAt?.let { "since " + sinceFmt.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: "",
            Modifier.padding(top = 8.dp),
            color = colors.textHint,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun StatsCard(stats: StatsCalculator.HomeStats) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
            .background(colors.surfaceElevated, shape)
            .border(1.dp, colors.divider, shape)
            .padding(14.dp)
    ) {
        Row {
            StatColumn(stats.col1Label, stats.col1Value, stats.col1Subtext)
            StatColumn(stats.col2Label, stats.col2Value, stats.col2Subtext)
            StatColumn(stats.col3Label, stats.col3Value, stats.col3Subtext)
        }
        Text(
            stats.summaryLine,
            Modifier.padding(top = 12.dp),
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun Controls(
    home: HomeUiState,
    onStart: () -> Unit,
    onRestart: () -> Unit,
    onTogglePause: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (home.hasTimer) {
            MainButton("↺  Restart", colors.restartDim, colors.restart, onRestart)
            TextButton(onTogglePause, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) {
                Text(
                    if (home.isPaused) "▶  Resume" else "⏸  Pause",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
        } else {
            MainButton("▶  START", colors.accentDim, colors.accentText, onStart)
        }
    }
}

@Composable
private fun MainButton(text: String, background: Color, foreground: Color, onClick: () -> Unit) {
    Button(
        onClick,
        Modifier.fillMaxWidth().heightIn(min = 52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground)
    ) {
        Text(text, fontSize = 15.sp, letterSpacing = 0.75.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun RecentHeader(onOpenHistory: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Recent gaps", Modifier.weight(1f), color = colors.textHint, fontSize = 12.sp)
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onOpenHistory)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("See all", color = colors.accentText, fontSize = 12.sp)
        }
    }
}

@Preview(heightDp = 800)
@Composable
private fun HomeScreenPreview() = AppTheme(isDark = true) {
    HomeScreen(
        home = HomeUiState(
            hasTimer = true,
            isPaused = false,
            startedAt = 0L,
            stats = StatsCalculator.calculateHomeStats(180_000_000L, listOf(90_000_000L, 200_000_000L), nowMs = 0L),
            recent = listOf(HistoryRow("1", "1d 1h", "Ended Thu 1 Jan", 0.5f, isTypicalOrLonger = true))
        ),
        clock = { ClockUiState("", "2d", "02h 00m", "00s", totalDays = 2) },
        onStart = {}, onRestart = {}, onTogglePause = {}, onToggleTheme = {},
        onOpenInsights = {}, onOpenHistory = {}, onOpenEntry = {}
    )
}
