package com.example.uptime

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
}
