package com.example.uptime.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.example.uptime.ui.ClockUiState
import com.example.uptime.ui.theme.AppTheme
import com.example.uptime.ui.theme.AppType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The drawing is laid out on a square of this many units and scaled to fit. */
private const val UNITS = 350f
private const val RING_RADIUS = 140f
private const val RING_WIDTH = 12f

/** Clockwise degrees from the top, as on a clock. */
internal fun Offset.onCircle(degrees: Float, radius: Float): Offset {
    val radians = Math.toRadians(degrees - 90.0)
    return this + Offset((radius * cos(radians)).toFloat(), (radius * sin(radians)).toFloat())
}

/**
 * A 24-hour dial with noon at the top. The arc runs from the latest restart to now, and the short
 * marks inside the ring are earlier restarts.
 */
@Composable
fun Dial(clock: () -> ClockUiState, pastAngles: List<Float>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        val unit = maxWidth / UNITS
        DialFace(pastAngles)
        DialHand(clock)
        DialText(clock, unit)
    }
}

/** Only drawn again when a restart is added, moved or deleted. */
@Composable
private fun DialFace(pastAngles: List<Float>) {
    val colors = AppTheme.colors
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Spacer(Modifier.fillMaxSize().drawWithCache {
        val unit = size.width / UNITS
        val center = size.center
        val style = AppType.dial.copy(fontSize = with(density) { (14f * unit).toSp() }, color = colors.ink)
        val hours = listOf(90f to "18", 180f to "0", 270f to "6").map { (angle, text) -> angle to measurer.measure(text, style) }
        val noonMark = Path().apply {
            moveTo(center.x - 8 * unit, center.y - 172 * unit)
            lineTo(center.x + 8 * unit, center.y - 172 * unit)
            lineTo(center.x, center.y - 156 * unit)
            close()
        }
        fun mark(degrees: Float, from: Float, to: Float) =
            center.onCircle(degrees, from * unit) to center.onCircle(degrees, to * unit)
        val hourMarks = (1..23).filter { it % 6 != 0 }.map { mark(it * 15f, 156f, 162f) }
        val pastMarks = pastAngles.map { mark(it, 120f, 130f) }

        onDrawBehind {
            drawPath(noonMark, colors.ink)
            hourMarks.forEach { (from, to) -> drawLine(colors.ink, from, to, 1.5f * unit) }
            pastMarks.forEach { (from, to) -> drawLine(colors.inkSoft, from, to, 1.5f * unit) }
            hours.forEach { (angle, text) ->
                val at = center.onCircle(angle, 166f * unit)
                drawText(text, topLeft = at - Offset(text.size.width / 2f, text.size.height / 2f))
            }
        }
    })
}

@Composable
private fun DialHand(clock: () -> ClockUiState) {
    val colors = AppTheme.colors
    val time = clock()
    val target = time.startAngle?.let { (time.nowAngle - it + 360f) % 360f } ?: 0f
    val shown = remember { Animatable(target) }
    LaunchedEffect(target) {
        // A restart or an undo sweeps the arc. A passing minute moves it too little to animate.
        if (abs(target - shown.value) > 2f) shown.animateTo(target, tween(450)) else shown.snapTo(target)
    }

    Spacer(Modifier.fillMaxSize().drawBehind {
        val unit = size.width / UNITS
        val radius = RING_RADIUS * unit
        val ring = Stroke(RING_WIDTH * unit)
        drawCircle(if (time.days > 0) colors.dim else colors.ring, radius, style = ring)
        if (time.startAngle != null) {
            val sweep = shown.value
            val start = time.nowAngle - sweep
            drawArc(
                colors.main,
                startAngle = start - 90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = center - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
                style = ring
            )
            val startPoint = center.onCircle(start, radius)
            drawCircle(colors.background, 9 * unit, startPoint)
            drawCircle(colors.main, 9 * unit, startPoint, style = Stroke(5 * unit))
        }
        drawLine(
            colors.hand,
            center.onCircle(time.nowAngle, 122 * unit),
            center.onCircle(time.nowAngle, 164 * unit),
            strokeWidth = 5 * unit,
            cap = StrokeCap.Round
        )
    })
}

/** Sized with the dial and not with the phone's text size, because it already fills the dial. */
@Composable
private fun DialText(clock: () -> ClockUiState, unit: Dp) {
    val time = clock()
    val density = LocalDensity.current
    fun units(value: Float) = with(density) { (unit * value).toSp() }
    val big = when {
        time.big.length <= 3 -> 108f
        time.big.length == 4 -> 90f
        else -> 72f
    }
    Box(Modifier.clearAndSetSemantics { contentDescription = "${time.big} ${time.small}" }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(time.big, style = AppType.dialBig.copy(fontSize = units(big), lineHeight = units(big * 0.95f)), maxLines = 1)
            Text(time.small, style = AppType.dial.copy(fontSize = units(34f), lineHeight = units(40f)), maxLines = 1)
        }
    }
}
