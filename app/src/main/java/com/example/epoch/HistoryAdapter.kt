package com.example.epoch

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class HistoryAdapter(
    private val onEdit: (TimerEvent) -> Unit,
    private val onDelete: (TimerEvent) -> Unit
) : ListAdapter<TimerEvent, HistoryAdapter.VH>(DIFF) {

    private val dtFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm:ss")

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvType:    TextView     = view.findViewById(R.id.tvEventType)
        val tvTime:    TextView     = view.findViewById(R.id.tvEventTime)
        val tvElapsed: TextView     = view.findViewById(R.id.tvEventElapsed)
        val btnEdit:   ImageButton  = view.findViewById(R.id.btnEditEvent)
        val btnDel:    ImageButton  = view.findViewById(R.id.btnDeleteEvent)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val event = getItem(position)
        val sortedList = currentList.sortedBy { it.timestamp }
        val sortedPos  = sortedList.indexOf(event)

        holder.tvType.text = when (event.type) {
            TimerEvent.EventType.STARTED   -> "Started"
            TimerEvent.EventType.RESTARTED -> "Restarted"
        }

        val ldt = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(event.timestamp), ZoneId.systemDefault()
        )
        holder.tvTime.text = dtFormatter.format(ldt)

        val nextEvent = sortedList.getOrNull(sortedPos + 1)
        if (nextEvent == null) {
            holder.tvElapsed.text = "Current session"
        } else {
            holder.tvElapsed.text = "Lasted: " + TimeFormatter.format(event.timestamp, nextEvent.timestamp)
        }

        holder.btnEdit.setOnClickListener {
            // Animate press
            it.animate().scaleX(0.85f).scaleY(0.85f).setDuration(80).withEndAction {
                it.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
            }.start()
            onEdit(event)
        }
        holder.btnDel.setOnClickListener {
            it.animate().scaleX(0.85f).scaleY(0.85f).setDuration(80).withEndAction {
                it.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
            }.start()
            onDelete(event)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<TimerEvent>() {
            override fun areItemsTheSame(a: TimerEvent, b: TimerEvent) = a.id == b.id
            override fun areContentsTheSame(a: TimerEvent, b: TimerEvent) = a == b
        }
    }
}
