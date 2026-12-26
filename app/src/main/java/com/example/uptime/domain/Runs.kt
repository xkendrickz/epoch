package com.example.uptime.domain

/** The time from one restart to the next. */
data class Run(val startMs: Long, val endMs: Long, val durationMs: Long)

/** Every finished run, oldest first. Paused time doesn't count towards a run's length. */
fun TimerState.finishedRuns(): List<Run> = events.zipWithNext { event, next ->
    Run(
        startMs = event.timestamp,
        endMs = next.timestamp,
        durationMs = (next.timestamp - event.timestamp - event.pausedMs).coerceAtLeast(0L)
    )
}

/** The middle length, so one very long run doesn't distort it. Null without any runs. */
fun List<Run>.typicalMs(): Long? {
    if (isEmpty()) return null
    val sorted = map { it.durationMs }.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
}

fun List<Run>.countShorterThan(ms: Long): Int = count { it.durationMs < ms }
