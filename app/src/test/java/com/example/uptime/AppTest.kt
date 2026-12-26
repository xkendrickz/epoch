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
            compose.onNodeWithText("2d").assertIsDisplayed()
            compose.onNodeWithText("1d 6h").assertIsDisplayed()
            compose.onNodeWithText("See all").performScrollTo().performClick()
            waitForText("3 entries")
        }
    }

    @Test
    fun `start, then restart and undo`() {
        open().use {
            compose.onNodeWithText("▶  START").performClick()
            compose.onNodeWithText("↺  Restart").performClick()
            compose.waitForIdle()
            assertEquals(2, entries.size)

            compose.onNodeWithText("UNDO").performClick()
            compose.waitForIdle()
            assertEquals(1, entries.size)
        }
    }

    @Test
    fun `delete an entry from the history and undo`() {
        open(100, 70, 50).use {
            compose.onNodeWithText("See all").performScrollTo().performClick()
            waitForText("3 entries")
            compose.onNodeWithText("1d 6h").performClick()
            compose.onNodeWithText("Edit Restart Time").assertIsDisplayed()
            compose.onNodeWithText("🗑  DELETE EVENT").performScrollTo().performClick()
            compose.onNodeWithText("Delete").performClick()

            waitForText("2 entries")
            compose.onNodeWithText("UNDO").performClick()
            waitForText("3 entries")
            assertEquals(listOf("e0", "e1", "e2"), entries.map { it.id })
        }
    }

    @Test
    fun `insights open`() {
        open(100, 70, 50).use {
            compose.onNodeWithContentDescription("View insights").performClick()
            waitForText("Gaps between events")
            compose.onNodeWithText("← BACK").performClick()
            compose.onNodeWithText("See all").assertExists()
        }
    }

    @Test
    fun `comes back to the same screen after Android closed it`() {
        open(100, 70, 50).use {
            compose.onNodeWithText("See all").performScrollTo().performClick()
            waitForText("3 entries")
            it.recreate()
            waitForText("3 entries")
        }
    }
}
