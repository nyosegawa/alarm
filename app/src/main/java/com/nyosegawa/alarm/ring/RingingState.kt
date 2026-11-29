package com.nyosegawa.alarm.ring

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The alarm currently ringing. Written by RingingService, read by RingingActivity. */
object RingingState {
    private val _current = MutableStateFlow<RingPayload?>(null)
    val current: StateFlow<RingPayload?> = _current.asStateFlow()

    internal fun set(payload: RingPayload?) {
        _current.value = payload
    }
}
