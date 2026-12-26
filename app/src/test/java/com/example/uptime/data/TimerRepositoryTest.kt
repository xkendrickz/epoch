package com.example.uptime.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.example.uptime.domain.TimerEvent
import com.example.uptime.domain.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TimerRepositoryTest {

    private val prefs: SharedPreferences =
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test", Context.MODE_PRIVATE)

    /** Laid out the way version 1.0 saved it on a phone. */
    private val savedByVersion1 =
        """[{"id":"a","pausedMs":50,"timestamp":1000,"type":"STARTED"},""" +
            """{"id":"b","pausedMs":0,"timestamp":9000,"type":"RESTARTED"}]"""

    @Test
    fun `reads history and pause saved by version 1`() {
        prefs.edit {
            putString("events", savedByVersion1)
            putLong("paused_at", 12_000)
            putLong("total_paused_ms", 700)
        }

        val expected = TimerState(
            events = listOf(
                TimerEvent("a", TimerEvent.EventType.STARTED, 1000, pausedMs = 50),
                TimerEvent("b", TimerEvent.EventType.RESTARTED, 9000)
            ),
            totalPausedMs = 700,
            pausedAt = 12_000
        )
        assertEquals(expected, TimerRepository(prefs).state.value)
    }

    @Test
    fun `saves the same keys and fields version 1 used`() {
        prefs.edit { putString("events", savedByVersion1) }

        TimerRepository(prefs).update { it.pause(now = 12_000) }

        assertEquals(
            """[{"id":"a","type":"STARTED","timestamp":1000,"pausedMs":50},""" +
                """{"id":"b","type":"RESTARTED","timestamp":9000,"pausedMs":0}]""",
            prefs.getString("events", null)
        )
        assertEquals(12_000, prefs.getLong("paused_at", 0))
        assertEquals(0, prefs.getLong("total_paused_ms", -1))
    }

    @Test
    fun `reads older entries with extra or missing fields`() {
        prefs.edit { putString("events", """[{"id":"a","type":"STARTED","timestamp":1000,"label":""}]""") }

        assertEquals(
            listOf(TimerEvent("a", TimerEvent.EventType.STARTED, 1000)),
            TimerRepository(prefs).state.value.events
        )
    }

    @Test
    fun `every change survives closing the app`() {
        val first = TimerRepository(prefs)
        first.update { it.start(now = 1_000) }
        first.update { it.pause(now = 2_000) }
        first.update { it.resume(now = 5_000) }
        first.update { it.restart(now = 9_000) }
        first.update { it.pause(now = 10_000) }

        val reopened = TimerRepository(prefs).state.value

        assertEquals(first.state.value, reopened)
        assertEquals(3_000, reopened.events.first().pausedMs)
        assertEquals(10_000L, reopened.pausedAt)
    }

    @Test
    fun `unreadable history is set aside instead of overwritten`() {
        prefs.edit { putString("events", "not json") }

        val repository = TimerRepository(prefs)
        assertTrue(repository.state.value.events.isEmpty())
        repository.update { it.start(now = 1_000) }

        assertEquals("not json", prefs.getString("events_unreadable_backup", null))
    }

    @Test
    fun `a restart can be undone exactly, even after the app was closed`() {
        val first = TimerRepository(prefs)
        first.update { it.start(now = 0).pause(now = 50_000) }
        val before = first.state.value
        first.restart(now = 90_000)
        assertEquals(40_000, first.state.value.events[0].pausedMs)

        val second = TimerRepository(prefs)
        second.undoRestart()
        assertEquals(before, second.state.value)
        assertNull(second.lastRestart.value)
    }

    @Test
    fun `a double tap restarts once`() {
        val timer = TimerRepository(prefs)
        timer.update { it.start(now = 0) }
        timer.restart(now = 90_000)
        timer.restart(now = 90_400)
        assertEquals(2, timer.state.value.events.size)
        timer.restart(now = 95_000)
        assertEquals(3, timer.state.value.events.size)
    }

    @Test
    fun `a restart can be moved earlier and still be undone`() {
        val timer = TimerRepository(prefs)
        timer.update { it.start(now = 0) }
        val before = timer.state.value
        timer.restart(now = 900_000)

        assertTrue(timer.moveLastRestart(600_000))
        assertTrue(timer.moveLastRestart(300_000))
        assertEquals(listOf(0L, 300_000L), timer.state.value.events.map { it.timestamp })
        assertFalse(timer.moveLastRestart(0))
        assertFalse(timer.moveLastRestart(900_001))

        timer.undoRestart()
        assertEquals(before, timer.state.value)
    }

    @Test
    fun `deleting the restart leaves nothing to undo`() {
        val timer = TimerRepository(prefs)
        timer.update { it.start(now = 0) }
        timer.restart(now = 90_000)
        timer.update { it.remove(it.events.last().id)!!.first }
        val after = timer.state.value
        timer.undoRestart()
        assertEquals(after, timer.state.value)
    }

    @Test
    fun `tells about changes only when something changed`() {
        var changes = 0
        val timer = TimerRepository(prefs) { changes++ }
        timer.update { it.start(now = 0) }
        timer.update { it }
        timer.restart(now = 90_000)
        assertEquals(2, changes)
    }
}
