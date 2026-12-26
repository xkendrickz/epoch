package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TimeFormatterTest {

    private val noon = LocalDateTime.of(2026, 6, 1, 12, 0)

    private fun millis(time: LocalDateTime) = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun elapsed(until: LocalDateTime) = TimeFormatter.elapsed(millis(noon), millis(until)).let { it.big to it.small }

    @Test
    fun `elapsed time shows two steps of detail`() {
        assertEquals("0m" to "45s", elapsed(noon.plusSeconds(45)))
        assertEquals("59m" to "59s", elapsed(noon.plusSeconds(3599)))
        assertEquals("1h" to "00m", elapsed(noon.plusHours(1)))
        assertEquals("23h" to "59m", elapsed(noon.plusDays(1).minusSeconds(1)))
        assertEquals("1d" to "0h 00m", elapsed(noon.plusDays(1)))
        assertEquals("92d" to "14h 06m", elapsed(noon.plusMonths(3).plusHours(14).plusMinutes(6)))
    }

    @Test
    fun `a start in the future counts as nothing`() {
        assertEquals("0m" to "00s", elapsed(noon.minusHours(3)))
    }

    @Test
    fun `durations leave out a second unit of zero`() {
        assertEquals("0m", TimeFormatter.duration(59_000))
        assertEquals("5h 20m", TimeFormatter.duration(320 * 60_000L))
        assertEquals("5h", TimeFormatter.duration(300 * 60_000L))
        assertEquals("3d", TimeFormatter.duration(72 * 3_600_000L))
        assertEquals("3d 14h", TimeFormatter.duration(86 * 3_600_000L))
    }

    @Test
    fun `the dial has noon at the top and runs clockwise`() {
        fun angle(hour: Int) = TimeFormatter.dialAngle(millis(noon.withHour(hour)))
        assertEquals(0f, angle(12), 0.01f)
        assertEquals(90f, angle(18), 0.01f)
        assertEquals(180f, angle(0), 0.01f)
        assertEquals(270f, angle(6), 0.01f)
    }
}
