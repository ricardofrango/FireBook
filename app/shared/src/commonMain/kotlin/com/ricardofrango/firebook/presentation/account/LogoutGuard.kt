package com.ricardofrango.firebook.presentation.account

import com.ricardofrango.firebook.auth.domain.LogoutResult
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Why logout was refused: changes wait on the device. [mine] of them are the signed-in technician's; [othersWaiting]
 * when changes made by another technician wait too (they are not counted in [mine], nor attributed to this user).
 * [online] decides whether "Enviar agora" is offered ([canSend]).
 */
data class LogoutBlocked(val mine: Int, val othersWaiting: Boolean, val online: Boolean, val sending: Boolean) {
    /** "Enviar agora" helps only with this technician's changes, and only with a connection. */
    val canSend: Boolean get() = online && mine > 0
}

/** Why the server did not end the session: logout needs it, so the user stays signed in. */
enum class LogoutError {
    /** No connection: logout always needs the server. */
    NO_CONNECTION,
    UNEXPECTED,
}

/**
 * Logout from the account menu and from the forced change-password screen.
 *
 * Refused while any change made offline waits on the device, whoever made it: they must be sent first, under the
 * technician who made them. The refusal ([blocked]) says why and, when online, offers a sync pass ([sendNow]); it closes
 * by itself once the outbox is empty, and logout is then allowed. Nothing is deleted on any path.
 *
 * Otherwise logout asks the server to end the session, and the device ends it only once the server has: with no
 * connection, or when the server fails, the user stays signed in and [error] says why.
 */
class LogoutGuard(
    private val pendingChanges: PendingOfflineChanges,
    private val logoutUseCase: LogoutUseCase,
    private val scope: CoroutineScope,
) {
    private val asked = MutableStateFlow(false)
    private val sending = MutableStateFlow(false)
    private val _error = MutableStateFlow<LogoutError?>(null)
    private var loggingOut = false

    /** While logout is refused because changes wait: why. Null otherwise. */
    val blocked: StateFlow<LogoutBlocked?> =
        combine(asked, pendingChanges.changes, pendingChanges.online, sending) { asked, changes, online, sending ->
            if (asked && changes.total > 0) LogoutBlocked(changes.mine, changes.others > 0, online, sending) else null
        }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Why the last logout did not end the session (no connection, or the server failed). Null otherwise. */
    val error: StateFlow<LogoutError?> = _error.asStateFlow()

    init {
        // Once everything is sent the refusal is over: a later change does not bring it back by itself
        scope.launch { pendingChanges.changes.collect { if (it.total == 0) asked.value = false } }
    }

    /**
     * "Terminar sessão": refused while anything waits on the device; otherwise the server ends the session and then the
     * device does. One at a time.
     */
    fun logout(): Job = scope.launch {
        if (loggingOut) return@launch
        loggingOut = true
        try {
            _error.value = null
            if (pendingChanges.changes.first().total > 0) {
                asked.value = true
                return@launch
            }
            _error.value = when (logoutUseCase()) {
                LogoutResult.LoggedOut -> null
                LogoutResult.NoConnection -> LogoutError.NO_CONNECTION
                LogoutResult.UnexpectedError -> LogoutError.UNEXPECTED
            }
        } finally {
            loggingOut = false
        }
    }

    /** "Enviar agora": a sync pass. Null while one started here is running. The returned job ends when the pass does. */
    fun sendNow(): Job? {
        if (sending.value) return null
        sending.value = true
        return scope.launch {
            try {
                pendingChanges.sendNow()
            } finally {
                sending.value = false
            }
        }
    }

    /** Closes the refusal or the error. */
    fun dismiss() {
        asked.value = false
        _error.value = null
    }
}
