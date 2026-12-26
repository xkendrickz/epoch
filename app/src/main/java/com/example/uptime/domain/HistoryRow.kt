package com.example.uptime.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** An entry in the history list, showing the session that ended when it was made. */
data class HistoryRow(
    val eventId: String,
    val duration: String,
    val caption: String,
    /** Length compared with the longest finished session, or null for the very first entry. */
    val lengthRatio: Float?,
    val isTypicalOrLonger: Boolean
)

object HistoryRows {

    private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

    /** Newest first. */
    fun build(state: TimerState, nowMs: Long, limit: Int = state.events.size): List<HistoryRow> {
        val finished = SessionCalculator.buildSessions(state, nowMs).dropLast(1)
        val longestMs = finished.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
        val medianMs = medianOf(finished.map { it.durationMs }) ?: 0L

        return state.events.indices.reversed().take(limit).map { i ->
            val event = state.events[i]
            val day = dayFmt.format(Instant.ofEpochMilli(event.timestamp).atZone(ZoneId.systemDefault()))
            val ended = finished.getOrNull(i - 1)
            HistoryRow(
                eventId = event.id,
                duration = ended?.let { StatsCalculator.fmtDur(it.durationMs) } ?: "",
                caption = if (ended != null) "Ended $day" else "Started $day",
                lengthRatio = ended?.let { it.durationMs.toFloat() / longestMs },
                isTypicalOrLonger = ended != null && medianMs > 0L && ended.durationMs >= medianMs
            )
        }
    }
}
