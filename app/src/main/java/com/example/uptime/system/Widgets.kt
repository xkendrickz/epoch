package com.example.uptime.system

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.example.uptime.App

/** Android calls this when a widget is added and after the phone starts. */
abstract class TimerWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    /** The last copy is gone, so its alarm can go too. */
    override fun onDisabled(context: Context) = refresh(context)

    private fun refresh(context: Context) = (context.applicationContext as App).outsideApp.refresh()
}

/** The time and a Restart button, side by side. */
class WideWidget : TimerWidget()

/** The dial from the home screen. Opens the app. */
class DialWidget : TimerWidget()

/** Only the Restart button. */
class ButtonWidget : TimerWidget()
