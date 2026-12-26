package com.example.uptime

/** A deleted entry, plus the pause state needed to put it back exactly as it was. */
data class RemovedEntry(
    val event: TimerEvent,
    val wasNewest: Boolean,
    val totalPausedMs: Long,
    val pausedAt: Long?,
    val previousPausedMs: Long
)

/**
 * The saved entries (oldest first) and the pause state of the running session.
 * The newest entry's paused time lives in [totalPausedMs] and [pausedAt];
 * finished sessions keep theirs in [TimerEvent.pausedMs].
 */
data class TimerState(
    val events: List<TimerEvent>,
    val totalPausedMs: Long = 0L,
    val pausedAt: Long? = null
) {

    /** Removes an entry. If it was the newest, the session before it becomes the running one. */
    fun remove(eventId: String): Pair<TimerState, RemovedEntry>? {
        val event = events.firstOrNull { it.id == eventId } ?: return null
        val wasNewest = events.last().id == eventId
        val remaining = events.filter { it.id != eventId }
        val previous = if (wasNewest) remaining.lastOrNull() else null

        val removed = RemovedEntry(event, wasNewest, totalPausedMs, pausedAt, previous?.pausedMs ?: 0L)
        val state = when {
            !wasNewest       -> copy(events = remaining)
            previous == null -> TimerState(remaining)
            else             -> TimerState(
                events        = remaining.dropLast(1) + previous.copy(pausedMs = 0L),
                totalPausedMs = previous.pausedMs
            )
        }
        return state to removed
    }

    /** Puts a removed entry back, along with the pause state it had. */
    fun restore(removed: RemovedEntry): TimerState {
        val event = removed.event
        if (events.any { it.id == event.id }) return this

        val earlier = events.filter { it.timestamp <= event.timestamp }
        val later   = events.filter { it.timestamp > event.timestamp }

        if (!removed.wasNewest) return copy(events = earlier + event + later)

        val earlierWithPause = if (earlier.isEmpty()) earlier
            else earlier.dropLast(1) + earlier.last().copy(pausedMs = removed.previousPausedMs)

        if (later.isNotEmpty()) {
            // A new session started before the undo, so the restored one is already finished
            val openPauseMs = removed.pausedAt?.let { later.first().timestamp - it } ?: 0L
            val finished = event.copy(pausedMs = removed.totalPausedMs + openPauseMs)
            return copy(events = earlierWithPause + finished + later)
        }

        if (removed.pausedAt != null) {
            return TimerState(earlierWithPause + event, removed.totalPausedMs, removed.pausedAt)
        }

        // Any pause made between the delete and the undo belongs to the restored session
        val pausedSinceMs = (totalPausedMs - removed.previousPausedMs).coerceAtLeast(0L)
        return TimerState(earlierWithPause + event, removed.totalPausedMs + pausedSinceMs, pausedAt)
    }
}
