package com.example.uptime.domain

/** Decides when a widget next has something new to show, so that nothing wakes up in between. */
object WidgetClock {

    private const val HOUR_MS = 3_600_000L
    const val DAY_MS = 24 * HOUR_MS

    /** The dial moves in half hours. That is a 48th of the way round. */
    private const val DIAL_STEP_MS = HOUR_MS / 2

    /**
     * The time until the next refresh, or null when nothing will change by itself. During the first
     * day Android's own counter keeps the time, so only the switch to days needs a refresh.
     */
    fun nextRefreshIn(elapsedMs: Long, isRunning: Boolean, undoLeftMs: Long, hasDial: Boolean, hasText: Boolean): Long? {
        fun until(step: Long) = step - elapsedMs % step
        return listOfNotNull(
            undoLeftMs.takeIf { it > 0 },
            until(DIAL_STEP_MS).takeIf { isRunning && hasDial },
            until(if (elapsedMs < DAY_MS) DAY_MS else HOUR_MS).takeIf { isRunning && hasText }
        ).minOrNull()
    }
}
