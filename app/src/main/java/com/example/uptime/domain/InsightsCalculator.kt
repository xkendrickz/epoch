package com.example.uptime.domain

import kotlin.math.abs

/** Answers three questions: how this run compares, how often restarts happen, and at what time. */
object InsightsCalculator {

    private const val DAY_MS = 86_400_000L
    private const val WEEK_MS = 7 * DAY_MS
    private const val MAX_WEEKS = 12
    private const val MIN_WEEKS_SHOWN = 4
    private const val RECENT_WEEKS = 4

    /** Fewer runs than this in either four weeks say too little about a change. */
    private const val MIN_RUNS_FOR_TREND = 4
    private const val MIN_RESTARTS_FOR_PATTERN = 10
    private const val PEAK_HOURS = 4

    data class Report(
        val headline: String,
        val summary: String,
        val comparison: Comparison?,
        val weeks: Weeks,
        val hours: Hours
    )

    data class Comparison(
        val title: String,
        val finishedMs: List<Long>,
        val typicalMs: Long,
        val currentMs: Long
    )

    /** Restarts in each 7 days up to now, oldest first. */
    data class Weeks(val title: String, val counts: List<Int>) {
        fun isRecent(index: Int) = index >= counts.size - RECENT_WEEKS
    }

    /** Restarts in each hour of the day. [peak] is empty when no part of the day stands out. */
    data class Hours(val title: String, val counts: List<Int>, val peak: Set<Int>)

    fun report(state: TimerState, nowMs: Long): Report {
        val runs = state.finishedRuns()
        val (headline, summary) = trend(runs, nowMs)
        val restarts = state.events.filter { it.type == TimerEvent.EventType.RESTARTED }.map { it.timestamp }
        return Report(
            headline = headline,
            summary = summary,
            comparison = comparison(runs, state.elapsedMs(nowMs)),
            weeks = weeks(restarts, state.events.firstOrNull()?.timestamp ?: nowMs, nowMs),
            hours = hours(restarts)
        )
    }

    private fun trend(runs: List<Run>, nowMs: Long): Pair<String, String> {
        val span = RECENT_WEEKS * WEEK_MS
        val recent = runs.filter { it.endMs > nowMs - span }
        val before = runs.filter { it.endMs > nowMs - 2 * span && it.endMs <= nowMs - span }
        val typical = runs.typicalMs()
            ?: return "Your first run is under way" to "There is more to see here after your first restart."

        if (recent.size < MIN_RUNS_FOR_TREND || before.size < MIN_RUNS_FOR_TREND) {
            return "A typical run is ${TimeFormatter.duration(typical)}" to
                "With a few more weeks of restarts, this will say if your runs are getting longer or shorter."
        }
        val now = recent.typicalMs() ?: 0L
        val then = before.typicalMs() ?: 0L
        val change = (now - then).toDouble() / then.coerceAtLeast(1L)
        val headline = when {
            abs(change) < 0.08 -> "Your runs are holding steady"
            change > 0 -> "Your runs are getting longer"
            else -> "Your runs are getting shorter"
        }
        return headline to "A typical run is ${TimeFormatter.duration(now)} over the last 4 weeks. " +
            "It was ${TimeFormatter.duration(then)} in the 4 weeks before."
    }

    private fun comparison(runs: List<Run>, currentMs: Long): Comparison? {
        val typical = runs.typicalMs() ?: return null
        val shorter = runs.countShorterThan(currentMs)
        val title = when {
            runs.size == 1 -> if (shorter == 1) "Longer than your first run" else "Your first run was longer so far"
            shorter == runs.size -> "This is your longest run yet"
            shorter == 0 -> "All ${runs.size} past runs were longer so far"
            else -> "This run is longer than $shorter of ${runs.size}"
        }
        return Comparison(title, runs.map { it.durationMs }, typical, currentMs)
    }

    private fun weeks(restarts: List<Long>, firstMs: Long, nowMs: Long): Weeks {
        val tracked = ((nowMs - firstMs) / WEEK_MS + 1).coerceIn(MIN_WEEKS_SHOWN.toLong(), MAX_WEEKS.toLong()).toInt()
        val counts = (tracked - 1 downTo 0).map { ago ->
            restarts.count { it > nowMs - (ago + 1) * WEEK_MS && it <= nowMs - ago * WEEK_MS }
        }
        val title = if (nowMs - firstMs >= 2 * RECENT_WEEKS * WEEK_MS) {
            val recent = counts.takeLast(RECENT_WEEKS).average()
            val before = counts.dropLast(RECENT_WEEKS).takeLast(RECENT_WEEKS).average()
            "%.1f restarts a week lately, %.1f before that".format(recent, before)
        } else {
            val last = counts.last()
            "$last restart${if (last == 1) "" else "s"} in the last 7 days"
        }
        return Weeks(title, counts)
    }

    private fun hours(restarts: List<Long>): Hours {
        val counts = MutableList(24) { 0 }
        restarts.forEach { counts[TimeFormatter.localTime(it).hour]++ }
        if (restarts.size < MIN_RESTARTS_FOR_PATTERN) {
            return Hours("When you restart", counts, emptySet())
        }
        fun window(from: Int) = (from until from + PEAK_HOURS).map { it % 24 }
        val start = (0 until 24).maxBy { from -> window(from).sumOf { counts[it] } }
        val inPeak = window(start).sumOf { counts[it] }
        // An even spread puts a sixth of restarts in any four hours
        if (inPeak * 5 < restarts.size * 2) {
            return Hours("Your restarts are spread through the day", counts, emptySet())
        }
        val end = (start + PEAK_HOURS) % 24
        return Hours(
            "$inPeak of ${restarts.size} restarts were between %02d:00 and %02d:00".format(start, end),
            counts,
            window(start).toSet()
        )
    }
}
