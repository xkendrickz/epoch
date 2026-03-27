package com.example.epoch

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)

    private val _events      = MutableLiveData<MutableList<TimerEvent>>()
    val events: LiveData<MutableList<TimerEvent>> = _events

    private val _hms         = MutableLiveData("00:00:00")
    val hms: LiveData<String> = _hms

    private val _ymd         = MutableLiveData("")
    val ymd: LiveData<String> = _ymd

    private val _seconds     = MutableLiveData(0L)   // raw seconds for ring progress
    val seconds: LiveData<Long> = _seconds

    private val _isPaused    = MutableLiveData(false)
    val isPaused: LiveData<Boolean> = _isPaused

    private val _milestoneEvent = MutableLiveData<Unit>()  // triggers milestone animation
    val milestoneEvent: LiveData<Unit> = _milestoneEvent

    // Pause state
    private var totalPausedMs = 0L
    private var pausedAt: Long? = null

    private var tickJob: Job? = null
    private var lastYmd = ""   // detect milestone

    init {
        val loaded    = prefs.loadEvents()
        totalPausedMs = prefs.loadTotalPausedMs()
        val savedPausedAt = prefs.loadPausedAt()

        _events.value = loaded

        if (loaded.isNotEmpty()) {
            if (savedPausedAt != 0L) {
                // Was paused when app closed - restore paused state
                pausedAt = savedPausedAt
                _isPaused.value = true
                refreshDisplay()  // show frozen time
            } else {
                startTicking()
            }
        }
    }

    /** The latest event's timestamp is always the "session start" */
    private fun latestStartMillis(): Long? =
        _events.value?.maxByOrNull { it.timestamp }?.timestamp

    /** Effective start = rawStart + totalPausedMs (pauses shift start forward) */
    private fun effectiveStart(): Long? = latestStartMillis()?.plus(totalPausedMs)

    fun startTimer() {
        val now = System.currentTimeMillis()
        totalPausedMs = 0L
        pausedAt = null
        _isPaused.value = false
        prefs.saveTotalPausedMs(0L)
        prefs.clearPauseState()
        val list = mutableListOf(TimerEvent(type = TimerEvent.EventType.STARTED, timestamp = now))
        _events.value = list
        prefs.saveEvents(list)
        startTicking()
    }

    fun restartTimer() {
        val now = System.currentTimeMillis()
        totalPausedMs = 0L
        pausedAt = null
        _isPaused.value = false
        prefs.saveTotalPausedMs(0L)
        prefs.clearPauseState()
        val event = TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = now)
        val list = (_events.value ?: mutableListOf()).toMutableList().also { it.add(event) }
        _events.value = list
        prefs.saveEvents(list)
        startTicking()
    }

    fun pause() {
        if (_isPaused.value == true) return
        tickJob?.cancel()
        pausedAt = System.currentTimeMillis()
        _isPaused.value = true
        prefs.savePauseState(pausedAt!!, totalPausedMs)
        refreshDisplay()
    }

    fun resume() {
        if (_isPaused.value == false) return
        val pa = pausedAt ?: return
        totalPausedMs += System.currentTimeMillis() - pa
        pausedAt = null
        _isPaused.value = false
        prefs.saveTotalPausedMs(totalPausedMs)
        prefs.clearPauseState()
        startTicking()
    }

    fun updateEvent(updated: TimerEvent) {
        val list = (_events.value ?: mutableListOf()).toMutableList()
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx >= 0) list[idx] = updated
        _events.value = list
        prefs.saveEvents(list)
    }

    fun deleteEvent(eventId: String) {
        val list = (_events.value ?: mutableListOf()).toMutableList()
        list.removeAll { it.id == eventId }
        _events.value = list
        prefs.saveEvents(list)
        if (list.isEmpty()) {
            tickJob?.cancel()
            totalPausedMs = 0L
            pausedAt = null
            _isPaused.value = false
            _hms.value = "00:00:00"
            _ymd.value = ""
            _seconds.value = 0L
        }
    }

    private fun refreshDisplay() {
        val effStart = effectiveStart() ?: return
        val nowMs = pausedAt ?: System.currentTimeMillis()
        _hms.value = TimeFormatter.formatHMS(effStart, nowMs)
        val newYmd = TimeFormatter.formatYMD(effStart, nowMs)
        if (newYmd != lastYmd && lastYmd.isNotEmpty()) {
            _milestoneEvent.value = Unit
        }
        lastYmd = newYmd
        _ymd.value = newYmd
        val p = TimeFormatter.parse(effStart, nowMs)
        _seconds.value = p.seconds
    }

    private fun startTicking() {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            while (true) {
                refreshDisplay()
                delay(1000L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickJob?.cancel()
    }
}
