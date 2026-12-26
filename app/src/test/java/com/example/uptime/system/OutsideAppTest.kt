package com.example.uptime.system

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.uptime.App
import com.example.uptime.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Runs the widgets, the alarms and the notification against a simulated phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OutsideAppTest {

    private val app = ApplicationProvider.getApplicationContext<Context>() as App
    private val timer = app.timerRepository
    private val widgets = shadowOf(AppWidgetManager.getInstance(app))
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val hour = 3_600_000L

    private fun startedHoursAgo(hours: Long) = timer.update { it.start(System.currentTimeMillis() - hours * hour) }

    private fun send(action: String) = ActionReceiver().onReceive(app, Intent(action))

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun View.shows(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    /** Moves the press of Restart into the past, because these tests don't wait. */
    private fun restartedAgo(millis: Long) = timer.restart(System.currentTimeMillis() - millis)

    @Test
    fun `no alarms without a widget or a target`() {
        startedHoursAgo(50)
        restartedAgo(5_000)
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test
    fun `alarms never wake the phone`() {
        widgets.createWidget(WideWidget::class.java, R.layout.widget_wide)
        startedHoursAgo(50)
        app.targetRepository.set(3)
        assertEquals(2, alarms.scheduledAlarms.size)
        assertEquals(setOf(AlarmManager.RTC), alarms.scheduledAlarms.map { it.type }.toSet())
    }

    @Test
    fun `restart and undo from a widget`() {
        val id = widgets.createWidget(WideWidget::class.java, R.layout.widget_wide)
        startedHoursAgo(86)
        val before = timer.state.value
        assertEquals("3d 14h", widgets.getViewFor(id).text(R.id.time))

        send(ActionReceiver.RESTART)
        assertEquals(2, timer.state.value.events.size)
        assertEquals(true, widgets.getViewFor(id).shows(R.id.undo))
        assertEquals(true, widgets.getViewFor(id).shows(R.id.counter))

        send(ActionReceiver.UNDO) // Too soon, so it is taken for a double tap
        assertEquals(2, timer.state.value.events.size)
        timer.undoRestart()
        restartedAgo(5_000)
        send(ActionReceiver.UNDO)
        assertEquals(before, timer.state.value)
        assertEquals(true, widgets.getViewFor(id).shows(R.id.restart))
        assertEquals("3d 14h", widgets.getViewFor(id).text(R.id.time))
    }

    @Test
    fun `the dial shows days and hours`() {
        val id = widgets.createWidget(DialWidget::class.java, R.layout.widget_dial)
        startedHoursAgo(86)
        assertEquals("3d", widgets.getViewFor(id).text(R.id.days))
        assertEquals("14h", widgets.getViewFor(id).text(R.id.hours))
    }

    @Test
    fun `one notification when the target is reached, gone after a restart`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
        app.targetRepository.set(3)
        startedHoursAgo(71)
        send(ActionReceiver.TARGET)
        assertEquals(0, shown.size())

        timer.update { it.move(it.events[0].id, it.events[0].timestamp - hour) }
        send(ActionReceiver.TARGET)
        assertEquals(1, shown.size())
        assertNull(alarms.scheduledAlarms.firstOrNull())

        restartedAgo(0)
        assertEquals(0, shown.size())
        assertEquals(1, alarms.scheduledAlarms.size)
    }
}
