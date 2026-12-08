package com.seatatthetable.app.core.reminders

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A seat to open, set when the person taps a reminder notification. The app shell consumes it. */
object DeepLinks {
    private val _seat = MutableStateFlow<String?>(null)
    val seat: StateFlow<String?> = _seat.asStateFlow()

    fun openSeat(seatId: String?) {
        if (!seatId.isNullOrBlank()) _seat.value = seatId
    }

    fun consumed() {
        _seat.value = null
    }
}
