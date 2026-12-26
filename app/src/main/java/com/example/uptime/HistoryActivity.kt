package com.example.uptime

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class HistoryActivity : AppCompatActivity() {

    private lateinit var adapter: HistoryAdapter
    private lateinit var prefsManager: PreferencesManager
    private lateinit var rvFullHistory: RecyclerView
    private lateinit var tvHistoryHeaderCount: TextView
    private lateinit var rootView: View

    companion object {
        const val EXTRA_EVENT_ID = "event_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_history)

        rootView = findViewById(R.id.rootView)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<TextView>(R.id.tvBack).setOnClickListener { finish() }
        tvHistoryHeaderCount = findViewById(R.id.tvHistoryHeaderCount)
        rvFullHistory = findViewById(R.id.rvFullHistory)

        prefsManager = PreferencesManager(this)

        adapter = HistoryAdapter(
            onEdit = { event ->
                setResult(RESULT_OK, Intent().putExtra(EXTRA_EVENT_ID, event.id))
                finish()
            }
        )

        rvFullHistory.layoutManager = LinearLayoutManager(this)
        rvFullHistory.adapter = adapter

        loadData()
    }

    private fun loadData() {
        val events = prefsManager.loadEvents().sortedByDescending { it.timestamp }
        tvHistoryHeaderCount.text = "${events.size} ${if (events.size == 1) "entry" else "entries"}"
        adapter.setAllEvents(events)
        adapter.submitList(events) {
            adapter.notifyItemRangeChanged(0, adapter.itemCount)
        }
    }
}
