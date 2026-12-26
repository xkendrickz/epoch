package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class InsightsCalculatorTest {

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        return LocalDateTime.of(year, month, day, hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun `calculateReport computes direction, gaps, and odds ladder`() {
        val nowMs = millisOf(2026, 10, 1)

        val events = mutableListOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 70L * 24 * 3600 * 1000)
        )
        for (i in 1..15) {
            events.add(TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - (60 - i * 3) * 24L * 3600 * 1000))
        }

        val report = InsightsCalculator.calculateReport(events, nowMs = nowMs)

        assertEquals(15, report.totalEvents)
        assertTrue(report.direction.hasEnoughData)
        assertTrue(report.gaps.oddsRows.size == 3)
        assertEquals("24h", report.gaps.oddsRows[0].label)
    }

    @Test
    fun `timing grid model enforces 10 event threshold for takeaway`() {
        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = millisOf(2026, 9, 1)),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, 2)),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, 3))
        )

        val report = InsightsCalculator.calculateReport(events, nowMs = millisOf(2026, 9, 4))

        assertFalse(report.timing.hasEnoughData)
        assertTrue(report.timing.takeawayText.contains("2 of 10 events recorded"))
    }

    @Test
    fun `gaps model requires 4 gaps per window to compare and show up from`() {
        val nowMs = millisOf(2026, 10, 1)
        val events = mutableListOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 50L * 24 * 3600 * 1000)
        )
        for (i in 1..5) {
            events.add(TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - (50 - i * 4) * 24L * 3600 * 1000))
        }
        events.add(TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 10L * 24 * 3600 * 1000))
        events.add(TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 5L * 24 * 3600 * 1000))

        val report = InsightsCalculator.calculateReport(events, nowMs = nowMs)

        assertEquals(null, report.gaps.priorMedianGapMs)
        assertFalse(report.gaps.takeawayText.contains("up from"))
    }

    @Test
    fun `timing takeaway names window only when at least 40 percent`() {
        val nowMs = millisOf(2026, 10, 1)
        val events = mutableListOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 20L * 24 * 3600 * 1000)
        )
        for (i in 0 until 12) {
            val hour = (i % 4) * 6 + 1
            events.add(TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, 15 + i / 4, hour)))
        }

        val report = InsightsCalculator.calculateReport(events, nowMs = nowMs)

        assertTrue(report.timing.hasEnoughData)
        assertEquals("Events are spread across different times of day.", report.timing.takeawayText)
    }

    @Test
    fun `calculateReport with 0 events`() {
        val report = InsightsCalculator.calculateReport(emptyList(), nowMs = millisOf(2026, 10, 1))
        assertEquals(0, report.totalEvents)
        assertEquals("No events recorded", report.sinceDateLabel)
        assertFalse(report.direction.hasEnoughData)
        assertFalse(report.timing.hasEnoughData)
    }

    @Test
    fun `calculateReport with 1 event`() {
        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = millisOf(2026, 9, 1))
        )
        val report = InsightsCalculator.calculateReport(events, nowMs = millisOf(2026, 9, 2))
        assertEquals(0, report.totalEvents)
        assertFalse(report.direction.hasEnoughData)
        assertEquals("First session in progress.", report.gaps.takeawayText)
        assertFalse(report.timing.hasEnoughData)
    }

    @Test
    fun `calculateReport with 3 events`() {
        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = millisOf(2026, 9, 1)),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, 2)),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, 3))
        )
        val report = InsightsCalculator.calculateReport(events, nowMs = millisOf(2026, 9, 4))
        assertEquals(2, report.totalEvents)
        assertFalse(report.direction.hasEnoughData)
        assertEquals("Median gap is 1d.", report.gaps.takeawayText)
        assertFalse(report.timing.hasEnoughData)
    }

    @Test
    fun `calculateReport with 8+ weeks data enables direction step lines`() {
        val nowMs = millisOf(2026, 10, 1)
        val events = mutableListOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 60L * 24 * 3600 * 1000)
        )
        for (i in 1..20) {
            events.add(TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - (60 - i * 3) * 24L * 3600 * 1000))
        }
        val report = InsightsCalculator.calculateReport(events, nowMs = nowMs)
        assertTrue(report.direction.hasEnoughData)
        assertTrue(report.direction.last4WeeksAvg > 0)
        assertTrue(report.direction.prior4WeeksAvg > 0)
    }
}
