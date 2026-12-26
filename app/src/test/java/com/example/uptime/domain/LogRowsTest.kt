package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class LogRowsTest {

    private fun millis(text: String) = LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `newest first, with a heading for each month`() {
        val times = listOf("2025-12-31T10:00", "2026-11-28T10:00", "2026-11-30T10:00", "2026-12-01T10:00")
        val state = times.drop(1).fold(TimerState(emptyList()).start(millis(times[0]))) { it, time -> it.restart(millis(time)) }

        val rows = LogRows.build(state, millis("2026-12-02T10:00"))

        assertEquals(listOf("December", "November", null, "December 2025"), rows.map { it.month })
        assertEquals(listOf("1d", "2d", "332d", null), rows.map { it.duration })
        assertEquals("Tue 1, 10:00", rows[0].whenText)
        assertEquals(1f, rows[2].lengthRatio)
    }
}
