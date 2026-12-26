package com.example.uptime.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.R
import com.example.uptime.domain.HistoryRow
import com.example.uptime.ui.theme.AppTheme

@Composable
fun BackButton(onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(end = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text("← BACK", color = AppTheme.colors.accentText, fontSize = 12.sp, letterSpacing = 1.2.sp)
    }
}

/** A small label, a big value and a small note under it. */
@Composable
fun RowScope.StatColumn(label: String, value: String, note: String) {
    val colors = AppTheme.colors
    Column(Modifier.weight(1f)) {
        Text(label, color = colors.textHint, fontSize = 11.sp, lineHeight = 15.sp)
        Text(
            value,
            Modifier.padding(vertical = 2.dp),
            color = colors.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(note, color = colors.textHint, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

/** A thin rounded bar filled from the left. */
@Composable
fun ProgressBar(ratio: Float, color: Color, modifier: Modifier = Modifier) {
    val track = AppTheme.colors.surfaceElevated
    Box(modifier.height(6.dp).drawBehind {
        val radius = CornerRadius(3.dp.toPx())
        drawRoundRect(track, cornerRadius = radius)
        if (ratio > 0f) drawRoundRect(color, size = Size(size.width * ratio, size.height), cornerRadius = radius)
    })
}

@Composable
fun HistoryRowItem(row: HistoryRow, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProgressBar(
            ratio = row.lengthRatio?.coerceIn(0.12f, 1f) ?: 0f,
            color = if (row.isTypicalOrLonger) colors.accent else colors.accentGlow,
            modifier = Modifier.width(46.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            row.duration,
            Modifier.widthIn(min = 64.dp),
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            row.caption,
            Modifier.weight(1f).padding(horizontal = 8.dp),
            color = colors.textHint,
            fontSize = 12.sp
        )
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = "Details",
            tint = colors.textHint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(AppTheme.colors.card),
        verticalArrangement = Arrangement.Top
    ) { content() }
}
