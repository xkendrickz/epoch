package com.example.uptime.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uptime.ui.theme.AppTheme
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Immutable
data class Bar(val label: String, val value: Float, val color: Color)

/** A dashed level across the bars from index [from] to [to]. */
@Immutable
data class Level(val from: Int, val to: Int, val value: Float, val color: Color)

/** A bar chart with a value axis on the left. Skips labels that wouldn't fit. */
@Composable
fun BarChart(
    description: String,
    bars: List<Bar>,
    modifier: Modifier = Modifier,
    barWidth: Float = 0.6f,
    levels: List<Level> = emptyList(),
    smallestStep: Float = 1f,
    axisText: (Float) -> String = { it.toInt().toString() },
    valueText: ((Float) -> String)? = null
) {
    val colors = AppTheme.colors
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = colors.textSecondary, fontSize = 10.sp)

    Spacer(modifier.fillMaxWidth().semantics { contentDescription = description }.drawWithCache {
        val gap = 6.dp.toPx()
        val highest = maxOf(bars.maxOfOrNull { it.value } ?: 0f, levels.maxOfOrNull { it.value } ?: 0f)
        val step = axisStep(highest, smallestStep)
        val steps = ceil(highest / step).toInt().coerceAtLeast(1)
        val top = step * steps
        val ticks = (0..steps).map { it * step to measurer.measure(axisText(it * step), style) }
        val names = bars.map { measurer.measure(it.label, style) }
        val values = bars.map { bar -> valueText?.let { measurer.measure(it(bar.value), style) } }

        val left = ticks.maxOf { it.second.size.width } + gap
        val above = (values.firstNotNullOfOrNull { it }?.size?.height ?: ticks[0].second.size.height) + gap
        val bottom = size.height - (names.maxOfOrNull { it.size.height } ?: 0) - gap
        val slot = (size.width - left) / bars.size.coerceAtLeast(1)
        val labelEvery = ceil(((names.maxOfOrNull { it.size.width } ?: 0) + gap) / slot).toInt().coerceAtLeast(1)
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        fun y(value: Float) = bottom - (bottom - above) * value / top

        onDrawBehind {
            ticks.forEach { (value, text) ->
                val line = y(value)
                drawLine(colors.surfaceElevated, Offset(left, line), Offset(size.width, line), 1.dp.toPx())
                drawText(text, topLeft = Offset(left - gap - text.size.width, line - text.size.height / 2f))
            }
            bars.forEachIndexed { i, bar ->
                val center = left + slot * (i + 0.5f)
                val barTop = y(bar.value)
                drawRect(
                    bar.color,
                    Offset(center - slot * barWidth / 2, barTop),
                    Size(slot * barWidth, bottom - barTop)
                )
                values[i]?.let { drawText(it, topLeft = Offset(center - it.size.width / 2f, barTop - it.size.height)) }
                if (i % labelEvery == 0) {
                    val name = names[i]
                    val x = (center - name.size.width / 2f).coerceIn(0f, size.width - name.size.width)
                    drawText(name, topLeft = Offset(x, bottom + gap))
                }
            }
            levels.forEach {
                val line = y(it.value)
                drawLine(
                    it.color,
                    Offset(left + slot * it.from, line),
                    Offset(left + slot * (it.to + 1), line),
                    2.dp.toPx(),
                    pathEffect = dash
                )
            }
        }
    })
}

private const val MOST_STEPS = 4

/** The smallest round step (1, 2 or 5 times a power of ten) that reaches [max] in at most [MOST_STEPS] steps. */
internal fun axisStep(max: Float, smallest: Float): Float {
    val needed = (max / MOST_STEPS).coerceAtLeast(smallest)
    val magnitude = 10f.pow(floor(log10(needed)))
    return listOf(1f, 2f, 5f, 10f).map { it * magnitude }.first { it >= needed * 0.999f }
}
