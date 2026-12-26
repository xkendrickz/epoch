package com.example.uptime.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.uptime.data.ThemeRepository
import com.example.uptime.data.TimerRepository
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
            ThemeRepository(prefs),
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
        assertEquals("1m", viewModel.clock.value.hero)

        screen.cancel()
        assertEquals(0, wakeUpsDuring(24 * 3_600_000L))

        backgroundScope.showHome()
        runCurrent()
        assertEquals("1d", viewModel.clock.value.hero)
        assertEquals("00h 01m", viewModel.clock.value.mid)
    }

    @Test
    fun `a paused or unset timer never wakes up`() = scope.runTest {
        backgroundScope.showHome()
        assertEquals(0, wakeUpsDuring(60_000))

        viewModel.start()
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
    fun `undoing a restart brings a paused timer back paused`() = scope.runTest {
        timer.update { it.start(START - 60_000).pause(START - 20_000) }
        val before = timer.state.value

        viewModel.restart()
        assertEquals(2, timer.state.value.events.size)
        viewModel.messages.first().undo()

        assertEquals(before, timer.state.value)
    }

    @Test
    fun `undoing a restart after pausing still removes only the restart`() = scope.runTest {
        timer.update { it.start(START - 60_000) }
        val firstId = timer.state.value.events.single().id

        viewModel.restart()
        viewModel.togglePause()
        viewModel.messages.first().undo()

        assertEquals(listOf(firstId), timer.state.value.events.map { it.id })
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
