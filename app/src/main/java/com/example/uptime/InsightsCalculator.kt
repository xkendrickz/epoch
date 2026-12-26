package com.example.uptime

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object InsightsCalculator {

    private val dateFmt = DateTimeFormatter.ofPattern("d MMM")

    data class DirectionModel(
        val takeawayText: String,
        val last4WeeksAvg: Double,
        val prior4WeeksAvg: Double,
        val weeklyCounts: List<TrendAnalytics.WeeklyCount>,
        val hasEnoughData: Boolean
    )

    data class OddsLadderRow(
        val label: String,
        val reachedCount: Int,
        val totalCount: Int,
        val isCurrentPast: Boolean
    )

    data class GapsModel(
        val takeawayText: String,
        val currentMedianGapMs: Long?,
        val priorMedianGapMs: Long?,
        val longestGapMs: Long,
        val longestStartDateLabel: String,
        val currentGapMs: Long,
        val oddsRows: List<OddsLadderRow>
    )

    data class TimingGridModel(
        val totalCount: Int,
        val hasEnoughData: Boolean,
        val takeawayText: String,
        val gridCounts: Map<DayOfWeek, Map<String, Int>>,
        val maxCellCount: Int
    )

    data class InsightsReport(
        val totalEvents: Int,
        val sinceDateLabel: String,
        val direction: DirectionModel,
        val gaps: GapsModel,
        val timing: TimingGridModel
    )

    fun calculateReport(
        events: List<TimerEvent>,
        liveTotalPausedMs: Long = 0L,
        livePausedAt: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ): InsightsReport {
        val sortedEvents = events.sortedBy { it.timestamp }
        val restarts = sortedEvents.filter { it.type == TimerEvent.EventType.RESTARTED }
        val totalCount = restarts.size

        val earliestMs = sortedEvents.firstOrNull()?.timestamp ?: nowMs
        val earliestLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(earliestMs), ZoneId.systemDefault())
        val sinceLabel = if (sortedEvents.isNotEmpty()) {
            "$totalCount event${if (totalCount == 1) "" else "s"} since ${dateFmt.format(earliestLdt)}"
        } else {
            "No events recorded"
        }

        // Sessions
        val sessions = SessionCalculator.buildSessions(sortedEvents, liveTotalPausedMs, livePausedAt, nowMs)
        val finishedSessions = sessions.dropLast(1)
        val currentSession = sessions.lastOrNull()
        val currentGapMs = currentSession?.durationMs ?: 0L

        // 1. Direction Model
        val weeklyCounts = TrendAnalytics.calculateWeeklyCounts(sortedEvents, numWeeks = 12, nowMs = nowMs)
        val last4Avg = weeklyCounts.takeLast(4).map { it.count }.average()
        val prior4Avg = weeklyCounts.dropLast(4).takeLast(4).map { it.count }.average()
        val longTerm = TrendAnalytics.calculateLongTermTrend(sortedEvents, nowMs)

        val directionTakeaway = if (longTerm.has8WeeksData && prior4Avg > 0) {
            val pctChange = Math.round(((last4Avg - prior4Avg) / prior4Avg) * 100).toInt()
            when {
                pctChange < 0 -> "About ${Math.abs(pctChange)}% fewer events per week than the 4 weeks before."
                pctChange > 0 -> "About $pctChange% more events per week than the 4 weeks before."
                else          -> "Same average per week as the 4 weeks before."
            }
        } else if (longTerm.has8WeeksData) {
            "Averaging ${"%.1f".format(last4Avg)} events per week in recent weeks."
        } else {
            "Weekly averages will appear as more history builds up."
        }

        val directionModel = DirectionModel(
            takeawayText = directionTakeaway,
            last4WeeksAvg = last4Avg,
            prior4WeeksAvg = prior4Avg,
            weeklyCounts = weeklyCounts,
            hasEnoughData = longTerm.has8WeeksData
        )

        // 2. Gaps Model
        val twentyEightDaysMs = 28L * 24 * 3600 * 1000L
        val recentGaps = finishedSessions.filter { it.endMs >= nowMs - twentyEightDaysMs }.map { it.durationMs }
        val priorGaps = finishedSessions.filter { it.endMs < nowMs - twentyEightDaysMs && it.endMs >= nowMs - 2 * twentyEightDaysMs }.map { it.durationMs }

        fun medianOf(list: List<Long>): Long? {
            if (list.isEmpty()) return null
            val s = list.sorted()
            val sz = s.size
            return if (sz % 2 == 1) s[sz / 2] else (s[sz / 2 - 1] + s[sz / 2]) / 2
        }

        val (currentMedian, priorMedian) = if (recentGaps.size >= 4 && priorGaps.size >= 4) {
            Pair(medianOf(recentGaps), medianOf(priorGaps))
        } else {
            val fallback = if (recentGaps.size >= 4) medianOf(recentGaps) else medianOf(finishedSessions.map { it.durationMs })
            Pair(fallback, null)
        }

        val longestSession = sessions.maxByOrNull { it.durationMs }
        val longestMs = longestSession?.durationMs ?: 0L
        val longestDateLabel = longestSession?.let {
            val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(it.startMs), ZoneId.systemDefault())
            "since ${dateFmt.format(ldt)}"
        } ?: "—"

        val gapTakeaway = if (currentMedian != null && priorMedian != null) {
            if (currentMedian > priorMedian) {
                "Gaps are getting longer: median ${StatsCalculator.fmtDur(currentMedian)}, up from ${StatsCalculator.fmtDur(priorMedian)}."
            } else if (currentMedian < priorMedian) {
                "Gaps are shorter: median ${StatsCalculator.fmtDur(currentMedian)}, down from ${StatsCalculator.fmtDur(priorMedian)}."
            } else {
                "Median gap is ${StatsCalculator.fmtDur(currentMedian)}, steady with prior period."
            }
        } else if (currentMedian != null) {
            "Median gap is ${StatsCalculator.fmtDur(currentMedian)}."
        } else {
            "First session in progress."
        }

        val totalGaps = if (finishedSessions.isNotEmpty()) finishedSessions.size else sessions.size
        val gapPool = if (finishedSessions.isNotEmpty()) finishedSessions else sessions

        val oddsLadder = listOf(
            OddsLadderRow("24h", gapPool.count { it.durationMs >= 24 * 3600 * 1000L }, totalGaps, currentGapMs >= 24 * 3600 * 1000L),
            OddsLadderRow("3 days", gapPool.count { it.durationMs >= 72 * 3600 * 1000L }, totalGaps, currentGapMs >= 72 * 3600 * 1000L),
            OddsLadderRow("1 week", gapPool.count { it.durationMs >= 7 * 24 * 3600 * 1000L }, totalGaps, currentGapMs >= 7 * 24 * 3600 * 1000L)
        )

        val gapsModel = GapsModel(
            takeawayText = gapTakeaway,
            currentMedianGapMs = currentMedian,
            priorMedianGapMs = priorMedian,
            longestGapMs = longestMs,
            longestStartDateLabel = longestDateLabel,
            currentGapMs = currentGapMs,
            oddsRows = oddsLadder
        )

        // 3. Timing Grid Model
        val timing = TrendAnalytics.calculateTimingPatterns(sortedEvents)
        val maxCell = timing.gridCounts.flatMap { dayEntry ->
            dayEntry.value.values
        }.maxOrNull() ?: 0

        val timingTakeaway = if (timing.hasEnoughData) {
            val nightCount = timing.timeOfDayCounts["Night (00-06)"] ?: 0
            val morningCount = timing.timeOfDayCounts["Morning (06-12)"] ?: 0
            val afternoonCount = timing.timeOfDayCounts["Afternoon (12-18)"] ?: 0
            val eveningCount = timing.timeOfDayCounts["Evening (18-24)"] ?: 0

            val topWindow = mapOf(
                "Nights" to nightCount,
                "Mornings" to morningCount,
                "Afternoons" to afternoonCount,
                "Evenings" to eveningCount
            ).maxByOrNull { it.value }

            val windowName = topWindow?.key ?: "Evenings"
            val windowCount = topWindow?.value ?: 0
            val pct = Math.round((windowCount.toDouble() / timing.totalCount) * 100).toInt()

            if (pct >= 40) {
                "$windowName account for $windowCount of ${timing.totalCount} events ($pct%)."
            } else {
                "Events are spread across different times of day."
            }
        } else {
            "$totalCount of 10 events recorded before pattern analysis."
        }

        val timingModel = TimingGridModel(
            totalCount = timing.totalCount,
            hasEnoughData = timing.hasEnoughData,
            takeawayText = timingTakeaway,
            gridCounts = timing.gridCounts,
            maxCellCount = maxCell
        )

        return InsightsReport(
            totalEvents = totalCount,
            sinceDateLabel = sinceLabel,
            direction = directionModel,
            gaps = gapsModel,
            timing = timingModel
        )
    }
}
