package com.focusharbor.ui.clock

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * State for the general-purpose Clock / Timer / Stopwatch tools only.
 * This is intentionally separate from the Study/Pomodoro timer engine.
 */
class ClockViewModel(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    var mode by mutableStateOf(
        savedStateHandle.get<String>(KEY_MODE)?.takeIf { it in VALID_MODES } ?: MODE_CLOCK,
    )
        private set

    var selectedTimerSeconds by mutableLongStateOf(
        (savedStateHandle.get<Long>(KEY_SELECTED_TIMER_SECONDS) ?: DEFAULT_TIMER_SECONDS)
            .coerceIn(MIN_TIMER_SECONDS, MAX_TIMER_SECONDS),
    )
        private set

    var pulseElapsedRealtime by mutableLongStateOf(SystemClock.elapsedRealtime())
        private set

    var timerHasStarted by mutableStateOf(savedStateHandle.get<Boolean>(KEY_TIMER_STARTED) ?: false)
        private set
    var timerRunning by mutableStateOf(savedStateHandle.get<Boolean>(KEY_TIMER_RUNNING) ?: false)
        private set
    var timerPaused by mutableStateOf(savedStateHandle.get<Boolean>(KEY_TIMER_PAUSED) ?: false)
        private set
    var timerCompleted by mutableStateOf(savedStateHandle.get<Boolean>(KEY_TIMER_COMPLETED) ?: false)
        private set
    var timerCompletionDismissed by mutableStateOf(
        savedStateHandle.get<Boolean>(KEY_TIMER_COMPLETION_DISMISSED) ?: false,
    )
        private set
    var timerTotalMillis by mutableLongStateOf(savedStateHandle.get<Long>(KEY_TIMER_TOTAL_MS) ?: 0L)
        private set
    private var timerEndsAtElapsedRealtime by mutableLongStateOf(
        savedStateHandle.get<Long>(KEY_TIMER_ENDS_AT) ?: 0L,
    )
    private var timerRemainingWhenPausedMillis by mutableLongStateOf(
        savedStateHandle.get<Long>(KEY_TIMER_PAUSED_REMAINING) ?: 0L,
    )

    var stopwatchHasStarted by mutableStateOf(savedStateHandle.get<Boolean>(KEY_STOPWATCH_STARTED) ?: false)
        private set
    var stopwatchRunning by mutableStateOf(savedStateHandle.get<Boolean>(KEY_STOPWATCH_RUNNING) ?: false)
        private set
    private var stopwatchElapsedBeforeRunMillis by mutableLongStateOf(
        savedStateHandle.get<Long>(KEY_STOPWATCH_ELAPSED) ?: 0L,
    )
    private var stopwatchStartedAtElapsedRealtime by mutableLongStateOf(
        savedStateHandle.get<Long>(KEY_STOPWATCH_STARTS_AT) ?: 0L,
    )
    var lapTotalsMillis by mutableStateOf(readSavedLaps())
        private set

    val timerRemainingMillis: Long
        get() = when {
            !timerHasStarted -> selectedTimerSeconds * 1_000L
            timerCompleted -> 0L
            timerPaused -> timerRemainingWhenPausedMillis.coerceAtLeast(0L)
            timerRunning -> (timerEndsAtElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            else -> selectedTimerSeconds * 1_000L
        }

    val stopwatchElapsedMillis: Long
        get() = if (stopwatchRunning) {
            stopwatchElapsedBeforeRunMillis +
                (SystemClock.elapsedRealtime() - stopwatchStartedAtElapsedRealtime).coerceAtLeast(0L)
        } else {
            stopwatchElapsedBeforeRunMillis
        }

    val timerNeedsCompletionAcknowledgement: Boolean
        get() = timerCompleted && !timerCompletionDismissed

    init {
        // Recompute from elapsedRealtime instead of decrementing a counter, so pausing the app,
        // rotating, or a delayed frame never accumulates timer drift.
        viewModelScope.launch {
            while (isActive) {
                delay(when {
                    stopwatchRunning -> 25L
                    timerRunning -> 100L
                    else -> 1_000L
                })
                pulseElapsedRealtime = SystemClock.elapsedRealtime()
                if (timerRunning && pulseElapsedRealtime >= timerEndsAtElapsedRealtime) {
                    completeTimer()
                }
            }
        }
    }

    fun selectMode(newMode: String) {
        if (newMode !in VALID_MODES || newMode == mode) return
        mode = newMode
        savedStateHandle[KEY_MODE] = newMode
    }

    fun setTimerDurationSeconds(seconds: Long) {
        val safeSeconds = seconds.coerceIn(MIN_TIMER_SECONDS, MAX_TIMER_SECONDS)
        selectedTimerSeconds = safeSeconds
        savedStateHandle[KEY_SELECTED_TIMER_SECONDS] = safeSeconds
        resetTimer()
    }

    fun startOrResumeTimer() {
        if (timerRunning) {
            pauseTimer()
            return
        }
        if (timerHasStarted && timerPaused && !timerCompleted) {
            val remaining = timerRemainingWhenPausedMillis.coerceAtLeast(0L)
            if (remaining == 0L) {
                completeTimer()
                return
            }
            timerEndsAtElapsedRealtime = SystemClock.elapsedRealtime() + remaining
            timerRunning = true
            timerPaused = false
            savedStateHandle[KEY_TIMER_ENDS_AT] = timerEndsAtElapsedRealtime
            savedStateHandle[KEY_TIMER_RUNNING] = true
            savedStateHandle[KEY_TIMER_PAUSED] = false
            return
        }
        startTimerFromSelection()
    }

    fun pauseTimer() {
        if (!timerRunning) return
        timerRemainingWhenPausedMillis =
            (timerEndsAtElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        timerRunning = false
        timerPaused = true
        savedStateHandle[KEY_TIMER_PAUSED_REMAINING] = timerRemainingWhenPausedMillis
        savedStateHandle[KEY_TIMER_RUNNING] = false
        savedStateHandle[KEY_TIMER_PAUSED] = true
        if (timerRemainingWhenPausedMillis == 0L) completeTimer()
    }

    fun resetTimer() {
        timerHasStarted = false
        timerRunning = false
        timerPaused = false
        timerCompleted = false
        timerCompletionDismissed = false
        timerTotalMillis = selectedTimerSeconds * 1_000L
        timerEndsAtElapsedRealtime = 0L
        timerRemainingWhenPausedMillis = timerTotalMillis
        savedStateHandle[KEY_TIMER_STARTED] = false
        savedStateHandle[KEY_TIMER_RUNNING] = false
        savedStateHandle[KEY_TIMER_PAUSED] = false
        savedStateHandle[KEY_TIMER_COMPLETED] = false
        savedStateHandle[KEY_TIMER_COMPLETION_DISMISSED] = false
        savedStateHandle[KEY_TIMER_TOTAL_MS] = timerTotalMillis
        savedStateHandle[KEY_TIMER_ENDS_AT] = 0L
        savedStateHandle[KEY_TIMER_PAUSED_REMAINING] = timerTotalMillis
    }

    fun dismissTimerCompletion() {
        if (!timerCompleted) return
        timerCompletionDismissed = true
        savedStateHandle[KEY_TIMER_COMPLETION_DISMISSED] = true
    }

    fun startOrResumeStopwatch() {
        if (stopwatchRunning) {
            pauseStopwatch()
            return
        }
        stopwatchStartedAtElapsedRealtime = SystemClock.elapsedRealtime()
        stopwatchRunning = true
        stopwatchHasStarted = true
        savedStateHandle[KEY_STOPWATCH_STARTED] = true
        savedStateHandle[KEY_STOPWATCH_RUNNING] = true
        savedStateHandle[KEY_STOPWATCH_STARTS_AT] = stopwatchStartedAtElapsedRealtime
    }

    fun pauseStopwatch() {
        if (!stopwatchRunning) return
        stopwatchElapsedBeforeRunMillis = stopwatchElapsedMillis
        stopwatchRunning = false
        savedStateHandle[KEY_STOPWATCH_ELAPSED] = stopwatchElapsedBeforeRunMillis
        savedStateHandle[KEY_STOPWATCH_RUNNING] = false
    }

    fun addStopwatchLap() {
        if (!stopwatchRunning) return
        val total = stopwatchElapsedMillis
        lapTotalsMillis = lapTotalsMillis + total
        savedStateHandle[KEY_LAP_TOTALS] = lapTotalsMillis.toLongArray()
    }

    fun resetStopwatch() {
        stopwatchHasStarted = false
        stopwatchRunning = false
        stopwatchElapsedBeforeRunMillis = 0L
        stopwatchStartedAtElapsedRealtime = 0L
        lapTotalsMillis = emptyList()
        savedStateHandle[KEY_STOPWATCH_STARTED] = false
        savedStateHandle[KEY_STOPWATCH_RUNNING] = false
        savedStateHandle[KEY_STOPWATCH_ELAPSED] = 0L
        savedStateHandle[KEY_STOPWATCH_STARTS_AT] = 0L
        savedStateHandle[KEY_LAP_TOTALS] = longArrayOf()
    }

    private fun startTimerFromSelection() {
        val duration = selectedTimerSeconds * 1_000L
        if (duration <= 0L) return
        val now = SystemClock.elapsedRealtime()
        timerHasStarted = true
        timerRunning = true
        timerPaused = false
        timerCompleted = false
        timerCompletionDismissed = false
        timerTotalMillis = duration
        timerRemainingWhenPausedMillis = duration
        timerEndsAtElapsedRealtime = now + duration
        savedStateHandle[KEY_TIMER_STARTED] = true
        savedStateHandle[KEY_TIMER_RUNNING] = true
        savedStateHandle[KEY_TIMER_PAUSED] = false
        savedStateHandle[KEY_TIMER_COMPLETED] = false
        savedStateHandle[KEY_TIMER_COMPLETION_DISMISSED] = false
        savedStateHandle[KEY_TIMER_TOTAL_MS] = duration
        savedStateHandle[KEY_TIMER_ENDS_AT] = timerEndsAtElapsedRealtime
        savedStateHandle[KEY_TIMER_PAUSED_REMAINING] = duration
    }

    private fun completeTimer() {
        if (!timerRunning && timerCompleted) return
        timerRunning = false
        timerPaused = false
        timerCompleted = true
        timerCompletionDismissed = false
        timerRemainingWhenPausedMillis = 0L
        savedStateHandle[KEY_TIMER_RUNNING] = false
        savedStateHandle[KEY_TIMER_PAUSED] = false
        savedStateHandle[KEY_TIMER_COMPLETED] = true
        savedStateHandle[KEY_TIMER_COMPLETION_DISMISSED] = false
        savedStateHandle[KEY_TIMER_PAUSED_REMAINING] = 0L
        playCompletionTone()
    }

    private fun playCompletionTone() {
        viewModelScope.launch {
            val generator = runCatching {
                ToneGenerator(AudioManager.STREAM_ALARM, 82)
            }.getOrNull() ?: return@launch
            try {
                repeat(3) {
                    runCatching { generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 220) }
                    delay(330L)
                }
            } finally {
                runCatching { generator.release() }
            }
        }
    }

    private fun readSavedLaps(): List<Long> = when (val saved = savedStateHandle.get<Any>(KEY_LAP_TOTALS)) {
        is LongArray -> saved.toList()
        is ArrayList<*> -> saved.filterIsInstance<Long>()
        else -> emptyList()
    }

    companion object {
        const val MODE_CLOCK = "clock"
        const val MODE_TIMER = "timer"
        const val MODE_STOPWATCH = "stopwatch"
        const val DEFAULT_TIMER_SECONDS = 10L * 60L
        const val MIN_TIMER_SECONDS = 60L
        const val MAX_TIMER_SECONDS = 180L * 60L

        private val VALID_MODES = setOf(MODE_CLOCK, MODE_TIMER, MODE_STOPWATCH)

        private const val KEY_MODE = "clock.mode"
        private const val KEY_SELECTED_TIMER_SECONDS = "clock.timer.selected.seconds"
        private const val KEY_TIMER_STARTED = "clock.timer.started"
        private const val KEY_TIMER_RUNNING = "clock.timer.running"
        private const val KEY_TIMER_PAUSED = "clock.timer.paused"
        private const val KEY_TIMER_COMPLETED = "clock.timer.completed"
        private const val KEY_TIMER_COMPLETION_DISMISSED = "clock.timer.completion.dismissed"
        private const val KEY_TIMER_TOTAL_MS = "clock.timer.total.ms"
        private const val KEY_TIMER_ENDS_AT = "clock.timer.ends.at"
        private const val KEY_TIMER_PAUSED_REMAINING = "clock.timer.paused.remaining"
        private const val KEY_STOPWATCH_STARTED = "clock.stopwatch.started"
        private const val KEY_STOPWATCH_RUNNING = "clock.stopwatch.running"
        private const val KEY_STOPWATCH_ELAPSED = "clock.stopwatch.elapsed"
        private const val KEY_STOPWATCH_STARTS_AT = "clock.stopwatch.starts.at"
        private const val KEY_LAP_TOTALS = "clock.stopwatch.lap.totals"
    }
}
