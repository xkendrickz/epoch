package com.example.uptime.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.uptime.R
import com.example.uptime.ui.ClockUiState
import com.example.uptime.ui.HomeUiState
import com.example.uptime.ui.JustRestarted
import com.example.uptime.ui.components.PillButton
import com.example.uptime.ui.components.PillStyle
import com.example.uptime.ui.components.TimeDialog
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType
import kotlinx.coroutines.delay

/** A double tap on Restart must not land on the buttons that replace it. */
private const val IGNORE_TAPS_MS = 600L

private val minutesAgo = listOf(5L to "5 min", 15L to "15 min", 30L to "30 min", 60L to "1 hour", 120L to "2 hours")

/** [clock] is read only by the dial, so a passing second redraws nothing else. */
@Composable
fun HomeScreen(
    home: HomeUiState,
    clock: () -> ClockUiState,
    justRestarted: JustRestarted?,
    onRestart: () -> Unit,
    onUndo: () -> Unit,
    onRestartedMinutesAgo: (Long) -> Unit,
    onRestartedAt: (hour: Int, minute: Int) -> Boolean,
    onOpenInsights: () -> Unit,
    onOpenLog: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelHeight = (maxHeight * 0.28f).coerceIn(180.dp, 260.dp)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TopBar(home.hasTimer, onOpenInsights, onOpenLog)
                Box(Modifier.weight(1f).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                    Dial(clock, home.pastAngles, Modifier.widthIn(max = 420.dp))
                }
                Column(
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if (home.isPaused) "Paused" else home.since, style = AppType.lead, textAlign = TextAlign.Center)
                    Text(
                        home.summary,
                        Modifier.padding(top = 2.dp),
                        color = AppTheme.colors.inkSoft,
                        textAlign = TextAlign.Center
                    )
                }
            }
            BottomPanel(
                hasTimer = home.hasTimer,
                justRestarted = justRestarted,
                minHeight = panelHeight,
                onRestart = onRestart,
                onUndo = onUndo,
                onRestartedMinutesAgo = onRestartedMinutesAgo,
                onRestartedAt = onRestartedAt
            )
        }
    }
}

@Composable
private fun TopBar(hasTimer: Boolean, onOpenInsights: () -> Unit, onOpenLog: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.app_name), Modifier.weight(1f), style = AppType.lead)
        if (hasTimer) {
            val padding = PaddingValues(horizontal = 12.dp)
            PillButton("Insights", onOpenInsights, style = PillStyle.BACKGROUND, padding = padding)
            PillButton("Log", onOpenLog, style = PillStyle.BACKGROUND, padding = padding)
        }
    }
}

/** The bottom of the screen: Restart, and for a minute after pressing it, ways to correct it. */
@Composable
private fun BottomPanel(
    hasTimer: Boolean,
    justRestarted: JustRestarted?,
    minHeight: Dp,
    onRestart: () -> Unit,
    onUndo: () -> Unit,
    onRestartedMinutesAgo: (Long) -> Unit,
    onRestartedAt: (Int, Int) -> Boolean
) {
    val colors = AppTheme.colors
    val haptics = LocalHapticFeedback.current
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    // The minute may run out while a time is being chosen, so that waits for the choice
    var latest by remember { mutableStateOf(justRestarted) }
    LaunchedEffect(justRestarted, isChoosing) { if (justRestarted != null || !isChoosing) latest = justRestarted }
    val restarted = justRestarted ?: latest.takeIf { isChoosing }

    if (restarted == null) {
        Panel(
            colors.main,
            minHeight,
            Modifier.clickable(role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                isChoosing = false
                onRestart()
            }
        ) {
            Text(if (hasTimer) "Restart" else "Start", style = AppType.action, color = colors.onMain)
        }
        return
    }

    var takesTaps by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(IGNORE_TAPS_MS)
        takesTaps = true
    }
    BackHandler(isChoosing) { isChoosing = false }

    Panel(colors.soft, minHeight, Modifier) {
        if (isChoosing) {
            ChooseTime(
                maxMinutesAgo = restarted.maxMinutesAgo,
                onMinutesAgo = {
                    onRestartedMinutesAgo(it)
                    isChoosing = false
                },
                onTime = { hour, minute -> onRestartedAt(hour, minute).also { if (it) isChoosing = false } }
            )
        } else {
            Text(
                restarted.title,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = AppType.panelTitle,
                textAlign = TextAlign.Center
            )
            Text(restarted.summary, Modifier.padding(top = 4.dp), color = colors.inkSoft, textAlign = TextAlign.Center)
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(
                    "Undo", { if (takesTaps) onUndo() }, Modifier.weight(1f),
                    style = PillStyle.BACKGROUND, minHeight = 60.dp
                )
                PillButton(
                    "It was earlier", { if (takesTaps) isChoosing = true }, Modifier.weight(1.4f),
                    style = PillStyle.MAIN, minHeight = 60.dp
                )
            }
        }
    }
}

@Composable
private fun ChooseTime(maxMinutesAgo: Long, onMinutesAgo: (Long) -> Unit, onTime: (Int, Int) -> Boolean) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    var isTooEarly by rememberSaveable { mutableStateOf(false) }

    Text(
        if (isTooEarly) "That's before the last restart" else "How long ago?",
        style = AppType.panelTitle,
        textAlign = TextAlign.Center
    )
    val chipPadding = PaddingValues(horizontal = 4.dp)
    minutesAgo.chunked(3).forEach { rowOfTimes ->
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            rowOfTimes.forEach { (minutes, label) ->
                PillButton(
                    label, { onMinutesAgo(minutes) }, Modifier.weight(1f),
                    style = PillStyle.BACKGROUND, enabled = minutes <= maxMinutesAgo, minHeight = 52.dp, padding = chipPadding
                )
            }
            if (rowOfTimes.size < 3) {
                PillButton(
                    "Pick time", { isPicking = true }, Modifier.weight(1f),
                    style = PillStyle.BACKGROUND, minHeight = 52.dp, padding = chipPadding
                )
            }
        }
    }
    if (isPicking) {
        TimeDialog(
            initial = null,
            onPick = { hour, minute ->
                isPicking = false
                isTooEarly = !onTime(hour, minute)
            },
            onDismiss = { isPicking = false }
        )
    }
}

@Composable
private fun Panel(color: Color, minHeight: Dp, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val curve = with(LocalDensity.current) { 26.dp.toPx() }
    val shape = remember(curve) {
        GenericShape { size, _ ->
            moveTo(0f, size.height)
            lineTo(0f, curve)
            arcTo(Rect(0f, 0f, size.width, curve * 2), 180f, 180f, forceMoveTo = false)
            lineTo(size.width, size.height)
            close()
        }
    }
    Box(
        Modifier.fillMaxWidth().clip(shape).background(color).then(modifier),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .heightIn(min = minHeight)
                .widthIn(max = 480.dp)
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun HomeScreenPreview() = AppTheme {
    HomeScreen(
        home = HomeUiState(
            hasTimer = true,
            isPaused = false,
            since = "Since Tue 22 Dec, 18:40",
            summary = "Longer than 44 of your 48 past runs",
            pastAngles = listOf(20f, 95f, 100f, 104f, 300f)
        ),
        clock = { ClockUiState("3d", "14h 06m", 3, startAngle = 100f, nowAngle = 311f) },
        justRestarted = null,
        onRestart = {}, onUndo = {}, onRestartedMinutesAgo = {}, onRestartedAt = { _, _ -> true },
        onOpenInsights = {}, onOpenLog = {}
    )
}
