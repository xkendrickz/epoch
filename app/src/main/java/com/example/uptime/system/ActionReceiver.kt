package com.example.uptime.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.uptime.App

/** Receives presses on the widgets, the alarms, and restarts or clock changes of the phone. */
class ActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        when (intent.action) {
            RESTART -> app.timerRepository.restart(System.currentTimeMillis())
            UNDO -> {
                // A double tap on Restart must not undo it again
                val pressedAt = app.timerRepository.lastRestart.value?.pressedAt ?: 0L
                if (System.currentTimeMillis() - pressedAt > IGNORE_TAPS_MS) app.timerRepository.undoRestart()
            }
            TARGET -> app.outsideApp.announceTarget()
        }
        app.outsideApp.refresh()
    }

    companion object {
        const val RESTART = "restart"
        const val UNDO = "undo"
        const val REFRESH = "refresh"
        const val TARGET = "target"
        const val IGNORE_TAPS_MS = 1_000L

        fun intent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
