package com.example.uptime.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.uptime.data.TargetRepository
import com.example.uptime.data.TimerRepository
import com.example.uptime.domain.TimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TimerViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val prefs: SharedPreferences =
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test", Context.MODE_PRIVATE)
    private val timer = TimerRepository(prefs)

    /** Every look at the clock is one piece of work, so this counts how often the app wakes up. */
    private var wakeUps = 0

    private val viewModel by lazy {
        TimerViewModel(
            timer,
            TargetRepository(prefs),
            now = { wakeUps++; START + dispatcher.scheduler.currentTime },
            background = dispatcher
        )
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun CoroutineScope.showHome(): Job = launch {
        launch { viewModel.clock.collect {} }
        launch { viewModel.home.collect {} }
        launch { viewModel.justRestarted.collect {} }
    }

    private fun wakeUpsDuring(millis: Long): Int {
        scope.runCurrent()
        wakeUps = 0
        scope.advanceTimeBy(millis)
        scope.runCurrent()
        return wakeUps
    }

    @Test
    fun `wakes once a second on screen and never off screen`() = scope.runTest {
        timer.update { it.start(START) }
        val screen = backgroundScope.showHome()
        assertEquals(61, wakeUpsDuring(60_000)) // 60 seconds and 1 minute
        assertEquals("1m", viewModel.clock.value.big)

        screen.cancel()
        assertEquals(0, wakeUpsDuring(24 * 3_600_000L))

        backgroundScope.showHome()
        runCurrent()
        assertEquals("1d", viewModel.clock.value.big)
        assertEquals("0h 01m", viewModel.clock.value.small)
    }

    @Test
    fun `wakes once a minute after the first hour`() = scope.runTest {
        timer.update { it.start(START - 3_600_000) }
        backgroundScope.showHome()
        assertEquals(20, wakeUpsDuring(600_000)) // The dial and the sentence below it, 10 minutes each
    }

    @Test
    fun `a paused or unset timer never wakes up`() = scope.runTest {
        backgroundScope.showHome()
        assertEquals(0, wakeUpsDuring(60_000))

        viewModel.restart()
        advanceTimeBy(5_000)
        viewModel.togglePause()
        assertEquals(0, wakeUpsDuring(60_000))
        assertEquals("05s", viewModel.clock.value.small)
    }

    @Test
    fun `the clock changes exactly when a second has passed`() = scope.runTest {
        timer.update { it.start(START - 300) }
        backgroundScope.showHome()
        advanceTimeBy(700)
        assertEquals("00s", viewModel.clock.value.small)
        runCurrent()
        assertEquals("01s", viewModel.clock.value.small)
    }

    @Test
    fun `a restart can be corrected for a minute`() = scope.runTest {
        timer.update { it.start(START - 3 * 3_600_000) }
        backgroundScope.showHome()
        runCurrent()
        assertNull(viewModel.justRestarted.value)

        viewModel.restart()
        runCurrent()
        assertEquals("Last run was 3h", viewModel.justRestarted.value?.summary)
        assertEquals(179L, viewModel.justRestarted.value?.maxMinutesAgo)

        viewModel.restartedMinutesAgo(60)
        advanceTimeBy(59_000)
        runCurrent()
        assertEquals("Last run was 2h", viewModel.justRestarted.value?.summary)
        assertEquals("1h", viewModel.clock.value.big)

        advanceTimeBy(1_000)
        runCurrent()
        assertNull(viewModel.justRestarted.value)
    }

    @Test
    fun `a picked time that hasn't come yet means yesterday`() = scope.runTest {
        timer.update { it.start(START - 48 * 3_600_000L) }
        viewModel.restart()
        val later = TimeFormatter.localTime(START + 3_600_000)

        assertTrue(viewModel.restartedAt(later.hour, later.minute))
        val moved = timer.state.value.events.last().timestamp
        assertTrue(moved in START - 23 * 3_600_000L - 60_000..START - 23 * 3_600_000L)
    }

    @Test
    fun `the target changes the home screen`() = scope.runTest {
        timer.update { it.start(START - 24 * 3_600_000L) }
        backgroundScope.showHome()
        viewModel.setTarget(3)
        runCurrent()
        assertEquals("2d to your 3 day target", viewModel.home.value.summary)
    }

    @Test
    fun `a deleted entry comes back with undo`() = scope.runTest {
        timer.update { it.start(START - 60_000).restart(START - 30_000) }
        val before = timer.state.value

        viewModel.deleteEvent(before.events.last().id)
        assertEquals(1, timer.state.value.events.size)
        viewModel.messages.first().undo()

        assertEquals(before, timer.state.value)
    }

    @Test
    fun `an entry is only moved when the new time is allowed`() = scope.runTest {
        timer.update { it.start(START - 60_000) }
        val event = timer.state.value.events.single()

        assertTrue(viewModel.moveEvent(event.id, START + 60_000) != null)
        assertEquals(event, timer.state.value.events.single())
        assertNull(viewModel.moveEvent(event.id, START - 120_000))
        assertEquals(START - 120_000, timer.state.value.events.single().timestamp)
    }

    private companion object {
        const val START = 1_790_000_000_000L
    }
}
