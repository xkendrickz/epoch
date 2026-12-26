package com.example.uptime

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private val vm: MainViewModel by viewModels()
    private lateinit var adapter: HistoryAdapter

    // Views
    private lateinit var tvAppLabel: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvYMD: TextView
    private lateinit var tvTimerHero: TextView
    private lateinit var tvTimerMid: TextView
    private lateinit var tvTimerSmall: TextView
    private lateinit var tvSince: TextView
    private lateinit var btnStart: Button
    private lateinit var btnRestart: Button
    private lateinit var btnPauseResumeText: TextView
    private lateinit var btnChart: ImageButton
    private lateinit var btnThemeToggle: ImageButton
    private lateinit var rvHistory: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var tvHistoryHeaderLayout: View
    private lateinit var tvHistoryHeaderCount: TextView
    private lateinit var divider: View
    private lateinit var rootView: View

    private lateinit var cardStats: View
    private lateinit var tvCol1Label: TextView
    private lateinit var tvCol1Value: TextView
    private lateinit var tvCol1Sub: TextView
    private lateinit var tvCol2Label: TextView
    private lateinit var tvCol2Value: TextView
    private lateinit var tvCol2Sub: TextView
    private lateinit var tvCol3Label: TextView
    private lateinit var tvCol3Value: TextView
    private lateinit var tvCol3Sub: TextView
    private lateinit var tvStatsSummaryLine: TextView

    // Animation state
    private var pulseAnimator: AnimatorSet? = null
    private var isYmdVisible = false
    private val sinceFmt = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm")

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            @Suppress("DEPRECATION")
            (result.data?.getSerializableExtra(EditEventActivity.EXTRA_EVENT) as? TimerEvent)
                ?.let { vm.updateEvent(it) }
        } else if (result.resultCode == EditEventActivity.RESULT_DELETE) {
            val deleteId = result.data?.getStringExtra(EditEventActivity.EXTRA_DELETE_ID)
            if (!deleteId.isNullOrEmpty()) {
                val eventToDelete = vm.events.value?.firstOrNull { it.id == deleteId }
                if (eventToDelete != null) {
                    val copy = eventToDelete.copy()
                    vm.deleteEvent(deleteId)
                    Snackbar.make(rootView, "Entry removed", Snackbar.LENGTH_LONG)
                        .setAction("UNDO") { vm.restoreEvent(copy) }
                        .setActionTextColor(ContextCompat.getColor(this, R.color.accent))
                        .show()
                }
            }
        }
    }

    private val historyLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = result.data?.getStringExtra(HistoryActivity.EXTRA_EVENT_ID)
            ?: return@registerForActivityResult
        vm.events.value?.firstOrNull { it.id == id }?.let { openEdit(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val savedMode = getSharedPreferences("uptime_prefs", MODE_PRIVATE)
            .getInt("theme_mode", androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(savedMode)
        setContentView(R.layout.activity_main)

        rootView = findViewById(R.id.rootView)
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

        bindViews()
        setupRecyclerView()
        observeViewModel()
    }

    override fun onStart() {
        super.onStart()
        vm.resumeDisplayUpdatesIfNeeded()
    }

    override fun onStop() {
        super.onStop()
        vm.stopDisplayUpdates()
    }

    private fun bindViews() {
        tvAppLabel      = findViewById(R.id.tvAppLabel)
        tvStatus        = findViewById(R.id.tvStatus)
        tvYMD           = findViewById(R.id.tvYMD)
        tvTimerHero     = findViewById(R.id.tvTimerHero)
        tvTimerMid      = findViewById(R.id.tvTimerMid)
        tvTimerSmall    = findViewById(R.id.tvTimerSmall)
        tvSince         = findViewById(R.id.tvSince)
        btnStart        = findViewById(R.id.btnStart)
        btnRestart      = findViewById(R.id.btnRestart)
        btnPauseResumeText = findViewById(R.id.btnPauseResumeText)
        btnChart        = findViewById(R.id.btnChart)
        btnThemeToggle = findViewById(R.id.btnThemeToggle)
        rvHistory       = findViewById(R.id.rvHistory)
        tvEmpty         = findViewById(R.id.tvEmpty)
        tvHistoryHeaderLayout = findViewById(R.id.tvHistoryHeaderLayout)
        tvHistoryHeaderCount  = findViewById(R.id.tvHistoryHeaderCount)
        divider         = findViewById(R.id.divider)
        rootView        = findViewById(R.id.rootView)

        cardStats       = findViewById(R.id.cardStats)
        tvCol1Label     = findViewById(R.id.tvCol1Label)
        tvCol1Value     = findViewById(R.id.tvCol1Value)
        tvCol1Sub       = findViewById(R.id.tvCol1Sub)
        tvCol2Label     = findViewById(R.id.tvCol2Label)
        tvCol2Value     = findViewById(R.id.tvCol2Value)
        tvCol2Sub       = findViewById(R.id.tvCol2Sub)
        tvCol3Label     = findViewById(R.id.tvCol3Label)
        tvCol3Value     = findViewById(R.id.tvCol3Value)
        tvCol3Sub       = findViewById(R.id.tvCol3Sub)
        tvStatsSummaryLine = findViewById(R.id.tvStatsSummaryLine)
    }

    private fun openEdit(event: TimerEvent) {
        val sorted = vm.events.value?.sortedBy { it.timestamp } ?: emptyList()
        val idx = sorted.indexOfFirst { it.id == event.id }
        val prevTimestamp = if (idx > 0) sorted[idx - 1].timestamp else 0L
        val nextTimestamp = if (idx in 0 until sorted.lastIndex) sorted[idx + 1].timestamp else Long.MAX_VALUE

        editLauncher.launch(
            Intent(this, EditEventActivity::class.java)
                .putExtra(EditEventActivity.EXTRA_EVENT, event)
                .putExtra(EditEventActivity.EXTRA_PREV_TIMESTAMP, prevTimestamp)
                .putExtra(EditEventActivity.EXTRA_NEXT_TIMESTAMP, nextTimestamp)
        )
    }

    private fun setupRecyclerView() {
        adapter = HistoryAdapter(onEdit = { openEdit(it) })
        rvHistory.layoutManager = LinearLayoutManager(this)
        rvHistory.adapter = adapter
        rvHistory.itemAnimator?.changeDuration = 0
    }

    private fun observeViewModel() {
        vm.displayParts.observe(this) { parts ->
            tvTimerHero.text = parts.hero
            tvTimerMid.text = parts.mid
            tvTimerSmall.text = parts.small
            tvTimerMid.visibility = if (parts.mid.isNotEmpty()) View.VISIBLE else View.GONE
        }

        vm.ymd.observe(this) { ymd ->
            if (ymd.isNotEmpty() && !isYmdVisible) {
                isYmdVisible = true
                tvYMD.visibility = View.VISIBLE
                tvYMD.alpha = 0f
                tvYMD.translationY = -16f
                tvYMD.animate()
                    .alpha(1f).translationY(0f)
                    .setDuration(400)
                    .setInterpolator(OvershootInterpolator(1.5f))
                    .start()
            } else if (ymd.isEmpty() && isYmdVisible) {
                isYmdVisible = false
                tvYMD.animate().alpha(0f).setDuration(300).withEndAction {
                    tvYMD.visibility = View.GONE
                }.start()
            }
            tvYMD.text = ymd
        }

        vm.milestoneEvent.observe(this) {
            playMilestoneAnimation()
        }

        vm.homeStats.observe(this) { stats ->
            if (stats != null && vm.events.value?.isNotEmpty() == true) {
                cardStats.visibility = View.VISIBLE
                tvCol1Label.text = stats.col1Label
                tvCol1Value.text = stats.col1Value
                tvCol1Sub.text   = stats.col1Subtext

                tvCol2Label.text = stats.col2Label
                tvCol2Value.text = stats.col2Value
                tvCol2Sub.text   = stats.col2Subtext

                tvCol3Label.text = stats.col3Label
                tvCol3Value.text = stats.col3Value
                tvCol3Sub.text   = stats.col3Subtext

                tvStatsSummaryLine.text = stats.summaryLine
            } else {
                cardStats.visibility = View.GONE
            }
        }

        vm.isPaused.observe(this) { paused ->
            if (paused) {
                stopPulse()
                tvStatus.text = "⏸  PAUSED"
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.pause_text))
                btnPauseResumeText.text = "▶  Resume"
            } else if (vm.events.value?.isNotEmpty() == true) {
                startPulse()
                tvStatus.text = "●  RUNNING"
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_text))
                btnPauseResumeText.text = "⏸  Pause"
            }
        }

        vm.events.observe(this) { events ->
            val hasEvents = events.isNotEmpty()

            btnStart.visibility           = if (!hasEvents) View.VISIBLE else View.GONE
            btnRestart.visibility         = if (hasEvents) View.VISIBLE else View.GONE
            btnPauseResumeText.visibility = if (hasEvents) View.VISIBLE else View.GONE
            tvStatus.visibility           = if (hasEvents) View.VISIBLE else View.INVISIBLE
            divider.visibility               = if (hasEvents) View.VISIBLE else View.GONE
            tvHistoryHeaderLayout.visibility = if (hasEvents) View.VISIBLE else View.GONE
            tvEmpty.visibility               = if (!hasEvents) View.VISIBLE else View.GONE
            rvHistory.visibility             = if (hasEvents) View.VISIBLE else View.GONE
            cardStats.visibility             = if (hasEvents && vm.homeStats.value != null) View.VISIBLE else View.GONE

            if (hasEvents) {
                val latest = events.maxByOrNull { it.timestamp }!!
                val ldt = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(latest.timestamp), ZoneId.systemDefault()
                )
                tvSince.text = "since ${sinceFmt.format(ldt)}"
                tvSince.visibility = View.VISIBLE
            } else {
                tvSince.visibility = View.INVISIBLE
            }

            btnChart.visibility = if (hasEvents) View.VISIBLE else View.GONE
            btnChart.setOnClickListener {
                startActivity(Intent(this, ChartActivity::class.java))
            }

            tvHistoryHeaderCount.setOnClickListener {
                historyLauncher.launch(Intent(this, HistoryActivity::class.java))
            }

            // Show max 3 gaps on home screen
            adapter.setAllEvents(events)
            adapter.submitList(events.sortedByDescending { it.timestamp }.take(3)) {
                adapter.notifyItemRangeChanged(0, adapter.itemCount)
            }

            if (hasEvents && vm.isPaused.value == false) startPulse()
            else if (!hasEvents) stopPulse()
        }

        btnStart.setOnClickListener {
            animateButtonPress(it as Button)
            vm.startTimer()
        }

        btnRestart.setOnClickListener {
            animateButtonPress(it as Button)
            playRestartAnimation()

            val hapticConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
            btnRestart.performHapticFeedback(hapticConstant)

            val newEvent = vm.restartTimer()
            Snackbar.make(rootView, "Timer restarted", Snackbar.LENGTH_LONG)
                .setAction("UNDO") {
                    vm.deleteEvent(newEvent.id)
                }
                .setActionTextColor(ContextCompat.getColor(this, R.color.accent))
                .show()
        }

        btnPauseResumeText.setOnClickListener {
            if (vm.isPaused.value == true) vm.resume() else vm.pause()
        }

        btnThemeToggle.setOnClickListener {
            val current = androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()
            val next = if (current == androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES)
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            else
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(next)
            getSharedPreferences("uptime_prefs", MODE_PRIVATE)
                .edit().putInt("theme_mode", next).apply()
        }
    }

    private fun startPulse() {
        pulseAnimator?.cancel()
        val interp = AccelerateDecelerateInterpolator()
        val scaleX = ObjectAnimator.ofFloat(tvTimerHero, "scaleX", 1f, 1.018f, 1f).apply {
            duration     = 2200
            repeatCount  = ValueAnimator.INFINITE
            interpolator = interp
        }
        val scaleY = ObjectAnimator.ofFloat(tvTimerHero, "scaleY", 1f, 1.018f, 1f).apply {
            duration     = 2200
            repeatCount  = ValueAnimator.INFINITE
            interpolator = interp
        }
        pulseAnimator = AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            start()
        }
    }

    private fun stopPulse() {
        pulseAnimator?.cancel()
        tvTimerHero.scaleX = 1f
        tvTimerHero.scaleY = 1f
    }

    private fun playMilestoneAnimation() {
        val sx = ObjectAnimator.ofFloat(tvTimerHero, "scaleX", 1f, 1.12f, 1f)
        val sy = ObjectAnimator.ofFloat(tvTimerHero, "scaleY", 1f, 1.12f, 1f)
        AnimatorSet().apply {
            playTogether(sx, sy)
            duration = 500
            interpolator = OvershootInterpolator(2f)
            start()
        }
    }

    private fun playRestartAnimation() {
        val rotation = ObjectAnimator.ofFloat(tvTimerHero, "rotation", 0f, 360f)
        val scaleX   = ObjectAnimator.ofFloat(tvTimerHero, "scaleX", 1f, 0.8f, 1f)
        val scaleY   = ObjectAnimator.ofFloat(tvTimerHero, "scaleY", 1f, 0.8f, 1f)
        AnimatorSet().apply {
            playTogether(rotation, scaleX, scaleY)
            duration = 500
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun animateButtonPress(btn: Button) {
        btn.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80).withEndAction {
            btn.animate().scaleX(1f).scaleY(1f).setDuration(120)
                .setInterpolator(OvershootInterpolator(3f)).start()
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        pulseAnimator?.cancel()
    }
}
