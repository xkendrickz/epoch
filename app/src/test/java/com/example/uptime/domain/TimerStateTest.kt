package com.example.uptime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateTest {

    private val min = 60_000L

    private val first  = TimerEvent("first", TimerEvent.EventType.STARTED, timestamp = 0L)
    private val second = TimerEvent("second", TimerEvent.EventType.RESTARTED, timestamp = 100 * min)
    private val third  = TimerEvent("third", TimerEvent.EventType.RESTARTED, timestamp = 200 * min)

    private fun TimerState.removeAndRestore(id: String): TimerState {
        val (after, removed) = remove(id)!!
        return after.restore(removed)
    }

    @Test
    fun `undo keeps the pause of the session before the deleted one`() {
        val before = TimerState(listOf(first.copy(pausedMs = 10 * min), second))
        assertEquals(before, before.removeAndRestore("second"))
    }

    @Test
    fun `undo keeps the paused time of the deleted session`() {
        val before = TimerState(listOf(first, second), totalPausedMs = 5 * min)
        assertEquals(before, before.removeAndRestore("second"))
    }

    @Test
    fun `undo returns to paused when the timer was paused`() {
        val before = TimerState(listOf(first, second), totalPausedMs = 5 * min, pausedAt = 150 * min)
        assertEquals(before, before.removeAndRestore("second"))
    }

    @Test
    fun `undo restores the only entry with its pause`() {
        val before = TimerState(listOf(first), totalPausedMs = 5 * min, pausedAt = 50 * min)
        assertEquals(before, before.removeAndRestore("first"))
    }

    @Test
    fun `undo of an older entry leaves the running session alone`() {
        val before = TimerState(
            listOf(first, second.copy(pausedMs = 3 * min), third),
            totalPausedMs = 5 * min,
            pausedAt = 250 * min
        )
        assertEquals(before, before.removeAndRestore("second"))
    }

    @Test
    fun `deleting the newest entry resumes the session before it`() {
        val before = TimerState(
            listOf(first.copy(pausedMs = 10 * min), second),
            totalPausedMs = 5 * min,
            pausedAt = 150 * min
        )
        val after = before.remove("second")!!.first
        assertEquals(TimerState(listOf(first), totalPausedMs = 10 * min), after)
    }

    @Test
    fun `deleting the only entry clears the pause`() {
        val after = TimerState(listOf(first), totalPausedMs = 5 * min, pausedAt = 50 * min).remove("first")!!.first
        assertEquals(TimerState(emptyList()), after)
    }

    @Test
    fun `a pause made between delete and undo counts for the restored session`() {
        val before = TimerState(listOf(first.copy(pausedMs = 10 * min), second), totalPausedMs = 5 * min)
        val (after, removed) = before.remove("second")!!

        val restored = after.copy(totalPausedMs = 12 * min, pausedAt = 160 * min).restore(removed)

        assertEquals(before.copy(totalPausedMs = 7 * min, pausedAt = 160 * min), restored)
    }

    @Test
    fun `undo after a new start keeps the new session running`() {
        val before = TimerState(listOf(first), totalPausedMs = 5 * min, pausedAt = 80 * min)
        val removed = before.remove("first")!!.second

        val restored = TimerState(listOf(second)).restore(removed)

        assertEquals(TimerState(listOf(first.copy(pausedMs = 25 * min), second)), restored)
    }

    @Test
    fun `removing an unknown entry does nothing and restoring twice adds it once`() {
        val before = TimerState(listOf(first, second))
        assertNull(before.remove("missing"))

        val (after, removed) = before.remove("second")!!
        val restored = after.restore(removed)
        assertEquals(restored, restored.restore(removed))
        assertTrue(restored.events.count { it.id == "second" } == 1)
    }

    @Test
    fun `restart keeps an open pause with the finished session`() {
        val paused = TimerState(listOf(first), totalPausedMs = 5 * min, pausedAt = 80 * min)

        val after = paused.restart(100 * min)

        assertEquals(listOf(25 * min, 0L), after.events.map { it.pausedMs })
        assertEquals(0L, after.elapsedMs(100 * min))
        assertEquals(false, after.isPaused)
    }

    @Test
    fun `restart keeps entries in order when the phone clock was set back`() {
        val after = TimerState(listOf(first, second)).restart(50 * min)
        assertEquals(after.events.sortedBy { it.timestamp }, after.events)
        assertEquals(3, after.events.size)
    }

    @Test
    fun `paused time is not counted`() {
        val state = TimerState(listOf(first)).pause(10 * min)
        assertEquals(10 * min, state.elapsedMs(40 * min))

        val resumed = state.resume(40 * min)
        assertEquals(15 * min, resumed.elapsedMs(45 * min))
    }

    @Test
    fun `an entry can only move between its neighbours and not into the future`() {
        val state = TimerState(listOf(first, second, third))
        val now = 300 * min

        assertNull(state.checkMove("second", 150 * min, now))
        assertEquals(MoveProblem.NotAfter(0L), state.checkMove("second", 0L, now))
        assertEquals(MoveProblem.NotBefore(200 * min), state.checkMove("second", 200 * min, now))
        assertEquals(MoveProblem.InFuture, state.checkMove("third", now + 1, now))
        assertEquals(150 * min, state.move("second", 150 * min).events[1].timestamp)
    }

    @Test
    fun `a missed restart splits the running session`() {
        val state = TimerState(listOf(first, second), totalPausedMs = 5 * min).insert(150 * min)
        assertEquals(listOf(0L, 100 * min, 150 * min), state.events.map { it.timestamp })
        assertEquals(5 * min, state.events[1].pausedMs)
        assertEquals(0L, state.totalPausedMs)
    }

    @Test
    fun `a missed restart leaves a paused timer paused`() {
        val paused = TimerState(listOf(first), pausedAt = 100 * min)
        assertEquals(100 * min, paused.insert(50 * min).pausedAt)

        val during = paused.insert(150 * min)
        assertEquals(150 * min, during.pausedAt)
        assertEquals(50 * min, during.events[0].pausedMs)
    }

    @Test
    fun `a missed restart can go between or before the others`() {
        val state = TimerState(listOf(second, third))
        assertEquals(listOf("second", "third"), state.insert(150 * min).events.map { it.id }.filter { it.length < 10 })

        val earlier = state.insert(0L)
        assertEquals(
            listOf(TimerEvent.EventType.STARTED, TimerEvent.EventType.RESTARTED, TimerEvent.EventType.RESTARTED),
            earlier.events.map { it.type }
        )
    }

    @Test
    fun `a missed restart can't be in the future or at the same moment as another`() {
        val state = TimerState(listOf(first, second))
        assertEquals(MoveProblem.InFuture, state.checkInsert(201 * min, now = 200 * min))
        assertEquals(MoveProblem.NotAfter(100 * min), state.checkInsert(100 * min, now = 200 * min))
        assertNull(state.checkInsert(150 * min, now = 200 * min))
    }
}
