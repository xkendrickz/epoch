package com.example.uptime.system

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.uptime.App
import com.example.uptime.R
import com.example.uptime.domain.TimeFormatter

/** Restarts from Quick Settings. For a minute after that, another tap takes it back. */
class RestartTile : TileService() {

    private val handler = Handler(Looper.getMainLooper())
    private val timer get() = (application as App).timerRepository

    private val undoLeftMs: Long
        get() = timer.lastRestart.value?.let { it.pressedAt + UNDO_MS - System.currentTimeMillis() } ?: 0L

    override fun onStartListening() = show()

    override fun onStopListening() = handler.removeCallbacksAndMessages(null)

    override fun onClick() {
        val undoLeft = undoLeftMs
        when {
            undoLeft > UNDO_MS - ActionReceiver.IGNORE_TAPS_MS -> return // A double tap
            undoLeft > 0 -> timer.undoRestart()
            else -> timer.restart(System.currentTimeMillis())
        }
        show()
    }

    private fun show() {
        val tile = qsTile ?: return
        val state = timer.state.value
        val undoLeft = undoLeftMs
        val detail = when {
            undoLeft > 0 -> getString(R.string.tile_undo)
            !state.hasTimer -> getString(R.string.start)
            else -> TimeFormatter.duration(state.elapsedMs(System.currentTimeMillis()))
        }
        tile.state = if (state.hasTimer && !state.isPaused) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.restart)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = detail else tile.label = detail
        tile.contentDescription = "${getString(R.string.restart)}, $detail"
        tile.updateTile()

        handler.removeCallbacksAndMessages(null)
        if (undoLeft > 0) handler.postDelayed(::show, undoLeft)
    }

    private companion object {
        const val UNDO_MS = 60_000L
    }
}
