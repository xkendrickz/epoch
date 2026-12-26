package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Unit tests for [TimeFormatter].
 *
 * Timestamps are built from [LocalDateTime] via the system default zone — exactly what the
 * production code does when it converts back with `LocalDateTime.ofInstant(instant, ZoneId.systemDefault())`.
 * Building inputs the same way keeps these tests correct under whatever timezone the JVM
 * running them happens to use, without needing to hardcode a zone.
 */
class TimeFormatterTest {

    private fun millisOf(dt: LocalDateTime): Long =
        dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    // ── parse() guard ──────────────────────────────────────────────────────

    @Test
    fun `same instant is all zero`() {
        val t = millisOf(LocalDateTime.of(2026, 6, 1, 12, 0, 0))
        val p = TimeFormatter.parse(t, t)
        assertEquals(TimeFormatter.ParsedTime(0, 0, 0, 0L, 0L, 0L), p)
    }

    @Test
    fun `now before start is treated as zero, not negative`() {
        val start = millisOf(LocalDateTime.of(2026, 6, 1, 12, 0, 0))
        val earlier = millisOf(LocalDateTime.of(2026, 5, 1, 12, 0, 0))
        val p = TimeFormatter.parse(start, earlier)
        assertEquals(TimeFormatter.ParsedTime(0, 0, 0, 0L, 0L, 0L), p)
    }

    // ── Sub-day formatting ─────────────────────────────────────────────────

    @Test
    fun `sub-minute duration formats as seconds only`() {
        val start = millisOf(LocalDateTime.of(2026, 6, 1, 12, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 6, 1, 12, 0, 45))
        assertEquals("00:00:45", TimeFormatter.formatHMS(start, now))
        assertEquals("", TimeFormatter.formatYMD(start, now))
    }

    @Test
    fun `just under one day stays at zero days`() {
        // A naive "did the calendar date change" check would wrongly call this 1 day.
        val start = millisOf(LocalDateTime.of(2026, 6, 1, 0, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 6, 1, 23, 59, 59))
        assertEquals("23:59:59", TimeFormatter.format(start, now))
        assertEquals("", TimeFormatter.formatYMD(start, now))
    }

    // ── Day / month / year boundaries ──────────────────────────────────────

    @Test
    fun `exactly 24 hours rolls over to one day`() {
        val start = millisOf(LocalDateTime.of(2026, 6, 1, 0, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 6, 2, 0, 0, 0))
        assertEquals("1D 00:00:00", TimeFormatter.format(start, now))
        assertEquals("", TimeFormatter.formatYMD(start, now))
    }

    @Test
    fun `end-of-month clamping, Jan 31 to Mar 1`() {
        // 2026 is not a leap year, so Feb has 28 days: +1 month from Jan 31 clamps to
        // Feb 28, then +1 day reaches Mar 1 exactly.
        val start = millisOf(LocalDateTime.of(2026, 1, 31, 0, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 3, 1, 0, 0, 0))
        assertEquals("1M 1D 00:00:00", TimeFormatter.format(start, now))
        assertEquals("1M", TimeFormatter.formatYMD(start, now))
    }

    @Test
    fun `full year, months, days and time combine correctly`() {
        val start = millisOf(LocalDateTime.of(2024, 3, 1, 0, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 5, 4, 6, 7, 8))
        assertEquals("2Y 2M 3D 06:07:08", TimeFormatter.format(start, now))
        assertEquals("2Y  2M", TimeFormatter.formatYMD(start, now))
        assertEquals("06:07:08", TimeFormatter.formatHMS(start, now))
    }

    @Test
    fun `formatHMS always returns only the clock portion`() {
        val start = millisOf(LocalDateTime.of(2025, 1, 1, 0, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 6, 15, 9, 30, 5))
        val p = TimeFormatter.parse(start, now)
        assertEquals(
            "%02d:%02d:%02d".format(p.hours, p.minutes, p.seconds),
            TimeFormatter.formatHMS(start, now)
        )
    }

    @Test
    fun `formatTimeParts calculates exact total days across multi-month period`() {
        val start = millisOf(LocalDateTime.of(2026, 7, 1, 12, 0, 0))
        val now = millisOf(LocalDateTime.of(2026, 9, 1, 12, 0, 0))
        val parts = TimeFormatter.formatTimeParts(start, now)
        assertEquals("62d", parts.hero)
    }
}
