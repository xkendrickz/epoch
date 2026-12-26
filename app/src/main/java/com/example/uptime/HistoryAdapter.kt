package com.example.uptime

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class HistoryAdapter(
    private val onEdit: (TimerEvent) -> Unit
) : ListAdapter<TimerEvent, HistoryAdapter.VH>(DIFF) {

    private val endedFmt = DateTimeFormatter.ofPattern("EEE d MMM")
    private var allEvents: List<TimerEvent> = emptyList()
    private var cachedSessions: List<Session> = emptyList()
    private var cachedMaxMs: Long = 1L
    private var cachedMedianMs: Long = 0L

    fun setAllEvents(events: List<TimerEvent>) {
        this.allEvents = events
        this.cachedSessions = SessionCalculator.buildSessions(events)
        val finishedSessions = cachedSessions.dropLast(1)
        this.cachedMaxMs = finishedSessions.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L

        val sortedDurations = finishedSessions.map { it.durationMs }.sorted()
        this.cachedMedianMs = if (sortedDurations.isNotEmpty()) {
            if (sortedDurations.size % 2 == 1) sortedDurations[sortedDurations.size / 2]
            else (sortedDurations[sortedDurations.size / 2 - 1] + sortedDurations[sortedDurations.size / 2]) / 2
        } else 0L
    }

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val progressBarFill: View     = view.findViewById(R.id.progressBarFill)
        val tvDuration:      TextView = view.findViewById(R.id.tvEventDuration)
        val tvEndedDate:     TextView = view.findViewById(R.id.tvEventEndedDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val event = getItem(position)
        val sessions = if (cachedSessions.isNotEmpty()) cachedSessions else SessionCalculator.buildSessions(currentList)
        val maxMs = if (cachedSessions.isNotEmpty()) cachedMaxMs else {
            val finished = sessions.dropLast(1)
            finished.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
        }
        val medianMs = if (cachedSessions.isNotEmpty()) cachedMedianMs else {
            val finished = sessions.dropLast(1)
            val sorted = finished.map { it.durationMs }.sorted()
            if (sorted.isNotEmpty()) {
                if (sorted.size % 2 == 1) sorted[sorted.size / 2]
                else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
            } else 0L
        }

        val session = sessions.firstOrNull { it.endMs == event.timestamp }

        if (session != null) {
            val ratio = (session.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0.12f, 1.0f)
            val totalTrackWidthPx = (46 * holder.itemView.context.resources.displayMetrics.density).toInt()
            val fillWidthPx = (totalTrackWidthPx * ratio).toInt()

            holder.progressBarFill.layoutParams = FrameLayout.LayoutParams(fillWidthPx, FrameLayout.LayoutParams.MATCH_PARENT)

            val colorRes = if (session.durationMs >= medianMs && medianMs > 0L) R.color.accent else R.color.accent_glow
            val colorInt = ContextCompat.getColor(holder.itemView.context, colorRes)
            holder.progressBarFill.background.mutate().setTint(colorInt)

            holder.tvDuration.text = StatsCalculator.fmtDur(session.durationMs)

            val endedLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(session.endMs), ZoneId.systemDefault())
            holder.tvEndedDate.text = "Ended ${endedFmt.format(endedLdt)}"
        } else {
            holder.progressBarFill.layoutParams = FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT)
            holder.tvDuration.text = ""
            val startLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(event.timestamp), ZoneId.systemDefault())
            holder.tvEndedDate.text = "Started ${endedFmt.format(startLdt)}"
        }

        holder.itemView.setOnClickListener {
            onEdit(event)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<TimerEvent>() {
            override fun areItemsTheSame(a: TimerEvent, b: TimerEvent) = a.id == b.id
            override fun areContentsTheSame(a: TimerEvent, b: TimerEvent) = a == b
        }
    }
}
