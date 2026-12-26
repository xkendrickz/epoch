package com.example.uptime.domain

import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** One restart in the log, with the run it finished. */
data class LogRow(
    val eventId: String,
    /** Set on the first row of each month. */
    val month: String?,
    val whenText: String,
    /** Null for the very first entry, which finished nothing. */
    val duration: String?,
    /** Length compared with the longest run. */
    val lengthRatio: Float
)

object LogRows {

    private val rowFmt = DateTimeFormatter.ofPattern("EEE d, HH:mm")
    private val monthFmt = DateTimeFormatter.ofPattern("LLLL")
    private val monthAndYearFmt = DateTimeFormatter.ofPattern("LLLL yyyy")

    /** Newest first. */
    fun build(state: TimerState, nowMs: Long): List<LogRow> {
        val runs = state.finishedRuns()
        val longestMs = runs.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
        val thisYear = TimeFormatter.localTime(nowMs).year
        var shownMonth: YearMonth? = null

        return state.events.indices.reversed().map { i ->
            val event = state.events[i]
            val time = TimeFormatter.localTime(event.timestamp)
            val month = YearMonth.from(time)
            val isNewMonth = month != shownMonth
            shownMonth = month
            val finished = runs.getOrNull(i - 1)
            LogRow(
                eventId = event.id,
                month = if (isNewMonth) (if (month.year == thisYear) monthFmt else monthAndYearFmt).format(time) else null,
                whenText = rowFmt.format(time),
                duration = finished?.let { TimeFormatter.duration(it.durationMs) },
                lengthRatio = finished?.let { it.durationMs.toFloat() / longestMs } ?: 0f
            )
        }
    }
}
