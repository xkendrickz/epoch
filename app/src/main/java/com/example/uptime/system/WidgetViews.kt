package com.example.uptime.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import com.example.uptime.R
import com.example.uptime.domain.TimeFormatter
import com.example.uptime.domain.TimerState
import com.example.uptime.domain.WidgetClock
import kotlin.math.cos
import kotlin.math.sin

/** Builds what each widget shows. Colors come from the layouts, so they follow light and dark. */
class WidgetViews(
    private val context: Context,
    private val state: TimerState,
    private val nowMs: Long,
    private val canUndo: Boolean
) {
    private val elapsed = state.elapsedMs(nowMs)
    private val isCounting = state.hasTimer && !state.isPaused && elapsed < WidgetClock.DAY_MS

    fun wide() = RemoteViews(context.packageName, R.layout.widget_wide).apply {
        showTime(R.id.time, TimeFormatter.duration(elapsed))
        val latest = state.events.lastOrNull()
        setTextViewText(
            R.id.since,
            when {
                latest == null -> context.getString(R.string.widget_not_started)
                state.isPaused -> context.getString(R.string.paused)
                canUndo -> "Restarted at ${TimeFormatter.clock(latest.timestamp)}"
                else -> "Since ${TimeFormatter.dayAndClock(latest.timestamp)}"
            }
        )
        showButton()
        setOnClickPendingIntent(android.R.id.background, OutsideApp.openApp(context))
    }

    fun button() = RemoteViews(context.packageName, R.layout.widget_button).apply { showButton() }

    fun dial() = RemoteViews(context.packageName, R.layout.widget_dial).apply {
        val hours = elapsed / 3_600_000
        val hasDays = hours >= 24
        showTime(R.id.days, if (hasDays) "${hours / 24}d" else TimeFormatter.duration(elapsed))
        setTextViewText(R.id.hours, "${hours % 24}h")
        setViewVisibility(R.id.hours, if (hasDays) View.VISIBLE else View.GONE)

        val nowAngle = TimeFormatter.dialAngle(state.countedUntil(nowMs))
        val startAngle = state.effectiveStart?.let(TimeFormatter::dialAngle) ?: nowAngle
        val sweep = (nowAngle - startAngle + 360f) % 360f
        setImageViewBitmap(if (hasDays) R.id.ring_past_day else R.id.ring, layer { circle(RING_RADIUS) })
        setViewVisibility(R.id.ring_past_day, if (hasDays) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.ring, if (hasDays) View.GONE else View.VISIBLE)
        setImageViewBitmap(R.id.arc, layer { arc(startAngle, sweep) })
        setImageViewBitmap(R.id.noon, layer { noonMark() })
        setImageViewBitmap(R.id.hand, layer { hand(nowAngle) })
        setContentDescription(android.R.id.background, TimeFormatter.duration(elapsed))
        setOnClickPendingIntent(android.R.id.background, OutsideApp.openApp(context))
    }

    /** During the first day Android counts by itself. After that, or while paused, it is plain text. */
    private fun RemoteViews.showTime(textId: Int, text: String) {
        setTextViewText(textId, text)
        setViewVisibility(textId, if (isCounting) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.counter, if (isCounting) View.VISIBLE else View.GONE)
        setChronometer(R.id.counter, SystemClock.elapsedRealtime() - elapsed, null, isCounting)
    }

    private fun RemoteViews.showButton() {
        setViewVisibility(R.id.undo, if (canUndo) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.restart, if (canUndo) View.GONE else View.VISIBLE)
        setTextViewText(R.id.restart, context.getString(if (state.hasTimer) R.string.restart else R.string.start))
        setOnClickPendingIntent(R.id.undo, ActionReceiver.intent(context, ActionReceiver.UNDO))
        setOnClickPendingIntent(R.id.restart, ActionReceiver.intent(context, ActionReceiver.RESTART))
    }

    /** One part of the dial as a mask. The layout gives it its color. */
    private fun layer(draw: Canvas.() -> Unit): Bitmap =
        createBitmap(DIAL_PIXELS, DIAL_PIXELS, Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply {
                translate(DIAL_PIXELS / 2f, DIAL_PIXELS / 2f)
                scale(DIAL_PIXELS / DIAL_UNITS, DIAL_PIXELS / DIAL_UNITS)
                draw()
            }
        }

    private fun stroke(width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = if (width == HAND_WIDTH) Paint.Cap.ROUND else Paint.Cap.BUTT
    }

    private fun Canvas.circle(radius: Float) = drawCircle(0f, 0f, radius, stroke(RING_WIDTH))

    private fun Canvas.arc(start: Float, sweep: Float) =
        drawArc(-RING_RADIUS, -RING_RADIUS, RING_RADIUS, RING_RADIUS, start - 90f, sweep, false, stroke(RING_WIDTH))

    private fun Canvas.hand(angle: Float) {
        val radians = Math.toRadians(angle - 90.0)
        val x = cos(radians).toFloat()
        val y = sin(radians).toFloat()
        drawLine(x * 54, y * 54, x * 74, y * 74, stroke(HAND_WIDTH))
    }

    private fun Canvas.noonMark() {
        val mark = Path().apply {
            moveTo(-6f, -80f)
            lineTo(6f, -80f)
            lineTo(0f, -71f)
            close()
        }
        drawPath(mark, Paint(Paint.ANTI_ALIAS_FLAG))
    }

    private companion object {
        const val DIAL_PIXELS = 360
        const val DIAL_UNITS = 160f
        const val RING_RADIUS = 64f
        const val RING_WIDTH = 8f
        const val HAND_WIDTH = 5f
    }
}
