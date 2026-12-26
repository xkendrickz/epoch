package com.example.uptime.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.uptime.MainActivity
import com.example.uptime.R
import com.example.uptime.data.TargetRepository
import com.example.uptime.data.TimerRepository
import com.example.uptime.domain.WidgetClock

/**
 * Keeps everything that shows the timer outside the app up to date.
 *
 * It runs after a change, and at the few moments when a widget has something new to show. Its alarms
 * never wake a sleeping phone; they wait until it is next in use. Without a widget or a target there
 * are no alarms at all.
 */
class OutsideApp(
    private val context: Context,
    private val timer: TimerRepository,
    private val target: TargetRepository,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = NotificationManagerCompat.from(context)

    fun refresh() {
        val time = now()
        val state = timer.state.value
        val undoLeft = timer.lastRestart.value?.let { it.pressedAt + UNDO_MS - time }?.takeIf { it in 1..UNDO_MS } ?: 0L

        val views = WidgetViews(context, state, time, canUndo = undoLeft > 0)
        val hasText = update(WideWidget::class.java, views::wide)
        val hasDial = update(DialWidget::class.java, views::dial)
        val hasButton = update(ButtonWidget::class.java, views::button)
        TileService.requestListeningState(context, ComponentName(context, RestartTile::class.java))

        val isRunning = state.hasTimer && !state.isPaused
        val elapsed = state.elapsedMs(time)
        val next = WidgetClock.nextRefreshIn(
            elapsedMs = elapsed,
            isRunning = isRunning,
            undoLeftMs = if (hasText || hasButton) undoLeft else 0L,
            hasDial = hasDial,
            hasText = hasText
        )
        schedule(ActionReceiver.REFRESH, next?.let { time + it })

        val targetMs = target.days.value * WidgetClock.DAY_MS
        val isAhead = isRunning && targetMs > elapsed
        schedule(ActionReceiver.TARGET, if (isAhead) time + targetMs - elapsed else null)
        if (targetMs == 0L || targetMs > elapsed) notifications.cancel(TARGET_NOTIFICATION)
    }

    /** Called when the alarm for the target goes off. The timer may have changed just before that. */
    fun announceTarget() {
        val days = target.days.value
        val state = timer.state.value
        if (days == 0 || state.isPaused || state.elapsedMs(now()) < days * WidgetClock.DAY_MS) return
        if (!notifications.areNotificationsEnabled()) return

        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(TARGET_CHANNEL, context.getString(R.string.target_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val notification = NotificationCompat.Builder(context, TARGET_CHANNEL)
            .setSmallIcon(R.drawable.ic_mark)
            .setColor(context.getColor(R.color.main))
            .setContentTitle("$days days")
            .setContentText(context.getString(R.string.target_reached))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        try {
            notifications.notify(TARGET_NOTIFICATION, notification)
        } catch (_: SecurityException) {
            // Notifications were turned off a moment ago, which is fine
        }
    }

    /** Updates every copy of a widget. Returns false when there is none. */
    private fun update(widget: Class<*>, views: () -> RemoteViews): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        val ids = manager.getAppWidgetIds(ComponentName(context, widget))
        if (ids.isEmpty()) return false
        manager.updateAppWidget(ids, views())
        return true
    }

    private fun schedule(action: String, at: Long?) {
        val intent = ActionReceiver.intent(context, action)
        if (at != null) alarms.setWindow(AlarmManager.RTC, at, ALARM_WINDOW_MS, intent) else alarms.cancel(intent)
    }

    companion object {
        /** Widgets offer Undo for longer than the app does, because alarms aren't exact to the minute. */
        const val UNDO_MS = 10 * 60_000L
        private const val ALARM_WINDOW_MS = 10 * 60_000L
        private const val TARGET_CHANNEL = "target"
        private const val TARGET_NOTIFICATION = 1

        fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
