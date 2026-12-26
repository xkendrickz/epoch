package com.example.uptime.ui.insights

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.uptime.domain.InsightsCalculator
import com.example.uptime.domain.TimeFormatter
import com.example.uptime.ui.home.onCircle
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType

private const val HOUR_MS = 3_600_000L
private const val DAY_MS = 24 * HOUR_MS

@Composable
private fun Chart(description: String, height: Dp, draw: CacheDrawScope.(TextMeasurer) -> DrawResult) {
    val measurer = rememberTextMeasurer()
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .drawWithCache { draw(measurer) }
    )
}

/** A round step in hours or days, so that three steps cover [maxMs]. */
internal fun axisStepMs(maxMs: Long): Long {
    val hours = listOf(1L, 2, 4, 8, 12, 24, 48, 72, 120, 168, 240, 336, 480, 720, 1440, 2160, 2880, 4320)
    return (hours.firstOrNull { it * HOUR_MS * 3 >= maxMs } ?: (maxMs / 3 / HOUR_MS + 1)) * HOUR_MS
}

private fun axisText(ms: Long): String = when {
    ms == 0L -> "0"
    ms % DAY_MS == 0L -> "${ms / DAY_MS} day${if (ms == DAY_MS) "" else "s"}"
    ms > DAY_MS -> "%.1f days".format(ms / DAY_MS.toDouble())
    else -> "${ms / HOUR_MS} h"
}

/** One dot per finished run, placed by its length, with lines for the typical and the current run. */
@Composable
fun RunStrip(runs: InsightsCalculator.Comparison) {
    val colors = AppTheme.colors
    val typical = "Typical ${TimeFormatter.duration(runs.typicalMs)}"
    val current = "Now ${TimeFormatter.duration(runs.currentMs)}"
    Chart("${runs.finishedMs.size} finished runs by length. $typical. $current.", 176.dp) { measurer ->
        val step = axisStepMs(maxOf(runs.currentMs, runs.finishedMs.max()))
        fun x(ms: Long) = (ms.toFloat() / (step * 3)) * size.width
        val plain = AppType.chart.copy(color = colors.inkSoft)
        val typicalText = measurer.measure(typical, plain)
        val currentText = measurer.measure(current, plain.copy(color = colors.ink, fontWeight = FontWeight.SemiBold))
        val axis = (0L..3L).map { measurer.measure(axisText(it * step), plain) }

        val bottom = size.height - axis[0].size.height - 6.dp.toPx()
        // Each label has a line of its own, so they can't run into each other
        val currentTop = typicalText.size.height + 2.dp.toPx()
        val plotTop = currentTop + currentText.size.height + 4.dp.toPx()

        val columnCount = (size.width / 11.dp.toPx()).toInt()
        val column = size.width / columnCount
        val stacks = runs.finishedMs.groupingBy { (x(it) / column).toInt().coerceIn(0, columnCount - 1) }.eachCount()
        val rise = minOf(column, (bottom - plotTop) / stacks.values.max())
        val radius = column * 0.41f

        fun labelX(line: Float, text: TextLayoutResult) =
            (line - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)

        onDrawBehind {
            stacks.forEach { (index, count) ->
                val center = (index + 0.5f) * column
                if (rise == column) {
                    repeat(count) { drawCircle(colors.dim, radius, Offset(center, bottom - (it + 0.5f) * rise)) }
                } else {
                    // Too many runs for dots, so each stack becomes a bar of the same height
                    drawRect(colors.dim, Offset(center - radius, bottom - count * rise), Size(radius * 2, count * rise))
                }
            }
            drawLine(colors.line, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
            val typicalX = x(runs.typicalMs)
            drawLine(
                colors.inkSoft, Offset(typicalX, typicalText.size.height.toFloat()), Offset(typicalX, bottom), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            )
            val currentX = x(runs.currentMs).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
            val currentTextX = labelX(currentX, currentText)
            drawRect(
                colors.background, Offset(currentTextX - 4.dp.toPx(), currentTop),
                Size(currentText.size.width + 8.dp.toPx(), currentText.size.height.toFloat())
            )
            drawLine(
                colors.hand, Offset(currentX, plotTop), Offset(currentX, bottom - 2.dp.toPx()), 4.dp.toPx(), StrokeCap.Round
            )
            drawText(typicalText, topLeft = Offset(labelX(typicalX, typicalText), 0f))
            drawText(currentText, topLeft = Offset(currentTextX, currentTop))
            axis.forEachIndexed { i, text ->
                drawText(text, topLeft = Offset(labelX(size.width * i / 3f, text), bottom + 6.dp.toPx()))
            }
        }
    }
}

/** Restarts in each week, with the last four weeks standing out. */
@Composable
fun WeekBars(weeks: InsightsCalculator.Weeks) {
    val colors = AppTheme.colors
    val description = "Restarts in each of the last ${weeks.counts.size} weeks, oldest first: ${weeks.counts.joinToString()}"
    Chart(description, 176.dp) { measurer ->
        val plain = AppType.chart.copy(color = colors.inkSoft)
        val counts = weeks.counts.map { measurer.measure("$it", plain.copy(color = colors.ink)) }
        val first = measurer.measure("${weeks.counts.size} weeks ago", plain)
        val last = measurer.measure("Last 7 days", plain)
        val bottom = size.height - first.size.height - 6.dp.toPx()
        val top = counts[0].size.height + 4.dp.toPx()
        val slot = size.width / weeks.counts.size
        val width = minOf(slot - 4.dp.toPx(), 24.dp.toPx())
        val most = weeks.counts.max().coerceAtLeast(1)
        val corner = CornerRadius(4.dp.toPx())
        val bars = weeks.counts.mapIndexed { i, count ->
            val barTop = bottom - (bottom - top) * count / most
            val left = i * slot + (slot - width) / 2
            RoundRect(Rect(left, barTop, left + width, bottom), topLeft = corner, topRight = corner)
        }
        val paths = bars.map { Path().apply { addRoundRect(it) } }

        onDrawBehind {
            bars.forEachIndexed { i, bar ->
                if (weeks.counts[i] > 0) drawPath(paths[i], if (weeks.isRecent(i)) colors.main else colors.dim)
                val text = counts[i]
                drawText(text, topLeft = Offset(bar.center.x - text.size.width / 2f, bar.top - text.size.height - 2.dp.toPx()))
            }
            drawLine(colors.line, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
            drawText(first, topLeft = Offset(0f, bottom + 6.dp.toPx()))
            drawText(last, topLeft = Offset(size.width - last.size.width, bottom + 6.dp.toPx()))
        }
    }
}

/** The home screen's dial again: noon at the top, and longer wedges where more restarts fell. */
@Composable
fun HourDial(hours: InsightsCalculator.Hours) {
    val colors = AppTheme.colors
    val busiest = hours.counts.withIndex().filter { it.value > 0 }
        .joinToString { "%02d:00, %d".format(it.index, it.value) }
    Chart("Restarts by hour of the day. $busiest", 304.dp) { measurer ->
        val plain = AppType.chart.copy(color = colors.inkSoft)
        val noon = measurer.measure("Noon", plain)
        val evening = measurer.measure("18:00", plain)
        val midnight = measurer.measure("Midnight", plain)
        val morning = measurer.measure("06:00", plain)
        val gap = 8.dp.toPx()
        val markHeight = 13.dp.toPx()
        val radius = minOf(
            (size.height - noon.size.height - midnight.size.height - markHeight - 2 * gap) / 2,
            size.width / 2 - evening.size.width - gap
        )
        val middle = Offset(size.width / 2, noon.size.height + markHeight + gap / 2 + radius)
        val inner = radius * 0.24f
        val most = hours.counts.max().coerceAtLeast(1)
        val wedges = hours.counts.mapIndexed { hour, count ->
            val outer = inner + (radius - inner) * count / most
            Path().apply {
                if (count == 0) return@apply
                // The hour's 15 degrees, less a small gap, measured the way arcs are drawn
                val start = (hour - 12) * 15f + 1.5f - 90f
                arcTo(Rect(middle, outer), start, 12f, forceMoveTo = true)
                arcTo(Rect(middle, inner), start + 12f, -12f, forceMoveTo = false)
                close()
            }
        }
        val noonMark = Path().apply {
            val tip = middle.onCircle(0f, radius + 3.dp.toPx())
            moveTo(tip.x, tip.y)
            lineTo(tip.x - 7.dp.toPx(), tip.y - markHeight)
            lineTo(tip.x + 7.dp.toPx(), tip.y - markHeight)
            close()
        }

        onDrawBehind {
            drawCircle(colors.line, radius, middle, style = Stroke(1.dp.toPx()))
            wedges.forEachIndexed { hour, wedge -> drawPath(wedge, if (hour in hours.peak) colors.main else colors.dim) }
            drawPath(noonMark, colors.ink)
            drawText(noon, topLeft = Offset(middle.x - noon.size.width / 2f, 0f))
            drawText(midnight, topLeft = Offset(middle.x - midnight.size.width / 2f, middle.y + radius + gap))
            drawText(evening, topLeft = Offset(middle.x + radius + gap, middle.y - evening.size.height / 2f))
            drawText(morning, topLeft = Offset(middle.x - radius - gap - morning.size.width, middle.y - morning.size.height / 2f))
        }
    }
}
