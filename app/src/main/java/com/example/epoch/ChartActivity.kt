package com.example.epoch

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class ChartActivity : AppCompatActivity() {

    // ── Session model ──────────────────────────────────────────────────────
    private data class Session(
        val index: Int,
        val shortLabel: String,   // "05 Jan"
        val fullLabel: String,    // "05 Jan 2026 · 14:32"
        val durationMs: Long,
        val startMs: Long,
        val type: TimerEvent.EventType
    )

    private val shortFmt = DateTimeFormatter.ofPattern("dd MMM")
    private val fullFmt  = DateTimeFormatter.ofPattern("dd MMM yyyy  ·  HH:mm")

    // Detail card views
    private lateinit var detailCard: CardView
    private lateinit var tvDetailDate: TextView
    private lateinit var tvDetailDuration: TextView
    private lateinit var tvDetailType: TextView
    private lateinit var tvDetailCumulative: TextView
    private lateinit var tvDetailHint: TextView
    private lateinit var tvBarHint: TextView
    private lateinit var tvLineHint: TextView

    // Sessions list (shared by both charts)
    private var sessions = listOf<Session>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chart)

        // Back button
        findViewById<TextView>(R.id.tvBack).setOnClickListener { finish() }

        // Bind detail card
        detailCard       = findViewById(R.id.detailCard)
        tvDetailDate     = findViewById(R.id.tvDetailDate)
        tvDetailDuration = findViewById(R.id.tvDetailDuration)
        tvDetailType     = findViewById(R.id.tvDetailType)
        tvDetailCumulative = findViewById(R.id.tvDetailCumulative)
        tvDetailHint     = findViewById(R.id.tvDetailHint)
        tvBarHint        = findViewById(R.id.tvBarHint)
        tvLineHint       = findViewById(R.id.tvLineHint)

        // Dismiss detail card on tap
        detailCard.setOnClickListener { hideDetail() }

        val events = PreferencesManager(this).loadEvents().sortedBy { it.timestamp }

        if (events.isEmpty()) {
            findViewById<TextView>(R.id.tvChartEmpty).visibility = View.VISIBLE
            detailCard.visibility = View.GONE
            return
        }

        // Build sessions
        sessions = events.mapIndexed { i, event ->
            val endMs = if (i < events.lastIndex) events[i + 1].timestamp
                        else System.currentTimeMillis()
            val ldt   = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), ZoneId.systemDefault())
            Session(
                index     = i,
                shortLabel = shortFmt.format(ldt),
                fullLabel  = fullFmt.format(ldt),
                durationMs = endMs - event.timestamp,
                startMs    = event.timestamp,
                type       = event.type
            )
        }

        setupBarChart(sessions)
        setupLineChart(sessions)
        populateSummary(sessions)

        // Show hints when there are enough sessions to scroll
        if (sessions.size > WINDOW) {
            tvBarHint.visibility  = View.VISIBLE
            tvLineHint.visibility = View.VISIBLE
        }
    }

    // ── Bar chart ──────────────────────────────────────────────────────────
    private fun setupBarChart(sessions: List<Session>) {
        val chart = findViewById<BarChart>(R.id.barChart)

        val entries = sessions.map { s ->
            // Use hours as Y, min 0.05 so zero-width bars still show
            BarEntry(s.index.toFloat(),
                     TimeUnit.MILLISECONDS.toMinutes(s.durationMs).toFloat().coerceAtLeast(1f))
        }

        val accentColor   = getColor(R.color.accent)
        val selectedColor = getColor(R.color.accent)
        val dimColor      = adjustAlpha(accentColor, 90)

        val dataSet = BarDataSet(entries, "").apply {
            colors          = entries.map { dimColor }   // all dim initially
            setDrawValues(false)                         // NO cramped labels — shown in detail card
            highLightAlpha  = 0                          // we handle highlight ourselves
        }

        with(chart) {
            data = BarData(dataSet).apply { barWidth = 0.65f }
            setBackgroundColor(Color.TRANSPARENT)
            setDrawGridBackground(false)
            description.isEnabled = false
            legend.isEnabled      = false
            setTouchEnabled(true)
            setPinchZoom(false)
            setScaleEnabled(false)
            isDragEnabled = true
            setExtraOffsets(8f, 16f, 8f, 12f)

            // Show a window of bars; user drags to see more
            setVisibleXRangeMaximum(WINDOW.toFloat())
            // Start at the most recent data
            moveViewToX(entries.size.toFloat())

            xAxis.apply {
                position           = XAxis.XAxisPosition.BOTTOM
                valueFormatter     = IndexAxisValueFormatter(sessions.map { it.shortLabel })
                setDrawGridLines(false)
                textColor          = getColor(R.color.text_secondary)
                textSize           = 10f
                granularity        = 1f
                labelRotationAngle = -35f
                axisLineColor      = getColor(R.color.text_hint)
                labelCount         = WINDOW
            }
            axisLeft.apply {
                textColor     = getColor(R.color.text_secondary)
                gridColor     = getColor(R.color.surface_elevated)
                axisLineColor = getColor(R.color.text_hint)
                textSize      = 10f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(v: Float) =
                        if (v >= 60f) "${"%.0f".format(v/60f)}h" else "${v.toInt()}m"
                }
            }
            axisRight.isEnabled = false

            // Tap handler
            setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry, h: Highlight) {
                    val idx = e.x.toInt().coerceIn(0, sessions.lastIndex)
                    val s   = sessions[idx]

                    // Highlight selected bar, dim the rest
                    dataSet.colors = entries.map { entry ->
                        if (entry.x == e.x) accentColor else dimColor
                    }
                    dataSet.notifyDataSetChanged()
                    chart.data.notifyDataChanged()
                    chart.invalidate()

                    // Cumulative up to this session
                    val cumMs = sessions.take(idx + 1).sumOf { it.durationMs }
                    showDetail(s, cumMs, isBar = true)
                }
                override fun onNothingSelected() {
                    // Reset all bars to dim
                    dataSet.colors = entries.map { dimColor }
                    dataSet.notifyDataSetChanged()
                    chart.data.notifyDataChanged()
                    chart.invalidate()
                    hideDetail()
                }
            })

            animateY(800, Easing.EaseInOutQuad)
            invalidate()
        }
    }

    // ── Line chart ─────────────────────────────────────────────────────────
    private fun setupLineChart(sessions: List<Session>) {
        val chart      = findViewById<LineChart>(R.id.lineChart)
        val accentColor = getColor(R.color.accent)

        var cumulativeMin = 0f
        val entries = sessions.map { s ->
            cumulativeMin += TimeUnit.MILLISECONDS.toMinutes(s.durationMs)
            Entry(s.index.toFloat(), cumulativeMin)
        }

        val dataSet = LineDataSet(entries, "").apply {
            color          = accentColor
            setCircleColor(accentColor)
            circleRadius   = 5f
            circleHoleRadius = 2.5f
            circleHoleColor  = getColor(R.color.card_bg)
            lineWidth      = 2.5f
            setDrawFilled(true)
            fillColor      = accentColor
            fillAlpha      = 30
            setDrawValues(false)
            mode           = LineDataSet.Mode.CUBIC_BEZIER
            highLightColor = getColor(R.color.accent)
            highlightLineWidth = 2f
        }

        with(chart) {
            data = LineData(dataSet)
            setBackgroundColor(Color.TRANSPARENT)
            setDrawGridBackground(false)
            description.isEnabled = false
            legend.isEnabled      = false
            setTouchEnabled(true)
            setPinchZoom(true)   // pinch zoom on line chart
            isDragEnabled = true
            setExtraOffsets(8f, 16f, 8f, 12f)

            setVisibleXRangeMaximum(WINDOW.toFloat())
            moveViewToX(entries.size.toFloat())

            xAxis.apply {
                position           = XAxis.XAxisPosition.BOTTOM
                valueFormatter     = IndexAxisValueFormatter(sessions.map { it.shortLabel })
                setDrawGridLines(false)
                textColor          = getColor(R.color.text_secondary)
                textSize           = 10f
                granularity        = 1f
                labelRotationAngle = -35f
                axisLineColor      = getColor(R.color.text_hint)
                labelCount         = WINDOW
            }
            axisLeft.apply {
                textColor     = getColor(R.color.text_secondary)
                gridColor     = getColor(R.color.surface_elevated)
                axisLineColor = getColor(R.color.text_hint)
                textSize      = 10f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(v: Float) =
                        if (v >= 60f) "${"%.0f".format(v/60f)}h" else "${v.toInt()}m"
                }
            }
            axisRight.isEnabled = false

            setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry, h: Highlight) {
                    val idx = e.x.toInt().coerceIn(0, sessions.lastIndex)
                    val s   = sessions[idx]
                    val cumMs = sessions.take(idx + 1).sumOf { it.durationMs }
                    showDetail(s, cumMs, isBar = false)
                }
                override fun onNothingSelected() = hideDetail()
            })

            animateX(800, Easing.EaseInOutQuad)
            invalidate()
        }
    }

    // ── Detail card ─────────────────────────────────────────────────────────
    private fun showDetail(s: Session, cumulativeMs: Long, isBar: Boolean) {
        tvDetailDate.text     = s.fullLabel
        tvDetailType.text     = when (s.type) {
            TimerEvent.EventType.STARTED   -> "🟢 First start"
            TimerEvent.EventType.RESTARTED -> "🔄 Restarted"
        }
        tvDetailDuration.text  = "Session  ·  ${fmtDur(s.durationMs)}"
        tvDetailCumulative.text = "Cumulative  ·  ${fmtDur(cumulativeMs)}"
        tvDetailHint.text = if (isBar) "Tap elsewhere to dismiss" else "Tap card to dismiss"

        if (detailCard.visibility != View.VISIBLE) {
            detailCard.visibility  = View.VISIBLE
            detailCard.alpha       = 0f
            detailCard.scaleX      = 0.92f
            detailCard.scaleY      = 0.92f
            detailCard.animate()
                .alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(220)
                .setInterpolator(OvershootInterpolator(1.8f))
                .start()
        }
    }

    private fun hideDetail() {
        if (detailCard.visibility == View.VISIBLE) {
            detailCard.animate()
                .alpha(0f).scaleX(0.92f).scaleY(0.92f)
                .setDuration(180)
                .withEndAction { detailCard.visibility = View.GONE }
                .start()
        }
    }

    // ── Summary stats ───────────────────────────────────────────────────────
    private fun populateSummary(sessions: List<Session>) {
        val totalMs   = sessions.sumOf { it.durationMs }
        val longestMs = sessions.maxOf  { it.durationMs }
        val avgMs     = totalMs / sessions.size

        findViewById<TextView>(R.id.tvStatSessions).text = "${sessions.size}"
        findViewById<TextView>(R.id.tvStatTotal).text    = fmtDur(totalMs)
        findViewById<TextView>(R.id.tvStatLongest).text  = fmtDur(longestMs)
        findViewById<TextView>(R.id.tvStatAvg).text      = fmtDur(avgMs)
    }

    // ── Helpers ─────────────────────────────────────────────────────────────
    private fun fmtDur(ms: Long): String {
        val d = TimeUnit.MILLISECONDS.toDays(ms)
        val h = TimeUnit.MILLISECONDS.toHours(ms) % 24
        val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        return when {
            d > 0  -> "${d}d ${h}h"
            h > 0  -> "${h}h ${m}m"
            else   -> "${m}m"
        }
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int {
        val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
        return Color.argb(alpha, r, g, b)
    }

    companion object {
        private const val WINDOW = 8   // bars visible at once before scrolling kicks in
    }
}
