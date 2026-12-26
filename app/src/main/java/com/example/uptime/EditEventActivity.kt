package com.example.uptime

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class EditEventActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_EVENT = "extra_event"
        const val EXTRA_PREV_TIMESTAMP = "extra_prev_timestamp"
        const val EXTRA_NEXT_TIMESTAMP = "extra_next_timestamp"
        const val RESULT_DELETE = 101
        const val EXTRA_DELETE_ID = "extra_delete_id"
    }

    private var selectedDateTime: LocalDateTime = LocalDateTime.now()
    private val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy  ·  HH:mm:ss")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_event)

        val rootView = findViewById<View>(R.id.rootView)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )
            insets
        }

        @Suppress("DEPRECATION")
        val event = intent.getSerializableExtra(EXTRA_EVENT) as? TimerEvent
            ?: run { finish(); return }

        val tvTitle    = findViewById<TextView>(R.id.tvEditTitle)
        val tvSelected = findViewById<TextView>(R.id.tvSelectedDateTime)
        val btnDate    = findViewById<Button>(R.id.btnPickDate)
        val btnTime    = findViewById<Button>(R.id.btnPickTime)
        val btnSave    = findViewById<Button>(R.id.btnSave)
        val btnDelete  = findViewById<Button>(R.id.btnDeleteEvent)
        val btnCancel  = findViewById<Button>(R.id.btnCancel)

        tvTitle.text = when (event.type) {
            TimerEvent.EventType.STARTED   -> "Edit Start Time"
            TimerEvent.EventType.RESTARTED -> "Edit Restart Time"
        }

        selectedDateTime = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(event.timestamp), ZoneId.systemDefault()
        )
        updateDisplay(tvSelected)

        btnDate.setOnClickListener {
            animateButton(it as Button)
            DatePickerDialog(this,
                { _, year, month, day ->
                    selectedDateTime = selectedDateTime.withYear(year).withMonth(month + 1).withDayOfMonth(day)
                    updateDisplay(tvSelected)
                },
                selectedDateTime.year, selectedDateTime.monthValue - 1, selectedDateTime.dayOfMonth
            ).show()
        }

        btnTime.setOnClickListener {
            animateButton(it as Button)
            TimePickerDialog(this,
                { _, hour, minute ->
                    selectedDateTime = selectedDateTime.withHour(hour).withMinute(minute).withSecond(0)
                    updateDisplay(tvSelected)
                },
                selectedDateTime.hour, selectedDateTime.minute, true
            ).show()
        }

        btnSave.setOnClickListener {
            animateButton(it as Button)
            val newMillis = selectedDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val prevTimestamp = intent.getLongExtra(EXTRA_PREV_TIMESTAMP, 0L)
            val nextTimestamp = intent.getLongExtra(EXTRA_NEXT_TIMESTAMP, Long.MAX_VALUE)

            if (newMillis > System.currentTimeMillis()) {
                Toast.makeText(this, "Cannot set a future time!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (prevTimestamp != 0L && newMillis <= prevTimestamp) {
                val prevLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(prevTimestamp), ZoneId.systemDefault())
                Toast.makeText(this, "Must be after previous event (${formatter.format(prevLdt)})", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (nextTimestamp != Long.MAX_VALUE && newMillis >= nextTimestamp) {
                val nextLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nextTimestamp), ZoneId.systemDefault())
                Toast.makeText(this, "Must be before next event (${formatter.format(nextLdt)})", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val updated = event.copy(timestamp = newMillis)
            val result = Intent().also { i -> i.putExtra(EXTRA_EVENT, updated as Serializable) }
            setResult(RESULT_OK, result)
            finish()
        }

        btnDelete.setOnClickListener {
            animateButton(it as Button)
            MaterialAlertDialogBuilder(this)
                .setTitle("Delete event?")
                .setMessage("Are you sure you want to remove this event entry?")
                .setPositiveButton("Delete") { _, _ ->
                    val result = Intent().putExtra(EXTRA_DELETE_ID, event.id)
                    setResult(RESULT_DELETE, result)
                    finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        btnCancel.setOnClickListener { finish() }
    }

    private fun updateDisplay(tv: TextView) { tv.text = formatter.format(selectedDateTime) }

    private fun animateButton(btn: Button) {
        btn.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).withEndAction {
            btn.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
        }.start()
    }
}
