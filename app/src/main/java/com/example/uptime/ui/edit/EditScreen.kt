package com.example.uptime.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.domain.MoveProblem
import com.example.uptime.domain.TimerEvent
import com.example.uptime.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val selectedFmt = DateTimeFormatter.ofPattern("dd MMM yyyy  ·  HH:mm:ss")

private enum class Picker { DATE, TIME, CONFIRM_DELETE }

/** [onSave] returns why the new time can't be used, or null once it is saved. */
@Composable
fun EditScreen(
    event: TimerEvent,
    onSave: (Long) -> MoveProblem?,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = AppTheme.colors
    var selected by rememberSaveable { mutableLongStateOf(event.timestamp) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }

    fun select(dateTime: LocalDateTime) {
        selected = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        problem = null
        picker = null
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)
    ) {
        Text(
            when (event.type) {
                TimerEvent.EventType.STARTED -> "Edit Start Time"
                TimerEvent.EventType.RESTARTED -> "Edit Restart Time"
            },
            Modifier.padding(top = 12.dp, bottom = 32.dp),
            color = colors.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            "SELECTED TIME",
            Modifier.padding(bottom = 10.dp),
            color = colors.textHint,
            fontSize = 10.sp,
            letterSpacing = 3.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            selectedFmt.format(localDateTime(selected)),
            Modifier.fillMaxWidth().background(colors.card, RoundedCornerShape(14.dp)).padding(20.dp),
            color = colors.accentText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center
        )
        problem?.let {
            Text(it, Modifier.padding(top = 12.dp), color = colors.danger, fontSize = 13.sp)
        }
        HorizontalDivider(Modifier.padding(vertical = 28.dp), color = colors.divider)
        WideButton("📅  Change Date", colors.surfaceElevated, colors.textPrimary) { picker = Picker.DATE }
        WideButton("🕐  Change Time", colors.surfaceElevated, colors.textPrimary) { picker = Picker.TIME }
        Spacer(Modifier.height(48.dp))
        WideButton("SAVE CHANGES", colors.accentDim, colors.accentText) { problem = onSave(selected)?.let(::describe) }
        WideButton("🗑  DELETE EVENT", colors.dangerDim, colors.danger) { picker = Picker.CONFIRM_DELETE }
        WideButton("CANCEL", colors.surface, colors.textSecondary, onCancel)
    }

    val current = localDateTime(selected)
    when (picker) {
        Picker.DATE -> DateDialog(
            current.toLocalDate(),
            onPick = { select(LocalDateTime.of(it, current.toLocalTime())) },
            onDismiss = { picker = null }
        )
        Picker.TIME -> TimeDialog(
            current,
            onPick = { hour, minute -> select(current.toLocalDate().atTime(hour, minute)) },
            onDismiss = { picker = null }
        )
        Picker.CONFIRM_DELETE -> AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text("Delete event?") },
            text = { Text("Are you sure you want to remove this event entry?") },
            confirmButton = { TextButton(onDelete) { Text("Delete", color = colors.danger) } },
            dismissButton = { TextButton({ picker = null }) { Text("Cancel", color = colors.accentText) } }
        )
        null -> Unit
    }
}

private fun localDateTime(millis: Long): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

private fun describe(problem: MoveProblem): String = when (problem) {
    MoveProblem.InFuture -> "Cannot set a future time!"
    is MoveProblem.NotAfter -> "Must be after previous event (${selectedFmt.format(localDateTime(problem.timestamp))})"
    is MoveProblem.NotBefore -> "Must be before next event (${selectedFmt.format(localDateTime(problem.timestamp))})"
}

@Composable
private fun WideButton(text: String, background: Color, foreground: Color, onClick: () -> Unit) {
    Button(
        onClick,
        Modifier.fillMaxWidth().padding(bottom = 12.dp).heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground)
    ) {
        Text(text, fontSize = 13.sp, letterSpacing = 1.3.sp, fontFamily = FontFamily.Monospace)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(current: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // The date picker counts days in UTC
    val state = rememberDatePickerState(current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton({
                val picked = state.selectedDateMillis ?: return@TextButton onDismiss()
                onPick(Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate())
            }) { Text("OK", color = AppTheme.colors.accentText) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = AppTheme.colors.accentText) } }
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(current: LocalDateTime, onPick: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(current.hour, current.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = {
            TextButton({ onPick(state.hour, state.minute) }) { Text("OK", color = AppTheme.colors.accentText) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = AppTheme.colors.accentText) } }
    )
}
