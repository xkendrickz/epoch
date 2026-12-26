package com.example.uptime.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object TimeFormatter {

    /** Elapsed time split into the biggest unit and the rest: "3d" and "14h 06m". */
    data class Elapsed(val big: String, val small: String, val days: Int)

    private val clockFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM")
    private val dayAndYearFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy")

    fun localTime(millis: Long): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault())

    /** Days are calendar days, so a day that gains or loses an hour still counts as one. */
    fun elapsed(startMs: Long, untilMs: Long): Elapsed {
        val start = localTime(startMs)
        val until = localTime(untilMs.coerceAtLeast(startMs))
        val days = ChronoUnit.DAYS.between(start, until)
        val seconds = ChronoUnit.SECONDS.between(start.plusDays(days), until)
        val hours = seconds / 3600
        val minutes = seconds % 3600 / 60
        return when {
            days > 0  -> Elapsed("${days}d", "%dh %02dm".format(hours, minutes), days.toInt())
            hours > 0 -> Elapsed("${hours}h", "%02dm".format(minutes), 0)
            else      -> Elapsed("${minutes}m", "%02ds".format(seconds % 60), 0)
        }
    }

    /** A length in at most two units: "3d 14h", "5h 20m" or "12m". */
    fun duration(ms: Long): String {
        val minutes = ms / 60_000
        val hours = minutes / 60
        return when {
            hours >= 24 -> "${hours / 24}d" + if (hours % 24 > 0) " ${hours % 24}h" else ""
            hours >= 1  -> "${hours}h" + if (minutes % 60 > 0) " ${minutes % 60}m" else ""
            else        -> "${minutes}m"
        }
    }

    fun clock(millis: Long): String = clockFmt.format(localTime(millis))

    fun day(millis: Long): String = dayFmt.format(localTime(millis))

    fun dayAndYear(millis: Long): String = dayAndYearFmt.format(localTime(millis))

    fun dayAndClock(millis: Long): String = "${day(millis)}, ${clock(millis)}"

    /** Where a time of day sits on the 24-hour dial, clockwise in degrees from noon at the top. */
    fun dialAngle(millis: Long): Float =
        (localTime(millis).toLocalTime().toSecondOfDay() / 86_400f * 360f + 180f) % 360f
}
