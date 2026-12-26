package com.example.uptime

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)

    private val _events      = MutableLiveData<MutableList<TimerEvent>>()
    val events: LiveData<MutableList<TimerEvent>> = _events

    private val _hms         = MutableLiveData("00:00:00")
    val hms: LiveData<String> = _hms

    private val _ymd         = MutableLiveData("")
    val ymd: LiveData<String> = _ymd

    private val _seconds     = MutableLiveData(0L)   // seconds since midnight, for the ring (progress through the day)
    val seconds: LiveData<Long> = _seconds

    private val _isPaused    = MutableLiveData(false)
    val isPaused: LiveData<Boolean> = _isPaused

    private val _milestoneEvent = MutableLiveData<Unit>()  // triggers milestone animation
    val milestoneEvent: LiveData<Unit> = _milestoneEvent

    private val _displayParts = MutableLiveData<TimeFormatter.DisplayTimeParts>()
    val displayParts: LiveData<TimeFormatter.DisplayTimeParts> = _displayParts

    private val _homeStats = MutableLiveData<StatsCalculator.HomeStats?>()
    val homeStats: LiveData<StatsCalculator.HomeStats?> = _homeStats

    // Pause state
    private var totalPausedMs = 0L
    private var pausedAt: Long? = null

    private var tickJob: Job? = null
    private var lastTotalDays = -1   // detect milestone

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

    fun restartTimer(): TimerEvent {
        val now = System.currentTimeMillis()
        val list = (_events.value ?: mutableListOf()).toMutableList()
        if (list.isNotEmpty()) {
            val ongoingPauseMs = pausedAt?.let { now - it } ?: 0L
            list[list.lastIndex] = list.last().copy(pausedMs = totalPausedMs + ongoingPauseMs)
        }
        totalPausedMs = 0L
        pausedAt = null
        _isPaused.value = false
        prefs.saveTotalPausedMs(0L)
        prefs.clearPauseState()
        val event = TimerEvent(type = TimerEvent.EventType.RESTARTED, timestamp = now)
        list.add(event)
        _events.value = list
        prefs.saveEvents(list)
        startTicking()
        return event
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
        if (idx >= 0) {
            list[idx] = updated
        } else {
            list.add(updated)
        }
        list.sortBy { it.timestamp }
        _events.value = list
        prefs.saveEvents(list)
    }

    fun restoreEvent(restored: TimerEvent) {
        val list = (_events.value ?: mutableListOf()).toMutableList()
        if (list.none { it.id == restored.id }) {
            list.add(restored)
            list.sortBy { it.timestamp }
            _events.value = list
            prefs.saveEvents(list)
            if (_isPaused.value != true) startTicking() else refreshDisplay()
        }
    }

    fun deleteEvent(eventId: String) {
        val list = (_events.value ?: mutableListOf()).toMutableList()
        val isDeletingNewest = list.isNotEmpty() && list.last().id == eventId
        list.removeAll { it.id == eventId }

        if (isDeletingNewest && list.isNotEmpty()) {
            val newlyActive = list.last()
            totalPausedMs = newlyActive.pausedMs
            pausedAt = null
            _isPaused.value = false
            prefs.saveTotalPausedMs(totalPausedMs)
            prefs.clearPauseState()
            list[list.lastIndex] = newlyActive.copy(pausedMs = 0L)
        }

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
            _displayParts.value = TimeFormatter.DisplayTimeParts("0m", "", "00s")
            _homeStats.value = null
            lastTotalDays = -1
            prefs.saveTotalPausedMs(0L)
            prefs.clearPauseState()
        } else {
            refreshDisplay()
        }
    }

    private fun refreshDisplay() {
        val effStart = effectiveStart() ?: return
        val nowMs = pausedAt ?: System.currentTimeMillis()
        _hms.value = TimeFormatter.formatHMS(effStart, nowMs)
        val newYmd = TimeFormatter.formatYMD(effStart, nowMs)
        _ymd.value = newYmd

        val startDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(effStart), ZoneId.systemDefault())
        val nowDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault())
        val totalDays = ChronoUnit.DAYS.between(startDt, nowDt).toInt()
        if (totalDays > lastTotalDays && lastTotalDays >= 0) {
            _milestoneEvent.value = Unit
        }
        lastTotalDays = totalDays

        _seconds.value = LocalTime.now().toSecondOfDay().toLong()
        _displayParts.value = TimeFormatter.formatTimeParts(effStart, nowMs)

        val currentMs = (nowMs - effStart).coerceAtLeast(0L)
        val eventsList = _events.value ?: emptyList()
        val pastDurationsMs = if (eventsList.size > 1) {
            eventsList.dropLast(1).mapIndexed { i, e ->
                (eventsList[i + 1].timestamp - e.timestamp - e.pausedMs).coerceAtLeast(0L)
            }
        } else {
            emptyList()
        }
        _homeStats.value = StatsCalculator.calculateHomeStats(currentMs, pastDurationsMs, eventsList, nowMs)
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

    /** Stops the once-a-second display refresh. Call when the UI isn't visible — the stored timer itself is untouched. */
    fun stopDisplayUpdates() {
        tickJob?.cancel()
    }

    /** Restarts the once-a-second display refresh if there's an active, unpaused timer. Call when the UI becomes visible again. */
    fun resumeDisplayUpdatesIfNeeded() {
        if (_isPaused.value != true && !_events.value.isNullOrEmpty()) {
            startTicking()
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickJob?.cancel()
    }
}
