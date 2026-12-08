package com.andrin.examcountdown.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory handoff across activity recreation, used on the UI thread.
 * Never put backup contents into saved UI state.
 */
internal class BackupDocumentHandoff {
    private enum class Phase { Idle, Preparing, Ready, Picking, Writing }

    private var phase = Phase.Idle
    private var contents: String? = null
    private val _request = MutableStateFlow<BackupDocumentRequest?>(null)
    private val _notice = MutableStateFlow<String?>(null)

    val request = _request.asStateFlow()
    val notice = _notice.asStateFlow()
    val isBusy: Boolean get() = phase != Phase.Idle

    fun start(): Boolean {
        if (isBusy) return false
        phase = Phase.Preparing
        return true
    }

    fun ready(request: BackupDocumentRequest, contents: String) {
        check(phase == Phase.Preparing)
        this.contents = contents
        phase = Phase.Ready
        _request.value = request
    }

    fun claim(request: BackupDocumentRequest): Boolean {
        if (phase != Phase.Ready || _request.value != request) return false
        phase = Phase.Picking
        _request.value = null
        return true
    }

    fun picked(cancelled: Boolean): String? {
        if (phase != Phase.Picking) {
            if (!cancelled && phase == Phase.Idle) {
                _notice.value = "Backup nicht geschrieben. Bitte starte den Export erneut."
            }
            return null
        }
        if (cancelled) {
            finish()
            return null
        }
        phase = Phase.Writing
        return contents.also { contents = null }
    }

    fun finish(message: String? = null) {
        phase = Phase.Idle
        contents = null
        _request.value = null
        if (message != null) _notice.value = message
    }

    fun clearNotice(message: String) {
        if (_notice.value == message) _notice.value = null
    }
}
