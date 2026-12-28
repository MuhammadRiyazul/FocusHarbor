package com.focusharbor.service.media

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One-shot request to open the Wave section. Set when the Wave notification or its content area is tapped,
 * and consumed by the app shell once it has navigated.
 */
object WaveOpenRequest {
    const val ACTION_OPEN_WAVE = "com.focusharbor.wave.OPEN_WAVE"

    private val pendingState = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = pendingState.asStateFlow()

    fun request() {
        pendingState.value = true
    }

    fun consume() {
        pendingState.value = false
    }
}
