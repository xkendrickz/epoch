package com.example.uptime.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uptime.data.ThemeRepository
import com.example.uptime.data.TimerRepository
import com.example.uptime.domain.HistoryRow
import com.example.uptime.domain.HistoryRows
import com.example.uptime.domain.InsightsCalculator
import com.example.uptime.domain.MoveProblem
import com.example.uptime.domain.Session
import com.example.uptime.domain.SessionCalculator
import com.example.uptime.domain.StatsCalculator
import com.example.uptime.domain.TimeFormatter
import com.example.uptime.domain.TimerEvent
import com.example.uptime.domain.TimerState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

/** The running time. The only thing that changes every second. */
data class ClockUiState(
    val yearsAndMonths: String,
    val hero: String,
    val mid: String,
    val small: String,
    val totalDays: Int
)

/** Everything on the home screen except the clock. */
data class HomeUiState(
    val hasTimer: Boolean,
    val isPaused: Boolean,
    val startedAt: Long?,
    val stats: StatsCalculator.HomeStats?,
    val recent: List<HistoryRow>
)

sealed interface InsightsUiState {
    data object Loading : InsightsUiState
    data object Empty : InsightsUiState
    data class Ready(
        val report: InsightsCalculator.InsightsReport,
        val sessions: List<Session>
    ) : InsightsUiState
}

/** A short message with an undo button. */
class UndoMessage(val text: String, val undo: () -> Unit)

/**
 * Turns the saved timer into what each screen shows, and passes button presses on to it.
 *
 * Each flow only works while a screen is showing it. With the app in the background, or another
 * screen on top, nothing here runs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModel(
    private val timer: TimerRepository,
    private val theme: ThemeRepository,
    private val now: () -> Long = System::currentTimeMillis,
    private val background: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    val isDark: StateFlow<Boolean> = theme.isDark

    val clock: StateFlow<ClockUiState> =
        whileRunning(every = SECOND_MS, ::clockState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), clockState(timer.state.value, now()))

    val home: StateFlow<HomeUiState> =
        whileRunning(every = MINUTE_MS, ::homeState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), homeState(timer.state.value, now()))

    val history: Flow<List<HistoryRow>> =
        timer.state.map { HistoryRows.build(it, now()) }.flowOn(background)

    val insights: Flow<InsightsUiState> =
        timer.state.map { insightsState(it, now()) }.flowOn(background)

    private val _messages = Channel<UndoMessage>(Channel.CONFLATED)
    val messages: Flow<UndoMessage> = _messages.receiveAsFlow()

    fun start() {
        timer.update { it.start(now()) }
    }

    fun restart() {
        val before = timer.state.value
        val after = timer.update { it.restart(now()) }
        val added = after.events.last().id
        _messages.trySend(UndoMessage("Timer restarted") {
            timer.update { current ->
                // Go back to exactly how it was, unless something else has changed since
                if (current == after) before else current.remove(added)?.first ?: current
            }
        })
    }

    fun togglePause() {
        timer.update { if (it.isPaused) it.resume(now()) else it.pause(now()) }
    }

    fun toggleTheme() = theme.toggle()

    fun findEvent(eventId: String): TimerEvent? =
        timer.state.value.events.firstOrNull { it.id == eventId }

    /** Moves an entry, or returns why it can't be moved there. */
    fun moveEvent(eventId: String, timestamp: Long): MoveProblem? {
        val problem = timer.state.value.checkMove(eventId, timestamp, now())
        if (problem == null) timer.update { it.move(eventId, timestamp) }
        return problem
    }

    fun deleteEvent(eventId: String) {
        val (_, removed) = timer.state.value.remove(eventId) ?: return
        timer.update { it.remove(eventId)?.first ?: it }
        _messages.trySend(UndoMessage("Entry removed") { timer.update { it.restore(removed) } })
    }

    /**
     * Calculates now, again after every change, and then once per [every] of elapsed time. Waking up
     * exactly when the shown number changes means one wake-up per change and no drift. A paused or
     * unset timer doesn't wake up at all.
     */
    private fun <T> whileRunning(every: Long, calculate: (TimerState, Long) -> T): Flow<T> =
        timer.state.flatMapLatest { state ->
            flow {
                while (true) {
                    val time = now()
                    emit(calculate(state, time))
                    if (!state.hasTimer || state.isPaused) break
                    delay(every - state.elapsedMs(time) % every)
                }
            }
        }

    private fun clockState(state: TimerState, nowMs: Long): ClockUiState {
        val start = state.effectiveStart ?: return ClockUiState("", "0m", "", "00s", totalDays = 0)
        val until = state.countedUntil(nowMs)
        val parts = TimeFormatter.formatTimeParts(start, until)
        return ClockUiState(
            yearsAndMonths = TimeFormatter.formatYMD(start, until),
            hero = parts.hero,
            mid = parts.mid,
            small = parts.small,
            totalDays = parts.totalDays
        )
    }

    private fun homeState(state: TimerState, nowMs: Long) = HomeUiState(
        hasTimer = state.hasTimer,
        isPaused = state.isPaused,
        startedAt = state.events.lastOrNull()?.timestamp,
        stats = StatsCalculator.calculateHomeStats(state, nowMs),
        recent = HistoryRows.build(state, nowMs, limit = 3)
    )

    private fun insightsState(state: TimerState, nowMs: Long): InsightsUiState {
        if (!state.hasTimer) return InsightsUiState.Empty
        return InsightsUiState.Ready(
            report = InsightsCalculator.calculateReport(state, nowMs),
            sessions = SessionCalculator.buildSessions(state, nowMs)
        )
    }

    private companion object {
        const val SECOND_MS = 1_000L
        const val MINUTE_MS = 60_000L
    }
}
