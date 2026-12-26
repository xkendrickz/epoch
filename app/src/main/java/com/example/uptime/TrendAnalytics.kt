package com.example.uptime

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

object TrendAnalytics {

    data class WindowStats(
        val restartCount: Int,
        val medianGapMs: Long?
    )

    data class Trend30DayResult(
        val last30: WindowStats,
        val prior30: WindowStats,
        val eventFreeDays: Int,
        val trackedDaysInLast30: Int,
        val uptimePercent: Int,
        val has60DaysData: Boolean,
        val summaryText: String
    )

    data class WeeklyCount(
        val label: String,
        val count: Int,
        val isTracked: Boolean
    )

    data class TimingPatternResult(
        val totalCount: Int,
        val hasEnoughData: Boolean,
        val weekdayCounts: Map<DayOfWeek, Int>,
        val timeOfDayCounts: Map<String, Int>,
        val gridCounts: Map<DayOfWeek, Map<String, Int>>,
        val peakWindowText: String
    )

    data class LongTermDirectionResult(
        val has8WeeksData: Boolean,
        val avgLast4Weeks: Double,
        val avgPrior4Weeks: Double,
        val summaryText: String
    )

    /**
     * Calculates 30-day uptime and comparison stats between last 30 days and prior 30 days (days 31..60 ago).
     * Excludes open active session from median gap calculations and only evaluates days since earliest tracking.
     */
    fun calculate30DayTrend(events: List<TimerEvent>, nowMs: Long = System.currentTimeMillis()): Trend30DayResult {
        val thirtyDaysMs = 30L * 24 * 3600 * 1000
        val thirtyDaysAgo = nowMs - thirtyDaysMs
        val sixtyDaysAgo = nowMs - 2 * thirtyDaysMs

        val zone = ZoneId.systemDefault()
        val nowLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone)

        val earliestEventMs = events.minOfOrNull { it.timestamp } ?: nowMs
        val trackingDurationMs = (nowMs - earliestEventMs).coerceAtLeast(0L)
        val totalDaysTracked = ((trackingDurationMs / (24 * 3600 * 1000L)) + 1).toInt()
        val trackedDaysInLast30 = minOf(30, maxOf(1, totalDaysTracked))
        val has60DaysData = totalDaysTracked >= 60

        // Filter restart events
        val restarts = events.filter { it.type == TimerEvent.EventType.RESTARTED }

        val restartsLast30 = restarts.filter { it.timestamp in thirtyDaysAgo..nowMs }
        val restartsPrior30 = restarts.filter { it.timestamp in sixtyDaysAgo..<thirtyDaysAgo }

        // Finished sessions gaps (excludes current open session)
        val finishedSessions = if (events.size > 1) {
            events.dropLast(1).mapIndexed { i, e ->
                val endMs = events[i + 1].timestamp
                val gap = (endMs - e.timestamp - e.pausedMs).coerceAtLeast(0L)
                endMs to gap
            }
        } else {
            emptyList()
        }

        val gapsLast30 = finishedSessions.filter { it.first in thirtyDaysAgo..nowMs }.map { it.second }
        val gapsPrior30 = finishedSessions.filter { it.first in sixtyDaysAgo..<thirtyDaysAgo }.map { it.second }

        fun medianOf(list: List<Long>): Long? {
            if (list.isEmpty()) return null
            val sorted = list.sorted()
            val size = sorted.size
            return if (size % 2 == 1) sorted[size / 2] else (sorted[size / 2 - 1] + sorted[size / 2]) / 2
        }

        val last30Stats = WindowStats(restartsLast30.size, medianOf(gapsLast30))
        val prior30Stats = WindowStats(restartsPrior30.size, medianOf(gapsPrior30))

        // Calculate event-free days in tracked portion of last 30 days
        var eventFreeCount = 0
        val restartTimestamps = restarts.map { it.timestamp }

        for (d in 0 until trackedDaysInLast30) {
            val dayStartLdt = nowLdt.minusDays(d.toLong()).withHour(0).withMinute(0).withSecond(0).withNano(0)
            val dayEndLdt = dayStartLdt.plusDays(1).minusNanos(1)
            val startMs = dayStartLdt.atZone(zone).toInstant().toEpochMilli()
            val endMs = dayEndLdt.atZone(zone).toInstant().toEpochMilli()

            val hasRestart = restartTimestamps.any { it in startMs..endMs }
            if (!hasRestart) {
                eventFreeCount++
            }
        }

        val uptimePct = ((eventFreeCount * 100) / trackedDaysInLast30).coerceIn(0, 100)

        val last30GapStr = last30Stats.medianGapMs?.let { ", median gap ${StatsCalculator.fmtDur(it)}" } ?: ""
        val prior30GapStr = prior30Stats.medianGapMs?.let { ", median gap ${StatsCalculator.fmtDur(it)}" } ?: ""

        val trackedDaysLabel = if (trackedDaysInLast30 < 30) " (out of $trackedDaysInLast30 days tracked)" else ""
        val line1 = "30-day uptime: $uptimePct% ($eventFreeCount event-free days$trackedDaysLabel)."
        val line2 = "Last 30 days: ${last30Stats.restartCount} restart${if (last30Stats.restartCount == 1) "" else "s"}$last30GapStr."
        val line3 = if (has60DaysData) {
            "\nPrior 30 days: ${prior30Stats.restartCount} restart${if (prior30Stats.restartCount == 1) "" else "s"}$prior30GapStr."
        } else ""

        val summary = "$line1\n$line2$line3"

        return Trend30DayResult(
            last30 = last30Stats,
            prior30 = prior30Stats,
            eventFreeDays = eventFreeCount,
            trackedDaysInLast30 = trackedDaysInLast30,
            uptimePercent = uptimePct,
            has60DaysData = has60DaysData,
            summaryText = summary
        )
    }

    /**
     * Groups restarts into weekly counts for the last [numWeeks] weeks.
     */
    fun calculateWeeklyCounts(events: List<TimerEvent>, numWeeks: Int = 8, nowMs: Long = System.currentTimeMillis()): List<WeeklyCount> {
        val restarts = events.filter { it.type == TimerEvent.EventType.RESTARTED }
        val earliestEventMs = events.minOfOrNull { it.timestamp } ?: nowMs
        val weekMs = 7L * 24 * 3600 * 1000

        val result = mutableListOf<WeeklyCount>()
        for (w in (numWeeks - 1) downTo 0) {
            val weekEndMs = nowMs - w * weekMs
            val weekStartMs = nowMs - (w + 1) * weekMs

            val count = restarts.count { it.timestamp in weekStartMs..<weekEndMs }
            val isTracked = weekEndMs >= earliestEventMs
            val label = if (w == 0) "This wk" else "${w}wk ago"
            result.add(WeeklyCount(label, count, isTracked))
        }
        return result
    }

    /**
     * Calculates timing patterns: 7x4 grid, weekday distribution, time-of-day distribution, and peak 4-hour window.
     * Enforces minimum 10 restart events guard.
     */
    fun calculateTimingPatterns(events: List<TimerEvent>): TimingPatternResult {
        val restarts = events.filter { it.type == TimerEvent.EventType.RESTARTED }
        val total = restarts.size
        val zone = ZoneId.systemDefault()

        val timesOfDay = listOf("Night (00-06)", "Morning (06-12)", "Afternoon (12-18)", "Evening (18-24)")
        val emptyGrid = DayOfWeek.entries.associateWith { timesOfDay.associateWith { 0 } }

        if (total < 10) {
            val emptyWeekdays = DayOfWeek.entries.associateWith { 0 }
            val emptyTimes = timesOfDay.associateWith { 0 }
            return TimingPatternResult(
                totalCount = total,
                hasEnoughData = false,
                weekdayCounts = emptyWeekdays,
                timeOfDayCounts = emptyTimes,
                gridCounts = emptyGrid,
                peakWindowText = "Need at least 10 restart events to detect reliable timing patterns ($total recorded)."
            )
        }

        val ldts = restarts.map { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.timestamp), zone) }

        val weekdayCounts = DayOfWeek.entries.associateWith { day ->
            ldts.count { it.dayOfWeek == day }
        }

        fun timeWindowOf(hour: Int): String = when (hour) {
            in 0..5 -> "Night (00-06)"
            in 6..11 -> "Morning (06-12)"
            in 12..17 -> "Afternoon (12-18)"
            else -> "Evening (18-24)"
        }

        val nightCount = ldts.count { it.hour in 0..5 }
        val morningCount = ldts.count { it.hour in 6..11 }
        val afternoonCount = ldts.count { it.hour in 12..17 }
        val eveningCount = ldts.count { it.hour in 18..23 }

        val timeOfDayCounts = mapOf(
            "Night (00-06)" to nightCount,
            "Morning (06-12)" to morningCount,
            "Afternoon (12-18)" to afternoonCount,
            "Evening (18-24)" to eveningCount
        )

        // Build 7x4 Grid
        val gridCounts = DayOfWeek.entries.associateWith { day ->
            val dayLdts = ldts.filter { it.dayOfWeek == day }
            timesOfDay.associateWith { window ->
                dayLdts.count { timeWindowOf(it.hour) == window }
            }
        }

        // Find peak 4-hour window
        var maxCount = 0
        var bestStartHour = 0

        for (h in 0..23) {
            val hoursInWindow = setOf(h, (h + 1) % 24, (h + 2) % 24, (h + 3) % 24)
            val c = ldts.count { it.hour in hoursInWindow }
            if (c > maxCount) {
                maxCount = c
                bestStartHour = h
            }
        }

        val pct = Math.round((maxCount.toDouble() / total) * 100).toInt()
        val startStr = "%02d:00".format(bestStartHour)
        val endStr = "%02d:00".format((bestStartHour + 4) % 24)

        val peakText = "$pct% of restarts fall between $startStr and $endStr ($maxCount of $total)."

        return TimingPatternResult(
            totalCount = total,
            hasEnoughData = true,
            weekdayCounts = weekdayCounts,
            timeOfDayCounts = timeOfDayCounts,
            gridCounts = gridCounts,
            peakWindowText = peakText
        )
    }

    /**
     * Calculates long-term direction comparison (last 4 weeks vs 4 weeks before).
     * Only shown once there is ~8 weeks of data.
     */
    fun calculateLongTermTrend(events: List<TimerEvent>, nowMs: Long = System.currentTimeMillis()): LongTermDirectionResult {
        val restarts = events.filter { it.type == TimerEvent.EventType.RESTARTED }
        val earliestEventMs = events.minOfOrNull { it.timestamp } ?: nowMs
        val trackingDurationMs = (nowMs - earliestEventMs).coerceAtLeast(0L)
        val totalDaysTracked = ((trackingDurationMs / (24 * 3600 * 1000L)) + 1).toInt()
        val has8WeeksData = totalDaysTracked >= 56

        val fourWeeksMs = 28L * 24 * 3600 * 1000
        val last4WStart = nowMs - fourWeeksMs
        val prior4WStart = nowMs - 2 * fourWeeksMs

        val restartsLast4W = restarts.count { it.timestamp in last4WStart..nowMs }
        val restartsPrior4W = restarts.count { it.timestamp in prior4WStart..<last4WStart }

        val avgLast4 = restartsLast4W / 4.0
        val avgPrior4 = restartsPrior4W / 4.0

        val text = if (has8WeeksData) {
            "Avg per week: ${"%.1f".format(avgLast4)} over the last 4 weeks, ${"%.1f".format(avgPrior4)} over the 4 before."
        } else {
            ""
        }

        return LongTermDirectionResult(
            has8WeeksData = has8WeeksData,
            avgLast4Weeks = avgLast4,
            avgPrior4Weeks = avgPrior4,
            summaryText = text
        )
    }

    /**
     * Returns count of restart events in the last 7 days and prior 7 days.
     */
    fun calculate7DayCounts(events: List<TimerEvent>, nowMs: Long = System.currentTimeMillis()): Pair<Int, Int> {
        val restarts = events.filter { it.type == TimerEvent.EventType.RESTARTED }
        val sevenDaysMs = 7L * 24 * 3600 * 1000
        val startLast7 = nowMs - sevenDaysMs
        val startPrior7 = nowMs - 2 * sevenDaysMs

        val countLast7 = restarts.count { it.timestamp in startLast7..nowMs }
        val countPrior7 = restarts.count { it.timestamp in startPrior7..<startLast7 }
        return Pair(countLast7, countPrior7)
    }
}
