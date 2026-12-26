package com.example.uptime.domain

/** The short sentences on the home screen. */
object HomeSummary {

    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 24 * HOUR_MS

    /** How the current run is doing. [targetDays] is 0 when there is no target. */
    fun current(state: TimerState, nowMs: Long, targetDays: Int): String {
        val elapsed = state.elapsedMs(nowMs)
        if (targetDays > 0) {
            val left = targetDays * DAY_MS - elapsed
            return if (left > 0) "${TimeFormatter.duration(left)} to your $targetDays day target"
            else "Past your $targetDays day target"
        }
        val runs = state.finishedRuns()
        val typical = runs.typicalMs() ?: return "Your first run"
        val shorter = runs.countShorterThan(elapsed)
        return when {
            elapsed < HOUR_MS || shorter == 0 -> "Typical run is ${TimeFormatter.duration(typical)}"
            shorter == runs.size -> "Your longest run yet"
            else -> "Longer than $shorter of your ${runs.size} past runs"
        }
    }

    /** What to say about the run that a restart has just finished. */
    fun lastRun(state: TimerState): String {
        val runs = state.finishedRuns()
        val last = runs.lastOrNull() ?: return ""
        val earlier = runs.dropLast(1)
        val length = "Last run was ${TimeFormatter.duration(last.durationMs)}"
        val shorter = earlier.countShorterThan(last.durationMs)
        return when {
            earlier.isEmpty() -> length
            shorter == earlier.size -> "$length, your longest yet"
            else -> "$length, longer than $shorter of ${earlier.size}"
        }
    }
}
