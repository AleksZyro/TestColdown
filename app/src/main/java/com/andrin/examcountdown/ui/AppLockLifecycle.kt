package com.andrin.examcountdown.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel

internal class AppLockLifecycle : ViewModel() {
    var isUnlocked by mutableStateOf(false)
    var isInitialized by mutableStateOf(false)
    private var stoppedAt: Long? = null
    private var documentPending = false
    private var returnedFromDocument = false

    fun launchDocument(launch: () -> Unit) {
        documentPending = true
        try {
            launch()
        } catch (error: Exception) {
            documentPending = false
            throw error
        }
    }

    fun documentResultReceived() {
        returnedFromDocument = documentPending && stoppedAt != null
        documentPending = false
    }

    fun onStop(now: Long, graceMillis: Long): Boolean {
        stoppedAt = now
        returnedFromDocument = false
        return graceMillis == 0L && !documentPending
    }

    fun onResume(now: Long, graceMillis: Long): Boolean {
        val departure = stoppedAt
        val documentReturn = returnedFromDocument
        stoppedAt = null
        documentPending = false
        returnedFromDocument = false
        return departure != null && !documentReturn && now - departure >= graceMillis
    }
}

@Composable
internal fun ObserveAppLockLifecycle(
    session: AppLockLifecycle,
    graceMillis: Long,
    onLock: () -> Unit,
    clock: () -> Long = SystemClock::elapsedRealtime
) {
    val owner = LocalLifecycleOwner.current
    val currentGrace by rememberUpdatedState(graceMillis)
    val currentClock by rememberUpdatedState(clock)
    val lock by rememberUpdatedState(onLock)
    DisposableEffect(owner, session) {
        val observer = LifecycleEventObserver { _, event ->
            val shouldLock = when (event) {
                Lifecycle.Event.ON_STOP -> session.onStop(currentClock(), currentGrace)
                Lifecycle.Event.ON_RESUME -> session.onResume(currentClock(), currentGrace)
                else -> false
            }
            if (shouldLock) lock()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable
internal fun AppLockContentGate(
    preferencesLoaded: Boolean,
    lockEnabled: Boolean,
    lockInitialized: Boolean,
    unlocked: Boolean,
    lockedContent: @Composable () -> Unit
): Boolean {
    val waitingForLock = lockEnabled && !lockInitialized
    if (!preferencesLoaded || waitingForLock) {
        Surface(modifier = Modifier.fillMaxSize()) {}
        return false
    }
    if (lockEnabled && !unlocked) {
        Surface(modifier = Modifier.fillMaxSize()) {}
        lockedContent()
        return false
    }
    return true
}
