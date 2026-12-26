package com.example.uptime.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.uptime.domain.LogRow
import com.example.uptime.ui.ClockUiState
import com.example.uptime.ui.HomeUiState
import com.example.uptime.ui.components.PillButton
import com.example.uptime.ui.components.PillStyle
import com.example.uptime.ui.components.ScreenHeader
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType

/** [rows] is null until the log has loaded. */
@Composable
fun LogScreen(
    home: HomeUiState,
    clock: () -> ClockUiState,
    rows: List<LogRow>?,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenEntry: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenHeader("Log", onBack) { PillButton("Add missed", onAdd) }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (home.hasTimer) item(key = "running", contentType = "running") { RunningRow(home, clock, onTogglePause) }
            items(rows.orEmpty(), key = { it.eventId }, contentType = { "row" }) { row ->
                Column {
                    if (row.month != null) {
                        Text(
                            row.month,
                            Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
                            style = AppType.bodyStrong
                        )
                    }
                    EntryRow(row, onClick = { onOpenEntry(row.eventId) })
                }
            }
        }
    }
}

@Composable
private fun RunningRow(home: HomeUiState, clock: () -> ClockUiState, onTogglePause: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            val time = clock()
            Text("${time.big} ${time.small}", style = AppType.title)
            Text(if (home.isPaused) "Paused" else home.since, color = AppTheme.colors.inkSoft)
        }
        PillButton(if (home.isPaused) "Resume" else "Pause", onTogglePause, style = PillStyle.OUTLINE)
    }
}

@Composable
private fun EntryRow(row: LogRow, onClick: () -> Unit) {
    val colors = AppTheme.colors
    // The columns grow with the text, so that the bars line up at any text size
    val textSize = with(LocalDensity.current) { AppType.bodyStrong.fontSize.toDp() }
    val whenWidth = textSize * 6.8f
    val durationWidth = textSize * 4.4f
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Edit", onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(row.whenText, Modifier.widthIn(min = whenWidth).padding(end = 8.dp))
        Box(Modifier.weight(1f)) {
            if (row.duration != null) {
                Box(
                    Modifier
                        .fillMaxWidth(row.lengthRatio.coerceIn(0.04f, 1f))
                        .height(10.dp)
                        .background(colors.main, RoundedCornerShape(topEnd = 5.dp, bottomEnd = 5.dp))
                )
            }
        }
        Text(
            row.duration ?: "Started",
            Modifier.widthIn(min = durationWidth).padding(start = 8.dp),
            style = AppType.bodyStrong,
            color = if (row.duration != null) colors.ink else colors.inkSoft,
            textAlign = TextAlign.End
        )
    }
}
