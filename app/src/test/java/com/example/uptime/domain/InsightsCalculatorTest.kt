package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class InsightsCalculatorTest {

    private val now = LocalDateTime.of(2026, 6, 30, 20, 0)

    private fun millis(time: LocalDateTime) = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** One entry for each number of days ago, all at [hour]. */
    private fun report(daysAgo: List<Int>, hour: (Int) -> Int = { 18 }): InsightsCalculator.Report {
        val times = daysAgo.sortedDescending().map { millis(now.minusDays(it.toLong()).withHour(hour(it))) }
        val state = times.drop(1).fold(TimerState(emptyList()).start(times.first())) { state, time -> state.restart(time) }
        return InsightsCalculator.report(state, millis(now))
    }

    @Test
    fun `runs that get longer`() {
        // Every second day until four weeks ago, then every fourth day
        val report = report((28..70 step 2) + (0..24 step 4))
        assertEquals("Your runs are getting longer", report.headline)
        assertEquals("1.8 restarts a week lately, 3.5 before that", report.weeks.title)
        assertEquals(11, report.weeks.counts.size)
    }

    @Test
    fun `runs that get shorter or stay the same`() {
        assertEquals("Your runs are getting shorter", report((28..70 step 4) + (0..26 step 2)).headline)
        assertEquals("Your runs are holding steady", report((0..70 step 2).toList()).headline)
    }

    @Test
    fun `makes no claims from a few restarts`() {
        val first = report(listOf(2))
        assertEquals("Your first run is under way", first.headline)
        assertNull(first.comparison)
        assertEquals("0 restarts in the last 7 days", first.weeks.title)

        val few = report(listOf(9, 6, 2))
        assertEquals("A typical run is 3d 12h", few.headline)
        assertEquals("2 restarts in the last 7 days", few.weeks.title)
        assertEquals("When you restart", few.hours.title)
        assertEquals(emptySet<Int>(), few.hours.peak)
    }

    @Test
    fun `compares the current run with the finished ones`() {
        assertEquals("This run is longer than 2 of 3", report(listOf(12, 11, 10, 3)).comparison?.title)
        assertEquals("This is your longest run yet", report(listOf(12, 11, 10, 9)).comparison?.title)
    }

    @Test
    fun `finds the time of day only when one stands out`() {
        val evenings = report((0..20).toList()) { if (it % 4 == 0) 9 else 18 }
        assertEquals(20, evenings.hours.counts.sum())
        assertEquals("15 of 20 restarts were between 15:00 and 19:00", evenings.hours.title)

        val spread = report((1..48).toList()) { it % 24 }
        assertEquals("Your restarts are spread through the day", spread.hours.title)
    }
}
