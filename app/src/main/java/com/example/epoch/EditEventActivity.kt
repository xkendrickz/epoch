package com.example.epoch

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class EditEventActivity : AppCompatActivity() {

    companion object { const val EXTRA_EVENT = "extra_event" }

    private var selectedDateTime: LocalDateTime = LocalDateTime.now()
    private val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy  ·  HH:mm:ss")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_event)

        @Suppress("DEPRECATION")
        val event = intent.getSerializableExtra(EXTRA_EVENT) as? TimerEvent
            ?: run { finish(); return }

        val tvTitle    = findViewById<TextView>(R.id.tvEditTitle)
        val tvSelected = findViewById<TextView>(R.id.tvSelectedDateTime)
        val btnDate    = findViewById<Button>(R.id.btnPickDate)
        val btnTime    = findViewById<Button>(R.id.btnPickTime)
        val btnSave    = findViewById<Button>(R.id.btnSave)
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
            if (newMillis > System.currentTimeMillis()) {
                Toast.makeText(this, "Cannot set a future time!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val result = Intent().also { i -> i.putExtra(EXTRA_EVENT, event.copy(timestamp = newMillis) as Serializable) }
            setResult(RESULT_OK, result)
            finish()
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
