package com.example.uptime.ui.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.uptime.domain.MoveProblem
import com.example.uptime.domain.TimeFormatter
import com.example.uptime.ui.components.DateDialog
import com.example.uptime.ui.components.PillButton
import com.example.uptime.ui.components.PillStyle
import com.example.uptime.ui.components.ScreenHeader
import com.example.uptime.ui.components.TimeDialog
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType
import java.time.LocalDateTime
import java.time.ZoneId

private enum class Picker { DATE, TIME }

/**
 * Changes one entry, or adds one when [onDelete] is null. [onSave] returns why the time can't be
 * used, or null once it is saved.
 */
@Composable
fun EditScreen(
    title: String,
    timestamp: Long,
    onSave: (Long) -> MoveProblem?,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit
) {
    var selected by rememberSaveable { mutableLongStateOf(timestamp) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }

    fun select(dateTime: LocalDateTime) {
        selected = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        problem = null
        picker = null
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenHeader(title, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
            PickerRow("Date", TimeFormatter.dayAndYear(selected)) { picker = Picker.DATE }
            Spacer(Modifier.heightIn(min = 12.dp))
            PickerRow("Time", TimeFormatter.clock(selected)) { picker = Picker.TIME }
            problem?.let {
                Text(
                    it,
                    Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = AppType.bodyStrong
                )
            }
        }
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            PillButton(
                if (onDelete == null) "Add restart" else "Save",
                { problem = onSave(selected)?.let(::describe) },
                Modifier.fillMaxWidth(),
                style = PillStyle.MAIN,
                minHeight = 64.dp
            )
            if (onDelete != null) {
                Spacer(Modifier.heightIn(min = 12.dp))
                PillButton("Delete", onDelete, Modifier.fillMaxWidth(), style = PillStyle.OUTLINE, minHeight = 56.dp)
            }
        }
    }

    val current = TimeFormatter.localTime(selected)
    when (picker) {
        Picker.DATE -> DateDialog(
            current.toLocalDate(),
            onPick = { select(LocalDateTime.of(it, current.toLocalTime())) },
            onDismiss = { picker = null }
        )
        Picker.TIME -> TimeDialog(
            current.toLocalTime(),
            onPick = { hour, minute -> select(current.toLocalDate().atTime(hour, minute)) },
            onDismiss = { picker = null }
        )
        null -> Unit
    }
}

@Composable
private fun PickerRow(label: String, value: String, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.soft,
        contentColor = colors.ink
    ) {
        Row(
            Modifier.heightIn(min = 76.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, Modifier.weight(1f), color = colors.inkSoft)
            Text(value, style = AppType.panelTitle)
        }
    }
}

private fun describe(problem: MoveProblem): String = when (problem) {
    MoveProblem.InFuture -> "That time hasn't come yet. Pick an earlier one."
    is MoveProblem.NotAfter -> "Pick a time after the restart on ${TimeFormatter.dayAndClock(problem.timestamp)}."
    is MoveProblem.NotBefore -> "Pick a time before the restart on ${TimeFormatter.dayAndClock(problem.timestamp)}."
}
