package com.example.uptime.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.domain.HistoryRow
import com.example.uptime.ui.components.BackButton
import com.example.uptime.ui.components.HistoryRowItem
import com.example.uptime.ui.theme.AppTheme

/** [rows] is null until the history has loaded. */
@Composable
fun HistoryScreen(rows: List<HistoryRow>?, onBack: () -> Unit, onOpenEntry: (String) -> Unit) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackButton(onBack)
            Spacer(Modifier.weight(1f))
            Text("HISTORY", color = colors.textHint, fontSize = 12.sp, letterSpacing = 3.6.sp)
        }
        if (rows != null) {
            Text(
                if (rows.size == 1) "1 entry" else "${rows.size} entries",
                Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                color = colors.textHint,
                fontSize = 12.sp
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(rows, key = { it.eventId }, contentType = { "row" }) { row ->
                    HistoryRowItem(row, onClick = { onOpenEntry(row.eventId) })
                }
            }
        }
    }
}
