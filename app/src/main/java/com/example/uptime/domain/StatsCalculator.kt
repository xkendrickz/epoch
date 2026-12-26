package com.example.uptime.domain

import java.util.concurrent.TimeUnit

object StatsCalculator {

    data class HomeStats(
        val col1Label: String,
        val col1Value: String,
        val col1Subtext: String,
        val col2Label: String,
        val col2Value: String,
        val col2Subtext: String,
        val col3Label: String,
        val col3Value: String,
        val col3Subtext: String,
        val summaryLine: String
    )

    fun fmtDur(ms: Long): String {
        val totalHours = TimeUnit.MILLISECONDS.toHours(ms)
        val days = totalHours / 24
        val hours = totalHours % 24
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60

        return when {
            totalHours >= 24 -> if (hours > 0) "${days}d ${hours}h" else "${days}d"
            totalHours >= 1  -> if (minutes > 0) "${totalHours}h ${minutes}m" else "${totalHours}h"
            else             -> "${minutes}m"
        }
    }

    /** [nowMs] is always the real time, so the weekly counts stay right while the timer is paused. */
    fun calculateHomeStats(state: TimerState, nowMs: Long): HomeStats? {
        if (!state.hasTimer) return null
        val finished = SessionCalculator.buildSessions(state, nowMs).dropLast(1)
        return calculateHomeStats(state.elapsedMs(nowMs), finished.map { it.durationMs }, state.events, nowMs)
    }

    fun calculateHomeStats(
        currentMs: Long,
        pastDurationsMs: List<Long>,
        events: List<TimerEvent> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): HomeStats {
        val isRecentRestart = currentMs < 3 * 3600 * 1000L && pastDurationsMs.isNotEmpty()

        // 1. Column 1 (Now / Last gap)
        val col1Label = if (isRecentRestart) "Last gap" else "Now"
        val col1Val = if (isRecentRestart) fmtDur(pastDurationsMs.last()) else fmtDur(currentMs)

        val totalPast = pastDurationsMs.size
        val medianMs = medianOf(pastDurationsMs)

        val col1Sub = if (medianMs != null) "typical ${fmtDur(medianMs)}" else "first session"

        // 2. Column 2 (Last 7 days)
        val (count7, countPrior7) = TrendAnalytics.calculate7DayCounts(events, nowMs)
        val col2Label = "Last 7 days"
        val col2Val = "$count7"
        val col2Sub = "previous $countPrior7"

        // 3. Column 3 (Weekly avg)
        val longTerm = TrendAnalytics.calculateLongTermTrend(events, nowMs)
        val col3Label = "Weekly avg"
        val col3Val = if (longTerm.has8WeeksData) "%.1f".format(longTerm.avgLast4Weeks) else "—"
        val col3Sub = if (longTerm.has8WeeksData) "before: %.1f".format(longTerm.avgPrior4Weeks) else "needs 8wk"

        // 4. Summary line
        val summaryLine = if (isRecentRestart) {
            val lastFinished = pastDurationsMs.last()
            val earlierGaps = pastDurationsMs.dropLast(1)
            val longerCount = earlierGaps.count { lastFinished > it }
            val earlierTotal = earlierGaps.size
            if (earlierTotal > 0) {
                "That gap was longer than $longerCount of your $earlierTotal earlier ones."
            } else {
                "That was your first finished gap."
            }
        } else {
            val longerCount = pastDurationsMs.count { currentMs > it }
            if (totalPast > 0) {
                "Longer than $longerCount of your $totalPast past gaps."
            } else {
                "First session in progress."
            }
        }

        return HomeStats(
            col1Label = col1Label,
            col1Value = col1Val,
            col1Subtext = col1Sub,
            col2Label = col2Label,
            col2Value = col2Val,
            col2Subtext = col2Sub,
            col3Label = col3Label,
            col3Value = col3Val,
            col3Subtext = col3Sub,
            summaryLine = summaryLine
        )
    }
}
