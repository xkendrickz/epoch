package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetClockTest {

    private val minute = 60_000L
    private val hour = 60 * minute

    private fun next(elapsed: Long, running: Boolean = true, undo: Long = 0, dial: Boolean = false, text: Boolean = false) =
        WidgetClock.nextRefreshIn(elapsed, running, undo, dial, text)

    @Test
    fun `nothing is scheduled without a widget or while paused`() {
        assertNull(next(5 * hour))
        assertNull(next(5 * hour, running = false, dial = true, text = true))
    }

    @Test
    fun `the text needs one refresh in the first day and then one an hour`() {
        assertEquals(19 * hour, next(5 * hour, text = true))
        assertEquals(20 * minute, next(30 * hour + 40 * minute, text = true))
    }

    @Test
    fun `the dial moves every half hour`() {
        assertEquals(10 * minute, next(5 * hour + 20 * minute, dial = true, text = true))
    }

    @Test
    fun `undo ends first`() {
        assertEquals(7 * minute, next(3 * minute, undo = 7 * minute, dial = true, text = true))
        assertEquals(7 * minute, next(3 * minute, running = false, undo = 7 * minute))
    }
}
