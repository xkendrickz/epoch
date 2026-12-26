package com.example.uptime

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.CombinedChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import java.time.DayOfWeek
import java.util.concurrent.TimeUnit

class ChartActivity : AppCompatActivity() {

    private data class Bucket(val label: String, val minMs: Long, val maxMs: Long)

    private var isMoreChartsExpanded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_chart)

        val rootView = findViewById<View>(R.id.rootView)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Back button
        findViewById<TextView>(R.id.tvBack).setOnClickListener { finish() }

        val prefsManager = PreferencesManager(this)
        val events = prefsManager.loadEvents().sortedBy { it.timestamp }

        if (events.isEmpty()) {
            findViewById<TextView>(R.id.tvChartEmpty).visibility = View.VISIBLE
            findViewById<CardView>(R.id.cardDirection).visibility = View.GONE
            findViewById<CardView>(R.id.cardGaps).visibility = View.GONE
            findViewById<CardView>(R.id.cardTiming).visibility = View.GONE
            findViewById<CardView>(R.id.cardMoreCharts).visibility = View.GONE
            return
        }

        val liveTotalPausedMs = prefsManager.loadTotalPausedMs()
        val livePausedAt = prefsManager.loadPausedAt()

        val report = InsightsCalculator.calculateReport(
            events = events,
            liveTotalPausedMs = liveTotalPausedMs,
            livePausedAt = livePausedAt
        )

        // Subtitle
        findViewById<TextView>(R.id.tvInsightsSubtitle).text = report.sinceDateLabel

        // 1. Direction Card
        setupDirectionCard(report.direction)

        // 2. Gaps Card
        setupGapsCard(report.gaps)

        // 3. Timing Card
        setupTimingCard(report.timing)

        // 4. More Charts Collapsible
        setupMoreCharts(events, liveTotalPausedMs, livePausedAt)
    }

    private fun setupDirectionCard(dir: InsightsCalculator.DirectionModel) {
        findViewById<TextView>(R.id.tvDirectionTakeaway).text = dir.takeawayText
        if (dir.hasEnoughData) {
            findViewById<TextView>(R.id.tvLast4Avg).text = "%.1f".format(dir.last4WeeksAvg)
            findViewById<TextView>(R.id.tvPrior4Avg).text = "%.1f".format(dir.prior4WeeksAvg)
        } else {
            findViewById<TextView>(R.id.tvLast4Avg).text = "—"
            findViewById<TextView>(R.id.tvPrior4Avg).text = "—"
        }

        val chart = findViewById<CombinedChart>(R.id.directionChart)
        val counts = dir.weeklyCounts.map { it.count }

        val barEntries = counts.mapIndexed { i, c -> BarEntry(i.toFloat(), c.toFloat()) }
        val accentColor = getColor(R.color.accent)

        // 3 Groups: earlier (0..3), prior 4 (4..7), last 4 (8..11)
        val barColors = counts.indices.map { i ->
            when {
                i >= 8 -> adjustAlpha(accentColor, 220) // bright last 4
                i >= 4 -> adjustAlpha(accentColor, 120) // medium prior 4
                else   -> adjustAlpha(accentColor, 50)  // dim earlier
            }
        }

        val barDataSet = BarDataSet(barEntries, "").apply {
            colors = barColors
            setDrawValues(false)
            highLightAlpha = 0
        }

        val barData = BarData(barDataSet).apply { barWidth = 0.55f }

        // Line data for step averages
        val lineEntries = mutableListOf<Entry>()
        lineEntries.add(Entry(3.5f, dir.prior4WeeksAvg.toFloat()))
        lineEntries.add(Entry(7.5f, dir.prior4WeeksAvg.toFloat()))

        val lineDataSet1 = LineDataSet(lineEntries, "").apply {
            color = getColor(R.color.text_hint)
            lineWidth = 2f
            setDrawCircles(false)
            setDrawValues(false)
            enableDashedLine(8f, 6f, 0f)
        }

        val lineEntries2 = mutableListOf<Entry>()
        lineEntries2.add(Entry(7.5f, dir.last4WeeksAvg.toFloat()))
        lineEntries2.add(Entry(11.5f, dir.last4WeeksAvg.toFloat()))

        val lineDataSet2 = LineDataSet(lineEntries2, "").apply {
            color = accentColor
            lineWidth = 2f
            setDrawCircles(false)
            setDrawValues(false)
            enableDashedLine(8f, 6f, 0f)
        }

        val lineData = LineData(lineDataSet1, lineDataSet2)

        val combinedData = CombinedData().apply {
            setData(barData)
            if (dir.hasEnoughData) {
                setData(lineData)
            }
        }

        with(chart) {
            data = combinedData
            setBackgroundColor(Color.TRANSPARENT)
            setDrawGridBackground(false)
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                valueFormatter = IndexAxisValueFormatter(dir.weeklyCounts.map { it.label })
                setDrawGridLines(false)
                textColor = getColor(R.color.text_hint)
                textSize = 9f
                granularity = 1f
                axisLineColor = getColor(R.color.text_hint)
            }
            axisLeft.apply {
                textColor = getColor(R.color.text_secondary)
                gridColor = getColor(R.color.surface_elevated)
                axisLineColor = getColor(R.color.text_hint)
                textSize = 10f
                granularity = 1f
                isGranularityEnabled = true
                axisMinimum = 0f
            }
            axisRight.isEnabled = false

            invalidate()
        }
    }

    private fun setupGapsCard(gaps: InsightsCalculator.GapsModel) {
        findViewById<TextView>(R.id.tvGapsTakeaway).text = gaps.takeawayText

        findViewById<TextView>(R.id.tvMedianGapVal).text = gaps.currentMedianGapMs?.let { StatsCalculator.fmtDur(it) } ?: "—"
        findViewById<TextView>(R.id.tvMedianGapSub).text = gaps.priorMedianGapMs?.let { "was " + StatsCalculator.fmtDur(it) } ?: "all time"

        findViewById<TextView>(R.id.tvLongestGapVal).text = StatsCalculator.fmtDur(gaps.longestGapMs)
        findViewById<TextView>(R.id.tvLongestGapSub).text = gaps.longestStartDateLabel

        findViewById<TextView>(R.id.tvCurrentGapVal).text = StatsCalculator.fmtDur(gaps.currentGapMs)

        // Odds Ladder Rows
        if (gaps.oddsRows.size >= 3) {
            val r1 = gaps.oddsRows[0]
            val r2 = gaps.oddsRows[1]
            val r3 = gaps.oddsRows[2]

            findViewById<TextView>(R.id.tvOddsCount1).text = "${r1.reachedCount} of ${r1.totalCount}"
            findViewById<TextView>(R.id.tvOddsCount2).text = "${r2.reachedCount} of ${r2.totalCount}"
            findViewById<TextView>(R.id.tvOddsCount3).text = "${r3.reachedCount} of ${r3.totalCount}"

            findViewById<TextView>(R.id.tvOddsCheck1).visibility = if (r1.isCurrentPast) View.VISIBLE else View.INVISIBLE
            findViewById<TextView>(R.id.tvOddsCheck2).visibility = if (r2.isCurrentPast) View.VISIBLE else View.INVISIBLE
            findViewById<TextView>(R.id.tvOddsCheck3).visibility = if (r3.isCurrentPast) View.VISIBLE else View.INVISIBLE

            val fill1 = findViewById<View>(R.id.oddsBarFill1)
            val fill2 = findViewById<View>(R.id.oddsBarFill2)
            val fill3 = findViewById<View>(R.id.oddsBarFill3)

            fun setFillRatio(view: View, reached: Int, total: Int) {
                val ratio = if (total > 0) (reached.toFloat() / total.toFloat()).coerceIn(0.05f, 1.0f) else 0.05f
                val trackView = view.parent as? View ?: return
                trackView.doOnLayout {
                    val trackPx = trackView.width
                    if (trackPx > 0) {
                        val fillPx = (trackPx * ratio).toInt()
                        view.layoutParams = FrameLayout.LayoutParams(fillPx, FrameLayout.LayoutParams.MATCH_PARENT)
                    }
                }
            }

            setFillRatio(fill1, r1.reachedCount, r1.totalCount)
            setFillRatio(fill2, r2.reachedCount, r2.totalCount)
            setFillRatio(fill3, r3.reachedCount, r3.totalCount)
        }
    }

    private fun setupTimingCard(timing: InsightsCalculator.TimingGridModel) {
        findViewById<TextView>(R.id.tvTimingTakeaway).text = timing.takeawayText

        val gridContainer = findViewById<LinearLayout>(R.id.gridContainer)
        gridContainer.removeAllViews()

        val times = listOf("Night (00-06)", "Morning (06-12)", "Afternoon (12-18)", "Evening (18-24)")
        val timeHeaders = listOf("DAY", "Night", "Morn.", "Aft.", "Eve.")

        // Header Row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 8)
        }
        timeHeaders.forEachIndexed { i, title ->
            val tv = TextView(this).apply {
                text = title
                textSize = 10f
                typeface = Typeface.DEFAULT
                setTextColor(getColor(R.color.text_hint))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, if (i == 0) 1.2f else 1f)
            }
            headerRow.addView(tv)
        }
        gridContainer.addView(headerRow)

        val dayLabels = mapOf(
            DayOfWeek.MONDAY to "Mon",
            DayOfWeek.TUESDAY to "Tue",
            DayOfWeek.WEDNESDAY to "Wed",
            DayOfWeek.THURSDAY to "Thu",
            DayOfWeek.FRIDAY to "Fri",
            DayOfWeek.SATURDAY to "Sat",
            DayOfWeek.SUNDAY to "Sun"
        )

        val accentColor = getColor(R.color.accent)

        DayOfWeek.entries.forEach { day ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 4, 0, 4)
            }
            val tvDay = TextView(this).apply {
                text = dayLabels[day]
                textSize = 11f
                typeface = Typeface.DEFAULT
                setTextColor(getColor(R.color.text_secondary))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
            }
            row.addView(tvDay)

            times.forEach { window ->
                val count = timing.gridCounts[day]?.get(window) ?: 0
                val tvCell = TextView(this).apply {
                    text = if (count > 0 || timing.hasEnoughData) "$count" else ""
                    textSize = 12f
                    typeface = Typeface.MONOSPACE
                    gravity = Gravity.CENTER
                    val cellPad = (6 * resources.displayMetrics.density).toInt()
                    setPadding(0, cellPad, 0, cellPad)

                    val maxC = timing.maxCellCount.coerceAtLeast(1)
                    val ratio = count.toFloat() / maxC.toFloat()

                    if (count > 0 && timing.hasEnoughData) {
                        val bgAlpha = (40 + 195 * ratio).toInt().coerceIn(40, 235)
                        val cellBg = adjustAlpha(accentColor, bgAlpha)
                        setBackgroundColor(cellBg)

                        val lightText = getColor(R.color.text_primary)
                        val darkText = getColor(R.color.bg_dark)
                        val cardBg = getColor(R.color.card_bg)
                        val blended = androidx.core.graphics.ColorUtils.compositeColors(cellBg, cardBg)
                        val lightContrast = androidx.core.graphics.ColorUtils.calculateContrast(lightText, blended)
                        val darkContrast = androidx.core.graphics.ColorUtils.calculateContrast(darkText, blended)

                        setTextColor(if (darkContrast > lightContrast) darkText else lightText)
                        setTypeface(typeface, Typeface.BOLD)
                    } else {
                        setBackgroundColor(getColor(R.color.surface_elevated))
                        setTextColor(getColor(R.color.text_hint))
                    }

                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    lp.setMargins(2, 2, 2, 2)
                    layoutParams = lp
                }
                row.addView(tvCell)
            }
            gridContainer.addView(row)
        }
    }

    private fun setupMoreCharts(events: List<TimerEvent>, liveTotalPausedMs: Long, livePausedAt: Long) {
        val btnToggle = findViewById<View>(R.id.btnToggleMoreCharts)
        val container = findViewById<View>(R.id.moreChartsContainer)
        val ivExpand = findViewById<ImageView>(R.id.ivExpandMoreCharts)

        btnToggle.setOnClickListener {
            isMoreChartsExpanded = !isMoreChartsExpanded
            container.visibility = if (isMoreChartsExpanded) View.VISIBLE else View.GONE
            ivExpand.rotation = if (isMoreChartsExpanded) 270f else 90f
        }

        val sessions = SessionCalculator.buildSessions(events, liveTotalPausedMs, livePausedAt)
        val finished = sessions.dropLast(1)

        setupBarChart(sessions)
        setupSpreadChart(finished)
    }

    private fun setupBarChart(sessions: List<Session>) {
        val chart = findViewById<BarChart>(R.id.barChart)

        val maxMs = sessions.maxOfOrNull { it.durationMs } ?: 0L
        val (scaledUnit, yValueFormatter, yAxisGranularity) = when {
            maxMs < 2 * 3600 * 1000L -> Triple(
                60000f,
                object : ValueFormatter() { override fun getFormattedValue(v: Float) = "${v.toInt()}m" },
                1f
            )
            maxMs < 48 * 3600 * 1000L -> Triple(
                3600000f,
                object : ValueFormatter() { override fun getFormattedValue(v: Float) = if (v % 1f == 0f) "${v.toInt()}h" else "%.1fh".format(v) },
                0.5f
            )
            else -> Triple(
                86400000f,
                object : ValueFormatter() { override fun getFormattedValue(v: Float) = if (v % 1f == 0f) "${v.toInt()}d" else "%.1fd".format(v) },
                0.5f
            )
        }

        val entries = sessions.map { s ->
            BarEntry(s.index.toFloat(), (s.durationMs / scaledUnit).coerceAtLeast(0.05f))
        }

        val accentColor = getColor(R.color.accent)
        val dimColor = adjustAlpha(accentColor, 90)

        val dataSet = BarDataSet(entries, "").apply {
            colors = entries.map { dimColor }
            setDrawValues(false)
            highLightAlpha = 0
        }

        with(chart) {
            data = BarData(dataSet).apply { barWidth = 0.65f }
            setBackgroundColor(Color.TRANSPARENT)
            setDrawGridBackground(false)
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                valueFormatter = IndexAxisValueFormatter(sessions.map { it.shortLabel })
                setDrawGridLines(false)
                textColor = getColor(R.color.text_secondary)
                textSize = 10f
                granularity = 1f
                axisLineColor = getColor(R.color.text_hint)
            }
            axisLeft.apply {
                textColor = getColor(R.color.text_secondary)
                gridColor = getColor(R.color.surface_elevated)
                axisLineColor = getColor(R.color.text_hint)
                textSize = 10f
                valueFormatter = yValueFormatter
                granularity = yAxisGranularity
                isGranularityEnabled = true
            }
            axisRight.isEnabled = false

            invalidate()
        }
    }

    private fun setupSpreadChart(sessions: List<Session>) {
        val chart = findViewById<BarChart>(R.id.spreadChart)

        if (sessions.isEmpty()) {
            return
        }

        val day = TimeUnit.DAYS.toMillis(1)
        val buckets = listOf(
            Bucket("<1d",   0L,      day),
            Bucket("1-7d",  day,     day * 7),
            Bucket("1-4wk", day * 7, day * 28),
            Bucket("4wk+",  day * 28, Long.MAX_VALUE)
        )
        val counts = buckets.map { b -> sessions.count { it.durationMs >= b.minMs && it.durationMs < b.maxMs } }
        val entries = counts.mapIndexed { i, c -> BarEntry(i.toFloat(), c.toFloat()) }

        val barColor = adjustAlpha(getColor(R.color.accent), 140)
        val dataSet = BarDataSet(entries, "").apply {
            color = barColor
            setDrawValues(true)
            valueTextColor = getColor(R.color.text_secondary)
            valueTextSize = 11f
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(v: Float) = if (v <= 0f) "" else "${v.toInt()}"
            }
        }

        with(chart) {
            data = BarData(dataSet).apply { barWidth = 0.5f }
            setBackgroundColor(Color.TRANSPARENT)
            setDrawGridBackground(false)
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                valueFormatter = IndexAxisValueFormatter(buckets.map { it.label })
                setDrawGridLines(false)
                textColor = getColor(R.color.text_secondary)
                textSize = 11f
                granularity = 1f
                axisLineColor = getColor(R.color.text_hint)
                labelCount = buckets.size
            }
            axisLeft.apply {
                textColor = getColor(R.color.text_secondary)
                gridColor = getColor(R.color.surface_elevated)
                axisLineColor = getColor(R.color.text_hint)
                textSize = 10f
                granularity = 1f
                isGranularityEnabled = true
                axisMinimum = 0f
            }
            axisRight.isEnabled = false

            invalidate()
        }
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int {
        val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
        return Color.argb(alpha, r, g, b)
    }
}
