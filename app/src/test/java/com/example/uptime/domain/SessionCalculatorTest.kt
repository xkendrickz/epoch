package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class SessionCalculatorTest {

    @Test
    fun `empty events list produces empty sessions`() {
        val sessions = SessionCalculator.buildSessions(emptyList())
        assertEquals(0, sessions.size)
    }

    @Test
    fun `single active session calculates duration until now`() {
        val start = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(5)
        val events = listOf(TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = start))

        val now = start + TimeUnit.HOURS.toMillis(5)
        val sessions = SessionCalculator.buildSessions(events, nowMs = now)

        assertEquals(1, sessions.size)
        assertEquals(TimeUnit.HOURS.toMillis(5), sessions[0].durationMs)
    }

    @Test
    fun `completed session uses next event timestamp as end`() {
        val t0 = 1000000000000L
        val t1 = t0 + TimeUnit.HOURS.toMillis(10)
        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = t0, pausedMs = 0L),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = t1, pausedMs = 0L)
        )

        val sessions = SessionCalculator.buildSessions(events, nowMs = t1 + TimeUnit.HOURS.toMillis(2))

        assertEquals(2, sessions.size)
        assertEquals(TimeUnit.HOURS.toMillis(10), sessions[0].durationMs)
        assertEquals(t0, sessions[0].startMs)
        assertEquals(t1, sessions[0].endMs)

        assertEquals(TimeUnit.HOURS.toMillis(2), sessions[1].durationMs)
        assertEquals(t1, sessions[1].startMs)
    }

    @Test
    fun `paused duration is subtracted from session duration`() {
        val t0 = 1000000000000L
        val t1 = t0 + TimeUnit.HOURS.toMillis(10)
        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = t0, pausedMs = TimeUnit.HOURS.toMillis(2)),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = t1, pausedMs = 0L)
        )

        val sessions = SessionCalculator.buildSessions(events, nowMs = t1)

        assertEquals(TimeUnit.HOURS.toMillis(8), sessions[0].durationMs)
    }
}
