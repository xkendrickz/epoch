package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TrendAnalyticsTest {

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        return LocalDateTime.of(year, month, day, hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun `calculate30DayTrend only counts tracked days and hides prior 30 days under 60 days tracking`() {
        val nowMs = millisOf(2026, 10, 1)

        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 3L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 1L * 24 * 3600 * 1000)
        )

        val res = TrendAnalytics.calculate30DayTrend(events, nowMs)

        assertEquals(1, res.last30.restartCount)
        assertEquals(0, res.prior30.restartCount)
        assertEquals(4, res.trackedDaysInLast30)
        assertEquals(3, res.eventFreeDays)
        assertEquals(75, res.uptimePercent)
        assertFalse(res.has60DaysData)
        assertFalse(res.summaryText.contains("Prior 30 days"))
    }

    @Test
    fun `calculate30DayTrend shows prior 30 days comparison when tracking exceeds 60 days`() {
        val nowMs = millisOf(2026, 10, 1)

        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 70L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 45L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 5L * 24 * 3600 * 1000)
        )

        val res = TrendAnalytics.calculate30DayTrend(events, nowMs)

        assertTrue(res.has60DaysData)
        assertEquals(1, res.last30.restartCount)
        assertEquals(1, res.prior30.restartCount)
        assertTrue(res.summaryText.contains("Prior 30 days"))
    }

    @Test
    fun `calculateLongTermTrend computes 4-week averages when tracking exceeds 8 weeks`() {
        val nowMs = millisOf(2026, 10, 1)

        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 60L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 40L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 35L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 10L * 24 * 3600 * 1000)
        )

        val trend = TrendAnalytics.calculateLongTermTrend(events, nowMs)

        assertTrue(trend.has8WeeksData)
        assertEquals(0.25, trend.avgLast4Weeks, 0.01)
        assertEquals(0.50, trend.avgPrior4Weeks, 0.01)
        assertTrue(trend.summaryText.contains("Avg per week: 0.3 over the last 4 weeks, 0.5 over the 4 before"))
    }

    @Test
    fun `timing patterns under 10 events enforces guard`() {
        val events = (1..5).map { i ->
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, i))
        }

        val timing = TrendAnalytics.calculateTimingPatterns(events)

        assertFalse(timing.hasEnoughData)
        assertEquals(5, timing.totalCount)
        assertTrue(timing.peakWindowText.contains("Need at least 10 restart events"))
    }

    @Test
    fun `timing patterns with 10+ events computes peak 4-hour window`() {
        val events = (1..10).map { i ->
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = millisOf(2026, 9, i, 23, 15))
        }

        val timing = TrendAnalytics.calculateTimingPatterns(events)

        assertTrue(timing.hasEnoughData)
        assertEquals(10, timing.totalCount)
        assertTrue(timing.peakWindowText.contains("100% of restarts fall between"))
    }

    @Test
    fun `weekly counts groups restarts by week and sets tracking flag`() {
        val nowMs = millisOf(2026, 10, 1)
        val events = listOf(
            TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = nowMs - 10L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 2L * 24 * 3600 * 1000),
            TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = nowMs - 1L * 24 * 3600 * 1000)
        )

        val weekly = TrendAnalytics.calculateWeeklyCounts(events, numWeeks = 4, nowMs = nowMs)

        assertEquals(4, weekly.size)
        assertEquals("This wk", weekly.last().label)
        assertEquals(2, weekly.last().count)
        assertTrue(weekly.last().isTracked)
    }
}
