package com.example.uptime.domain

import kotlinx.serialization.Serializable

/** A deleted entry, plus the pause state needed to put it back exactly as it was. */
data class RemovedEntry(
    val event: TimerEvent,
    val wasNewest: Boolean,
    val totalPausedMs: Long,
    val pausedAt: Long?,
    val previousPausedMs: Long
)

/** The latest press of restart, plus the pause state needed to undo it exactly. */
@Serializable
data class LastRestart(
    val eventId: String,
    val previousEventId: String,
    val pressedAt: Long,
    val previousTotalPausedMs: Long,
    val previousPausedAt: Long?
)

sealed interface MoveProblem {
    data object InFuture : MoveProblem
    data class NotAfter(val timestamp: Long) : MoveProblem
    data class NotBefore(val timestamp: Long) : MoveProblem
}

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

    val hasTimer: Boolean get() = events.isNotEmpty()
    val isPaused: Boolean get() = pausedAt != null

    /** When the running session began, moved forward by the time it spent paused. */
    val effectiveStart: Long? get() = events.lastOrNull()?.let { it.timestamp + totalPausedMs }

    /** The moment the running session has counted up to: now, or when it was paused. */
    fun countedUntil(now: Long): Long = pausedAt ?: now

    fun elapsedMs(now: Long): Long =
        effectiveStart?.let { (countedUntil(now) - it).coerceAtLeast(0L) } ?: 0L

    /** Begins the first session. Does nothing if there already is one. */
    fun start(now: Long): TimerState =
        if (hasTimer) this
        else TimerState(listOf(TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = now)))

    /** Finishes the running session, keeping its paused time, and begins the next one. */
    fun restart(now: Long): TimerState {
        val finishing = events.lastOrNull() ?: return start(now)
        // Entries stay in order even if the phone's clock was set back
        val at = now.coerceAtLeast(finishing.timestamp + 1)
        val openPauseMs = pausedAt?.let { (at - it).coerceAtLeast(0L) } ?: 0L
        val finished = finishing.copy(pausedMs = totalPausedMs + openPauseMs)
        val next = TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = at)
        return TimerState(events.dropLast(1) + finished + next)
    }

    /** Takes back a restart, or returns the same state if something newer has replaced it. */
    fun undo(restart: LastRestart): TimerState {
        if (events.lastOrNull()?.id != restart.eventId) return this
        val previous = events.getOrNull(events.lastIndex - 1)
        if (previous?.id != restart.previousEventId) return remove(restart.eventId)?.first ?: this
        return TimerState(
            events = events.dropLast(2) + previous.copy(pausedMs = 0L),
            totalPausedMs = restart.previousTotalPausedMs,
            pausedAt = restart.previousPausedAt
        )
    }

    /** Adds a restart that was missed. The caller has checked the time with [checkInsert]. */
    fun insert(timestamp: Long): TimerState {
        val newest = events.lastOrNull() ?: return start(timestamp)
        if (timestamp > newest.timestamp) {
            // It splits the running session. A pause that is still open stays with the newer part.
            val split = copy(pausedAt = pausedAt?.takeIf { it < timestamp }).restart(timestamp)
            return if (pausedAt != null) split.copy(pausedAt = maxOf(pausedAt, timestamp)) else split
        }
        if (timestamp < events.first().timestamp) {
            val first = TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = timestamp)
            val second = events.first().copy(type = TimerEvent.EventType.RESTARTED)
            return copy(events = listOf(first, second) + events.drop(1))
        }
        val added = TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = timestamp)
        return copy(events = (events + added).sortedBy { it.timestamp })
    }

    fun checkInsert(timestamp: Long, now: Long): MoveProblem? = when {
        timestamp > now -> MoveProblem.InFuture
        events.any { it.timestamp == timestamp } -> MoveProblem.NotAfter(timestamp)
        else -> null
    }

    fun pause(now: Long): TimerState =
        if (!hasTimer || isPaused) this else copy(pausedAt = now)

    fun resume(now: Long): TimerState {
        val since = pausedAt ?: return this
        return copy(totalPausedMs = totalPausedMs + (now - since).coerceAtLeast(0L), pausedAt = null)
    }

    /** Says why an entry can't be moved to [timestamp], or null if it can. */
    fun checkMove(eventId: String, timestamp: Long, now: Long): MoveProblem? {
        val index = events.indexOfFirst { it.id == eventId }
        val previous = events.getOrNull(index - 1)
        val next = events.getOrNull(index + 1)
        return when {
            timestamp > now -> MoveProblem.InFuture
            previous != null && timestamp <= previous.timestamp -> MoveProblem.NotAfter(previous.timestamp)
            next != null && timestamp >= next.timestamp -> MoveProblem.NotBefore(next.timestamp)
            else -> null
        }
    }

    fun move(eventId: String, timestamp: Long): TimerState =
        copy(events = events.map { if (it.id == eventId) it.copy(timestamp = timestamp) else it }
            .sortedBy { it.timestamp })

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
