package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSummaryTest {

    private val hour = 3_600_000L

    /** Runs of 10, 20 and 44 hours, and one that is still going. */
    private val state = TimerState(emptyList()).start(0).restart(10 * hour).restart(30 * hour).restart(74 * hour)

    private fun after(hours: Long, target: Int = 0) = HomeSummary.current(state, (74 + hours) * hour, target)

    @Test
    fun `compares the current run with the finished ones`() {
        assertEquals("Typical run is 20h", after(0))
        assertEquals("Typical run is 20h", after(5))
        assertEquals("Longer than 2 of your 3 past runs", after(30))
        assertEquals("Your longest run yet", after(50))
        assertEquals("Your first run", HomeSummary.current(TimerState(emptyList()).start(0), 50 * hour, 0))
    }

    @Test
    fun `counts down to a target`() {
        assertEquals("1d 18h to your 3 day target", after(30, target = 3))
        assertEquals("Past your 3 day target", after(72, target = 3))
    }

    @Test
    fun `sums up the run that just ended`() {
        assertEquals("Last run was 1d 20h, your longest yet", HomeSummary.lastRun(state))
        assertEquals("Last run was 15h, longer than 1 of 3", HomeSummary.lastRun(state.restart(89 * hour)))
        assertEquals("Last run was 10h", HomeSummary.lastRun(TimerState(emptyList()).start(0).restart(10 * hour)))
    }
}
