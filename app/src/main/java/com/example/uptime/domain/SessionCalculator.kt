package com.example.uptime.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object SessionCalculator {

    private val shortFmt = DateTimeFormatter.ofPattern("dd MMM")
    private val fullFmt  = DateTimeFormatter.ofPattern("dd MMM yyyy  ·  HH:mm")

    fun buildSessions(state: TimerState, nowMs: Long): List<Session> =
        buildSessions(state.events, state.totalPausedMs, state.pausedAt ?: 0L, nowMs)

    fun buildSessions(
        events: List<TimerEvent>,
        liveTotalPausedMs: Long = 0L,
        livePausedAt: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ): List<Session> {
        if (events.isEmpty()) return emptyList()
        val sorted = events.sortedBy { it.timestamp }

        return sorted.mapIndexed { i, event ->
            val isActive = i == sorted.lastIndex
            val endMs = when {
                !isActive          -> sorted[i + 1].timestamp
                livePausedAt != 0L  -> livePausedAt
                else                -> nowMs
            }
            val pausedForThisSession = if (isActive) liveTotalPausedMs else event.pausedMs
            val durationMs = (endMs - event.timestamp - pausedForThisSession).coerceAtLeast(0L)
            val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), ZoneId.systemDefault())

            Session(
                index      = i,
                shortLabel = shortFmt.format(ldt),
                fullLabel  = fullFmt.format(ldt),
                durationMs = durationMs,
                startMs    = event.timestamp,
                endMs      = endMs,
                pausedMs   = pausedForThisSession,
                type       = event.type
            )
        }
    }
}
