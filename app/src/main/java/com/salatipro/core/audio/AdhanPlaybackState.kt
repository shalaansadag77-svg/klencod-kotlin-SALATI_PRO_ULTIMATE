package com.salatipro.core.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveAdhanState(
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val prayerName: String = "",
    val prayerTimeFormatted: String = "",
    val cityName: String = ""
)

object AdhanPlaybackState {
    private val _state = MutableStateFlow(LiveAdhanState())
    val state: StateFlow<LiveAdhanState> = _state.asStateFlow()

    fun update(transform: (LiveAdhanState) -> LiveAdhanState) {
        _state.value = transform(_state.value)
    }

    fun reset() {
        _state.value = LiveAdhanState()
    }
}
