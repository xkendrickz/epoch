package com.example.uptime.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uptime.data.TargetRepository
import com.example.uptime.data.TimerRepository
import com.example.uptime.domain.HomeSummary
import com.example.uptime.domain.InsightsCalculator
import com.example.uptime.domain.LastRestart
import com.example.uptime.domain.LogRow
import com.example.uptime.domain.LogRows
import com.example.uptime.domain.MoveProblem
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId

/** The running time and where it sits on the dial. */
data class ClockUiState(
    val big: String,
    val small: String,
    val days: Int,
    /** Degrees clockwise from noon. Null without a timer. */
    val startAngle: Float?,
    val nowAngle: Float
)

/** Everything on the home screen except the clock. */
data class HomeUiState(
    val hasTimer: Boolean,
    val isPaused: Boolean,
    val since: String,
    val summary: String,
    /** Where earlier restarts sit on the dial, in degrees clockwise from noon. */
    val pastAngles: List<Float>
)

/** Shown for a minute after a restart, while it is easy to undo or correct. */
data class JustRestarted(
    val title: String,
    val summary: String,
    /** A restart can't be moved back further than this. */
    val maxMinutesAgo: Long
)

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
    private val target: TargetRepository,
    private val now: () -> Long = System::currentTimeMillis,
    private val background: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    val clock: StateFlow<ClockUiState> =
        whileRunning(::clockState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), clockState(timer.state.value, now()))

    val home: StateFlow<HomeUiState> =
        combine(whileRunning(every = { MINUTE_MS }) { state, time -> state to time }, target.days) { (state, time), days ->
            homeState(state, time, days)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), homeState(timer.state.value, now(), target.days.value))

    val justRestarted: StateFlow<JustRestarted?> =
        combine(timer.state, timer.lastRestart, ::Pair).flatMapLatest { (state, last) ->
            flow {
                val left = last?.let { it.pressedAt + UNDO_MS - now() } ?: 0L
                if (last != null && left in 1..UNDO_MS) {
                    emit(justRestartedState(state, last))
                    delay(left)
                }
                emit(null)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val log: Flow<List<LogRow>> =
        timer.state.map { LogRows.build(it, now()) }.flowOn(background)

    val insights: Flow<InsightsCalculator.Report> =
        timer.state.map { InsightsCalculator.report(it, now()) }.flowOn(background)

    val targetDays: StateFlow<Int> = target.days

    private val _messages = Channel<UndoMessage>(Channel.CONFLATED)
    val messages: Flow<UndoMessage> = _messages.receiveAsFlow()

    fun restart() = timer.restart(now())

    fun undoRestart() = timer.undoRestart()

    /** Moves the latest restart to [minutes] before the button was pressed. */
    fun restartedMinutesAgo(minutes: Long) {
        val pressedAt = timer.lastRestart.value?.pressedAt ?: return
        timer.moveLastRestart(pressedAt - minutes * MINUTE_MS)
    }

    /** Moves the latest restart to the last time the clock showed this. False if that is too early. */
    fun restartedAt(hour: Int, minute: Int): Boolean {
        val pressedAt = timer.lastRestart.value?.pressedAt ?: return false
        val today = TimeFormatter.localTime(pressedAt).toLocalDate().atTime(hour, minute).atZone(ZoneId.systemDefault())
        val time = if (today.toInstant().toEpochMilli() > pressedAt) today.minusDays(1) else today
        return timer.moveLastRestart(time.toInstant().toEpochMilli())
    }

    fun togglePause() {
        timer.update { if (it.isPaused) it.resume(now()) else it.pause(now()) }
    }

    fun setTarget(days: Int) = target.set(days)

    fun findEvent(eventId: String): TimerEvent? =
        timer.state.value.events.firstOrNull { it.id == eventId }

    /** Adds a restart that was missed, or returns why it can't be added there. */
    fun addEvent(timestamp: Long): MoveProblem? {
        val problem = timer.state.value.checkInsert(timestamp, now())
        if (problem == null) timer.update { it.insert(timestamp) }
        return problem
    }

    /** Moves an entry, or returns why it can't be moved there. */
    fun moveEvent(eventId: String, timestamp: Long): MoveProblem? {
        val problem = timer.state.value.checkMove(eventId, timestamp, now())
        if (problem == null) timer.update { it.move(eventId, timestamp) }
        return problem
    }

    fun deleteEvent(eventId: String) {
        val (_, removed) = timer.state.value.remove(eventId) ?: return
        timer.update { it.remove(eventId)?.first ?: it }
        _messages.trySend(UndoMessage("Restart deleted") { timer.update { it.restore(removed) } })
    }

    /**
     * Calculates now, again after every change, and then once per [every] of elapsed time. Waking up
     * exactly when the shown number changes means one wake-up per change and no drift. A paused or
     * unset timer doesn't wake up at all.
     */
    private fun <T> whileRunning(
        every: (elapsedMs: Long) -> Long,
        calculate: (TimerState, Long) -> T
    ): Flow<T> = timer.state.flatMapLatest { state ->
        flow {
            while (true) {
                val time = now()
                emit(calculate(state, time))
                if (!state.hasTimer || state.isPaused) break
                val elapsed = state.elapsedMs(time)
                val step = every(elapsed)
                delay(step - elapsed % step)
            }
        }
    }

    /** Seconds only show during the first hour, so after that once a minute is enough. */
    private fun <T> whileRunning(calculate: (TimerState, Long) -> T): Flow<T> =
        whileRunning(every = { if (it < HOUR_MS) SECOND_MS else MINUTE_MS }, calculate)

    private fun clockState(state: TimerState, nowMs: Long): ClockUiState {
        val until = state.countedUntil(nowMs)
        val angle = TimeFormatter.dialAngle(until)
        val start = state.effectiveStart ?: return ClockUiState("0m", "00s", 0, null, angle)
        val elapsed = TimeFormatter.elapsed(start, until)
        return ClockUiState(elapsed.big, elapsed.small, elapsed.days, TimeFormatter.dialAngle(start), angle)
    }

    private fun homeState(state: TimerState, nowMs: Long, targetDays: Int): HomeUiState {
        val latest = state.events.lastOrNull()
        return HomeUiState(
            hasTimer = latest != null,
            isPaused = state.isPaused,
            since = latest?.let { "Since ${TimeFormatter.dayAndClock(it.timestamp)}" } ?: "",
            summary = if (latest != null) HomeSummary.current(state, nowMs, targetDays) else "Press Start to begin",
            pastAngles = state.events.dropLast(1).takeLast(MAX_PAST_MARKS).map { TimeFormatter.dialAngle(it.timestamp) }
        )
    }

    private fun justRestartedState(state: TimerState, last: LastRestart): JustRestarted? {
        val (previous, latest) = state.events.takeLast(2).takeIf { it.size == 2 } ?: return null
        return JustRestarted(
            title = "Restarted at ${TimeFormatter.clock(latest.timestamp)}",
            summary = HomeSummary.lastRun(state),
            maxMinutesAgo = (last.pressedAt - previous.timestamp - 1) / MINUTE_MS
        )
    }

    private companion object {
        const val SECOND_MS = 1_000L
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
        const val UNDO_MS = MINUTE_MS
        const val MAX_PAST_MARKS = 50
    }
}
