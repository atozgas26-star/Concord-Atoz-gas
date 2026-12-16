package com.example.ui.viewmodel

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

/**
 * Converts an upstream Flow into a StateFlow with non-fatal error isolation so a transient
 * Room/Flow exception on collection never propagates uncaught out of ViewModel/controller scopes.
 */
fun <T> Flow<T>.safeStateIn(
    scope: CoroutineScope,
    started: SharingStarted,
    initialValue: T,
    tag: String = "FlowSafety"
): StateFlow<T> = this
    .catch { err ->
        if (err is CancellationException) throw err
        Log.w(tag, "Non-fatal flow stream error", err)
        emit(initialValue)
    }
    .stateIn(scope, started, initialValue)

fun nonFatalCoroutineExceptionHandler(tag: String): CoroutineExceptionHandler =
    CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.e(tag, "Recovered non-fatal coroutine failure", throwable)
        }
    }
