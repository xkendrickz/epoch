package com.example.epoch

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object TimeFormatter {

    data class ParsedTime(
        val years: Int, val months: Int, val days: Int,
        val hours: Long, val minutes: Long, val seconds: Long
    )

    fun parse(startMillis: Long, nowMillis: Long): ParsedTime {
        if (nowMillis <= startMillis) return ParsedTime(0, 0, 0, 0, 0, 0)
        val startDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(startMillis), ZoneId.systemDefault())
        val nowDt   = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis),   ZoneId.systemDefault())

        val years = ChronoUnit.YEARS.between(startDt, nowDt).toInt()
        var after = startDt.plusYears(years.toLong())
        val months = ChronoUnit.MONTHS.between(after, nowDt).toInt()
        after = after.plusMonths(months.toLong())
        val days = ChronoUnit.DAYS.between(after, nowDt).toInt()
        after = after.plusDays(days.toLong())

        val totalSeconds = ChronoUnit.SECONDS.between(after, nowDt).toLong()
        val hours   = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return ParsedTime(years, months, days, hours, minutes, seconds)
    }

    fun format(startMillis: Long, nowMillis: Long): String {
        val p = parse(startMillis, nowMillis)
        val sb = StringBuilder()
        if (p.years  > 0) sb.append("${p.years}Y ")
        if (p.months > 0) sb.append("${p.months}M ")
        if (p.days   > 0) sb.append("${p.days}D ")
        sb.append("%02d:%02d:%02d".format(p.hours, p.minutes, p.seconds))
        return sb.toString()
    }

    /** Returns just the HH:MM:SS part */
    fun formatHMS(startMillis: Long, nowMillis: Long): String {
        val p = parse(startMillis, nowMillis)
        return "%02d:%02d:%02d".format(p.hours, p.minutes, p.seconds)
    }

    /** Returns Y/M/D prefix, empty string if all zero */
    fun formatYMD(startMillis: Long, nowMillis: Long): String {
        val p = parse(startMillis, nowMillis)
        val sb = StringBuilder()
        if (p.years  > 0) sb.append("${p.years}Y  ")
        if (p.months > 0) sb.append("${p.months}M  ")
        if (p.days   > 0) sb.append("${p.days}D")
        return sb.toString().trimEnd()
    }
}
