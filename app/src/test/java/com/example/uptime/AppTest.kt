package com.example.uptime

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the whole app, starting from data saved by version 1.0. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AppTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Context>() as App

    private fun open(vararg hoursAgo: Long): ActivityScenario<MainActivity> {
        val now = System.currentTimeMillis()
        val events = hoursAgo.mapIndexed { i, hours ->
            val type = if (i == 0) "STARTED" else "RESTARTED"
            """{"id":"e$i","type":"$type","timestamp":${now - hours * 3_600_000},"pausedMs":0}"""
        }
        app.getSharedPreferences("uptime_prefs", Context.MODE_PRIVATE).edit(commit = true) {
            if (events.isNotEmpty()) putString("events", events.toString())
        }
        return ActivityScenario.launch(MainActivity::class.java)
    }

    /** History and insights are worked out off the main thread, so they can take a moment. */
    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private val entries get() = app.timerRepository.state.value.events

    @Test
    fun `history from version 1 is there after the update`() {
        open(100, 70, 50).use {
            compose.onNodeWithContentDescription("2d 2h 00m").assertIsDisplayed()
            compose.onNodeWithText("Your longest run yet").assertIsDisplayed()
            openLog()
            compose.onNodeWithText("1d 6h").assertIsDisplayed()
            compose.onNodeWithText("20h").assertIsDisplayed()
        }
    }

    private fun openLog() {
        compose.onNodeWithText("Log").performClick()
        waitForText("Started")
    }

    /** The buttons after a restart ignore the first moment, in case it was a double tap. */
    private fun waitOutDoubleTap() = compose.mainClock.advanceTimeBy(700)

    @Test
    fun `start, then restart and undo`() {
        open().use {
            compose.onNodeWithText("Start").performClick()
            compose.waitForIdle()
            // The app takes a second press within a second for a double tap
            app.timerRepository.update { state -> state.move(state.events[0].id, state.events[0].timestamp - 3_600_000) }
            compose.onNodeWithText("Restart").performClick()
            compose.waitForIdle()
            assertEquals(2, entries.size)

            compose.onNodeWithText("Last run was 1h").assertIsDisplayed()
            waitOutDoubleTap()
            compose.onNodeWithText("Undo").performClick()
            compose.waitForIdle()
            assertEquals(1, entries.size)
            compose.onNodeWithText("Restart").assertIsDisplayed()
        }
    }

    @Test
    fun `a restart that happened earlier`() {
        open(3).use {
            compose.onNodeWithText("Restart").performClick()
            compose.waitForIdle()
            waitOutDoubleTap()
            compose.onNodeWithText("It was earlier").performClick()
            compose.onNodeWithText("1 hour").performClick()
            compose.waitForIdle()

            val hoursAgo = (System.currentTimeMillis() - entries.last().timestamp) / 3_600_000.0
            assertEquals(1.0, hoursAgo, 0.01)
            compose.onNodeWithText("Last run was 2h").assertExists()
        }
    }

    @Test
    fun `delete an entry from the log and undo`() {
        open(100, 70, 50).use {
            openLog()
            compose.onNodeWithText("1d 6h").performClick()
            compose.onNodeWithText("Edit restart").assertIsDisplayed()
            compose.onNodeWithText("Delete").performClick()

            waitForText("2d 2h")
            assertEquals(listOf("e0", "e2"), entries.map { it.id })
            compose.onNodeWithText("Undo").performClick()
            waitForText("1d 6h")
            assertEquals(listOf("e0", "e1", "e2"), entries.map { it.id })
        }
    }

    @Test
    fun `pause from the log`() {
        open(100, 70, 50).use {
            openLog()
            compose.onNodeWithText("Pause").performClick()
            compose.onNodeWithText("Resume").assertIsDisplayed()
            assertTrue(app.timerRepository.state.value.isPaused)
        }
    }

    @Test
    fun `insights open and take a target`() {
        open(100, 70, 50).use {
            compose.onNodeWithText("Insights").performClick()
            waitForText("This is your longest run yet")
            compose.onNodeWithText("3 days").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("to your 3 day target", substring = true).assertExists()
        }
    }

    @Test
    fun `comes back to the same screen after Android closed it`() {
        open(100, 70, 50).use {
            openLog()
            it.recreate()
            waitForText("Started")
        }
    }
}
