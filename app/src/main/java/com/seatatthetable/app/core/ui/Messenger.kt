package com.seatatthetable.app.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** One place for short user messages. The root composable shows them as snackbars. */
@Singleton
class Messenger @Inject constructor() {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun show(text: String) {
        _messages.tryEmit(text)
    }
}

fun <T> Result<T>.reportTo(messenger: Messenger, success: String? = null): Result<T> =
    onSuccess { success?.let(messenger::show) }
        .onFailure { messenger.show(it.message ?: "Something went wrong.") }

val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }
