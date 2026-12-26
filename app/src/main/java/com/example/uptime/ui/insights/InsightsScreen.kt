package com.example.uptime.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.R
import com.example.uptime.domain.InsightsCalculator
import com.example.uptime.domain.Session
import com.example.uptime.domain.StatsCalculator
import com.example.uptime.ui.InsightsUiState
import com.example.uptime.ui.components.BackButton
import com.example.uptime.ui.components.Bar
import com.example.uptime.ui.components.BarChart
import com.example.uptime.ui.components.Card
import com.example.uptime.ui.components.Level
import com.example.uptime.ui.components.ProgressBar
import com.example.uptime.ui.components.StatColumn
import com.example.uptime.ui.theme.AppTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val HOUR_MS = 3_600_000L
private const val DAY_MS = 24 * HOUR_MS

@Composable
fun InsightsScreen(insights: InsightsUiState, onBack: () -> Unit) {
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackButton(onBack)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("Insights", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (insights is InsightsUiState.Ready) {
                    Text(insights.report.sinceDateLabel, color = colors.textHint, fontSize = 12.sp)
                }
            }
        }
        when (insights) {
            InsightsUiState.Loading -> Unit
            InsightsUiState.Empty -> Text(
                "No session data yet.\nStart tracking to see insights.",
                Modifier.fillMaxWidth().padding(top = 64.dp),
                color = colors.textHint,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            is InsightsUiState.Ready -> {
                DirectionCard(insights.report.direction)
                GapsCard(insights.report.gaps)
                TimingCard(insights.report.timing)
                MoreChartsCard(insights.sessions)
            }
        }
    }
}

@Composable
private fun ReportCard(title: String, takeaway: String, content: @Composable () -> Unit) = Card {
    Column(Modifier.padding(14.dp)) {
        Text(title, color = AppTheme.colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            takeaway,
            Modifier.padding(top = 6.dp, bottom = 14.dp),
            color = AppTheme.colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        content()
    }
}

@Composable
private fun DirectionCard(direction: InsightsCalculator.DirectionModel) {
    val colors = AppTheme.colors
    fun average(value: Double) = if (direction.hasEnoughData) "%.1f".format(value) else "—"

    ReportCard("Direction", direction.takeawayText) {
        Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.Bottom) {
            BigNumber(average(direction.last4WeeksAvg), "per week, last 4 weeks", 28.sp, colors.textPrimary, Modifier.weight(1f))
            BigNumber(average(direction.prior4WeeksAvg), "the 4 weeks before", 22.sp, colors.textSecondary, Modifier.weight(1f))
        }
        BarChart(
            description = "Restarts per week, last ${direction.weeklyCounts.size} weeks",
            bars = direction.weeklyCounts.mapIndexed { i, week ->
                val strength = when {
                    i >= 8 -> 0.86f
                    i >= 4 -> 0.47f
                    else -> 0.2f
                }
                Bar(week.label, week.count.toFloat(), colors.accent.copy(alpha = strength))
            },
            modifier = Modifier.height(180.dp),
            barWidth = 0.55f,
            levels = if (!direction.hasEnoughData) emptyList() else listOf(
                Level(4, 7, direction.prior4WeeksAvg.toFloat(), colors.textHint),
                Level(8, 11, direction.last4WeeksAvg.toFloat(), colors.accent)
            )
        )
        Row(Modifier.padding(top = 6.dp)) {
            listOf("earlier", "prior 4", "last 4").forEach {
                Text(it, Modifier.weight(1f), color = colors.textHint, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun BigNumber(value: String, caption: String, size: TextUnit, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(value, color = color, fontSize = size, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(caption, color = AppTheme.colors.textHint, fontSize = 11.sp)
    }
}

@Composable
private fun GapsCard(gaps: InsightsCalculator.GapsModel) {
    val colors = AppTheme.colors
    ReportCard("Gaps between events", gaps.takeawayText) {
        Row(Modifier.padding(bottom = 20.dp)) {
            StatColumn(
                "Median gap",
                gaps.currentMedianGapMs?.let(StatsCalculator::fmtDur) ?: "—",
                gaps.priorMedianGapMs?.let { "was " + StatsCalculator.fmtDur(it) } ?: "all time"
            )
            StatColumn("Longest", StatsCalculator.fmtDur(gaps.longestGapMs), gaps.longestStartDateLabel)
            StatColumn("Right now", StatsCalculator.fmtDur(gaps.currentGapMs), "still going")
        }
        Text("Gaps that reached", Modifier.padding(bottom = 10.dp), color = colors.textHint, fontSize = 12.sp)
        gaps.oddsRows.forEach { row ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.label, Modifier.widthIn(min = 60.dp), color = colors.textSecondary, fontSize = 12.sp)
                ProgressBar(
                    ratio = (row.reachedCount.toFloat() / row.totalCount.coerceAtLeast(1)).coerceIn(0.05f, 1f),
                    color = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${row.reachedCount} of ${row.totalCount}",
                    Modifier.widthIn(min = 72.dp),
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.End
                )
                Text(
                    if (row.isCurrentPast) "✓" else "",
                    Modifier.width(24.dp),
                    color = colors.accentText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                )
            }
        }
        Text(
            "A check means your current gap is already past it.",
            Modifier.padding(top = 10.dp),
            color = colors.textHint,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun TimingCard(timing: InsightsCalculator.TimingGridModel) {
    val colors = AppTheme.colors
    ReportCard("When it happens", timing.takeawayText) {
        Row(Modifier.padding(bottom = 4.dp)) {
            GridLabel("DAY", colors.textHint, Modifier.weight(1.2f))
            listOf("Night", "Morn.", "Aft.", "Eve.").forEach { GridLabel(it, colors.textHint, Modifier.weight(1f)) }
        }
        DayOfWeek.entries.forEach { day ->
            Row(
                Modifier.padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GridLabel(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), colors.textSecondary, Modifier.weight(1.2f))
                timing.gridCounts[day].orEmpty().values.forEach { count -> GridCell(count, timing, Modifier.weight(1f)) }
            }
        }
        Text(
            "Night 0 to 6, morning 6 to 12, afternoon 12 to 18, evening 18 to 24.",
            Modifier.padding(top = 14.dp),
            color = colors.textHint,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun GridLabel(text: String, color: Color, modifier: Modifier) =
    Text(text, modifier, color = color, fontSize = 11.sp, textAlign = TextAlign.Center)

@Composable
private fun GridCell(count: Int, timing: InsightsCalculator.TimingGridModel, modifier: Modifier) {
    val colors = AppTheme.colors
    val isFilled = count > 0 && timing.hasEnoughData
    val strength = 0.16f + 0.76f * count / timing.maxCellCount.coerceAtLeast(1)
    val background =
        if (isFilled) colors.accent.copy(alpha = strength).compositeOver(colors.card) else colors.surfaceElevated
    Text(
        if (timing.hasEnoughData) "$count" else "",
        modifier.background(background).padding(vertical = 6.dp),
        color = if (isFilled) readableOn(background) else colors.textHint,
        fontSize = 12.sp,
        fontWeight = if (isFilled) FontWeight.Bold else FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        textAlign = TextAlign.Center
    )
}

/** Whichever of the two text colors stands out more. */
@Composable
private fun readableOn(background: Color): Color {
    val colors = AppTheme.colors
    fun contrast(text: Color): Float {
        val a = text.luminance() + 0.05f
        val b = background.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }
    return listOf(colors.textPrimary, colors.background).maxBy(::contrast)
}

@Composable
private fun MoreChartsCard(sessions: List<Session>) {
    val colors = AppTheme.colors
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Card {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { isOpen = !isOpen }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("More charts", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("All gaps and distribution", color = colors.textHint, fontSize = 12.sp)
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = if (isOpen) "Collapse" else "Expand",
                tint = colors.textHint,
                modifier = Modifier.size(20.dp).rotate(if (isOpen) 270f else 90f)
            )
        }
        if (isOpen) {
            Column(Modifier.padding(14.dp)) {
                ChartTitle("SESSION DURATIONS")
                DurationsChart(sessions)
                Spacer(Modifier.height(20.dp))
                ChartTitle("LENGTH SPREAD")
                SpreadChart(sessions.dropLast(1))
            }
        }
    }
}

@Composable
private fun ChartTitle(text: String) = Text(
    text,
    Modifier.padding(bottom = 6.dp),
    color = AppTheme.colors.textHint,
    fontSize = 12.sp,
    letterSpacing = 3.6.sp
)

@Composable
private fun DurationsChart(sessions: List<Session>) {
    val longestMs = sessions.maxOfOrNull { it.durationMs } ?: 0L
    val (unitMs, unit) = when {
        longestMs < 2 * HOUR_MS -> 60_000L to "m"
        longestMs < 2 * DAY_MS -> HOUR_MS to "h"
        else -> DAY_MS to "d"
    }
    val color = AppTheme.colors.accent.copy(alpha = 0.35f)
    BarChart(
        description = "Length of every session",
        bars = sessions.map { Bar(it.shortLabel, it.durationMs.toFloat() / unitMs, color) },
        modifier = Modifier.height(200.dp),
        barWidth = 0.65f,
        smallestStep = if (unit == "m") 1f else 0.5f,
        axisText = { (if (it % 1f == 0f) "${it.toInt()}" else "%.1f".format(it)) + unit }
    )
}

@Composable
private fun SpreadChart(finished: List<Session>) {
    val color = AppTheme.colors.accent.copy(alpha = 0.55f)
    val groups = listOf(
        "<1d" to (0L until DAY_MS),
        "1-7d" to (DAY_MS until 7 * DAY_MS),
        "1-4wk" to (7 * DAY_MS until 28 * DAY_MS),
        "4wk+" to (28 * DAY_MS until Long.MAX_VALUE)
    )
    BarChart(
        description = "How many finished sessions fall in each length group",
        bars = groups.map { (label, range) -> Bar(label, finished.count { it.durationMs in range }.toFloat(), color) },
        modifier = Modifier.height(180.dp),
        barWidth = 0.5f,
        valueText = { if (it > 0f) "${it.toInt()}" else "" }
    )
}
