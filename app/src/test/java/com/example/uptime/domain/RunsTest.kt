package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RunsTest {

    private val hour = 3_600_000L

    @Test
    fun `a run lasts until the next restart, without the time it was paused`() {
        val state = TimerState(
            listOf(
                TimerEvent("a", TimerEvent.EventType.STARTED, 0, pausedMs = 2 * hour),
                TimerEvent("b", TimerEvent.EventType.RESTARTED, 10 * hour)
            )
        )
        assertEquals(listOf(Run(0, 10 * hour, 8 * hour)), state.finishedRuns())
    }

    @Test
    fun `the running one isn't finished`() {
        assertEquals(emptyList<Run>(), TimerState(emptyList()).start(0).finishedRuns())
    }

    @Test
    fun `typical is the middle length`() {
        fun runs(vararg hours: Long) = hours.map { Run(0, 0, it * hour) }
        assertNull(runs().typicalMs())
        assertEquals(3 * hour, runs(100, 1, 3).typicalMs())
        assertEquals(4 * hour, runs(5, 3, 1, 100).typicalMs())
    }
}
