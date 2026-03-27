package com.example.epoch

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.epoch.ChartActivity
import com.example.epoch.EditEventActivity
import com.example.epoch.HistoryAdapter
import com.example.epoch.MainViewModel
import com.example.epoch.TimerEvent
import com.google.android.material.progressindicator.CircularProgressIndicator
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
    private lateinit var tvHMS: TextView
    private lateinit var tvSince: TextView
    private lateinit var progressRing: CircularProgressIndicator
    private lateinit var btnStart: Button
    private lateinit var btnPauseResume: Button
    private lateinit var btnRestart: Button
    private lateinit var btnChart: ImageButton
    private lateinit var btnThemeToggle: android.widget.ImageButton
    private lateinit var rvHistory: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var tvHistoryHeader: TextView
    private lateinit var divider: View
    private lateinit var rootView: View

    // Animation state
    private var pulseAnimator: AnimatorSet? = null
    private var isYmdVisible = false
    private val sinceFmt = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss")

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            @Suppress("DEPRECATION")
            (result.data?.getSerializableExtra(EditEventActivity.Companion.EXTRA_EVENT) as? TimerEvent)
                ?.let { vm.updateEvent(it) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedMode = getSharedPreferences("epoch_prefs", MODE_PRIVATE)
            .getInt("theme_mode", androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(savedMode)
        setContentView(R.layout.activity_main)

        bindViews()
        setupRecyclerView()
        observeViewModel()
    }

    private fun bindViews() {
        tvAppLabel      = findViewById(R.id.tvAppLabel)
        tvStatus        = findViewById(R.id.tvStatus)
        tvYMD           = findViewById(R.id.tvYMD)
        tvHMS           = findViewById(R.id.tvHMS)
        tvSince         = findViewById(R.id.tvSince)
        progressRing    = findViewById(R.id.progressRing)
        btnStart        = findViewById(R.id.btnStart)
        btnPauseResume  = findViewById(R.id.btnPauseResume)
        btnRestart      = findViewById(R.id.btnRestart)
        btnChart        = findViewById(R.id.btnChart)
        btnThemeToggle = findViewById(R.id.btnThemeToggle)
        rvHistory       = findViewById(R.id.rvHistory)
        tvEmpty         = findViewById(R.id.tvEmpty)
        tvHistoryHeader = findViewById(R.id.tvHistoryHeader)
        divider         = findViewById(R.id.divider)
        rootView        = findViewById(R.id.rootView)
    }

    private fun setupRecyclerView() {
        adapter = HistoryAdapter(
            onEdit = { event ->
                editLauncher.launch(
                    Intent(this, EditEventActivity::class.java)
                        .putExtra(EditEventActivity.Companion.EXTRA_EVENT, event)
                )
            },
            onDelete = { event ->
                // Save a copy for undo
                val copy = event.copy()
                vm.deleteEvent(event.id)
                Snackbar.make(rootView, "Entry removed", Snackbar.LENGTH_LONG)
                    .setAction("UNDO") { vm.updateEvent(copy) }
                    .setActionTextColor(ContextCompat.getColor(this, R.color.accent))
                    .show()
            }
        )
        rvHistory.layoutManager = LinearLayoutManager(this)
        rvHistory.adapter = adapter
        rvHistory.itemAnimator?.changeDuration = 0
    }

    private fun observeViewModel() {
        vm.hms.observe(this) { hms ->
            tvHMS.text = hms
        }

        vm.ymd.observe(this) { ymd ->
            if (ymd.isNotEmpty() && !isYmdVisible) {
                // First time Y/M/D appears — animate in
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

        vm.seconds.observe(this) { sec ->
            val progress = ((sec * 100) / 60).toInt().coerceIn(0, 100)
            progressRing.setProgressCompat(progress, true)
        }

        vm.milestoneEvent.observe(this) {
            playMilestoneAnimation()
        }

        vm.isPaused.observe(this) { paused ->
            if (paused) {
                stopPulse()
                tvStatus.text = "⏸  PAUSED"
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.pause_color))
                tvHMS.alpha = 0.55f
                progressRing.setIndicatorColor(ContextCompat.getColor(this, R.color.pause_color))
                btnPauseResume.text = "▶  RESUME"
                btnPauseResume.backgroundTintList =
                    ContextCompat.getColorStateList(this, R.color.btn_resume_tint)
            } else if (vm.events.value?.isNotEmpty() == true) {
                startPulse()
                tvStatus.text = "●  RUNNING"
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.accent))
                tvHMS.alpha = 1f
                progressRing.setIndicatorColor(ContextCompat.getColor(this, R.color.accent))
                btnPauseResume.text = "⏸  PAUSE"
                btnPauseResume.backgroundTintList =
                    ContextCompat.getColorStateList(this, R.color.btn_pause_tint)
            }
        }

        vm.events.observe(this) { events ->
            val hasEvents = events.isNotEmpty()

            // Button visibility
            btnStart.visibility      = if (!hasEvents) View.VISIBLE else View.GONE
            btnPauseResume.visibility = if (hasEvents) View.VISIBLE else View.GONE
            btnRestart.visibility    = if (hasEvents) View.VISIBLE else View.GONE

            // Status
            tvStatus.visibility = if (hasEvents) View.VISIBLE else View.INVISIBLE

            // History section
            divider.visibility         = if (hasEvents) View.VISIBLE else View.GONE
            tvHistoryHeader.visibility = if (hasEvents) View.VISIBLE else View.GONE
            tvEmpty.visibility         = if (!hasEvents) View.VISIBLE else View.GONE
            rvHistory.visibility       = if (hasEvents) View.VISIBLE else View.GONE

            // Since label
            if (hasEvents) {
                val latest = events.maxByOrNull { it.timestamp }!!
                val ldt = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(latest.timestamp), ZoneId.systemDefault()
                )
                tvSince.text = "Since  ${sinceFmt.format(ldt)}"
                tvSince.visibility = View.VISIBLE
            } else {
                tvSince.visibility = View.INVISIBLE
            }

            btnChart.visibility = if (hasEvents) View.VISIBLE else View.GONE
            btnChart.setOnClickListener {
                startActivity(Intent(this, ChartActivity::class.java))
            }

            // History count
            tvHistoryHeader.text = "HISTORY  ·  ${events.size} ${if (events.size == 1) "entry" else "entries"}"

            // Adapter (sorted newest first)
            adapter.submitList(events.sortedByDescending { it.timestamp })

            // Start pulse if running
            if (hasEvents && vm.isPaused.value == false) startPulse()
            else if (!hasEvents) stopPulse()
        }

        btnStart.setOnClickListener {
            animateButtonPress(it as Button)
            vm.startTimer()
        }

        btnPauseResume.setOnClickListener {
            animateButtonPress(it as Button)
            if (vm.isPaused.value == true) vm.resume() else vm.pause()
        }

        btnRestart.setOnClickListener {
            animateButtonPress(it as Button)
            AlertDialog.Builder(this)
                .setTitle("Restart timer?")
                .setMessage("This will log a restart event and reset the counter.")
                .setPositiveButton("Restart") { _, _ ->
                    playRestartAnimation()
                    vm.restartTimer()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        btnThemeToggle.setOnClickListener {
            val current = androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()
            val next = if (current == androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES)
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            else
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(next)
            // Persist the choice
            getSharedPreferences("epoch_prefs", MODE_PRIVATE)
                .edit().putInt("theme_mode", next).apply()
        }
    }

    // ── Animations ─────────────────────────────────────────────────────────────

    /** Gentle breathing pulse on the timer while running */
    private fun startPulse() {
        pulseAnimator?.cancel()
        val interp = AccelerateDecelerateInterpolator()
        val scaleX = ObjectAnimator.ofFloat(tvHMS, "scaleX", 1f, 1.018f, 1f).apply {
            duration     = 2200
            repeatCount  = ValueAnimator.INFINITE
            interpolator = interp
        }
        val scaleY = ObjectAnimator.ofFloat(tvHMS, "scaleY", 1f, 1.018f, 1f).apply {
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
        tvHMS.scaleX = 1f
        tvHMS.scaleY = 1f
    }

    /** Brief scale bounce when a new Y/M/D unit appears */
    private fun playMilestoneAnimation() {
        val sx = ObjectAnimator.ofFloat(tvHMS, "scaleX", 1f, 1.12f, 1f)
        val sy = ObjectAnimator.ofFloat(tvHMS, "scaleY", 1f, 1.12f, 1f)
        AnimatorSet().apply {
            playTogether(sx, sy)
            duration = 500
            interpolator = OvershootInterpolator(2f)
            start()
        }
    }

    /** Spin + scale on restart */
    private fun playRestartAnimation() {
        val rotation = ObjectAnimator.ofFloat(tvHMS, "rotation", 0f, 360f)
        val scaleX   = ObjectAnimator.ofFloat(tvHMS, "scaleX", 1f, 0.8f, 1f)
        val scaleY   = ObjectAnimator.ofFloat(tvHMS, "scaleY", 1f, 0.8f, 1f)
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
