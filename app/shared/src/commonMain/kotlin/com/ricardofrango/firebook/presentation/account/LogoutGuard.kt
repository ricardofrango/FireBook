package com.ricardofrango.firebook.presentation.account

import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Why logout was refused: [pending] changes wait on the device. [online] decides whether "Enviar agora" is offered. */
data class LogoutBlocked(val pending: Int, val online: Boolean, val sending: Boolean)

/**
 * Logout from the account menu and from the forced change-password screen: refused while any change made offline waits
 * on the device: they must be sent first, under the technician who made them. With no connection the technician cannot
 * log out. Nothing is deleted on any path. The refusal ([blocked]) says why and, when online,
 * offers a sync pass ([sendNow]); it closes by itself once the outbox is empty, and logout is then allowed.
 */
class LogoutGuard(
    private val pendingChanges: PendingOfflineChanges,
    private val logoutUseCase: LogoutUseCase,
    private val scope: CoroutineScope,
) {
    private val asked = MutableStateFlow(false)
    private val sending = MutableStateFlow(false)

    /** While logout is refused: why. Null otherwise. */
    val blocked: StateFlow<LogoutBlocked?> =
        combine(asked, pendingChanges.count, pendingChanges.online, sending) { asked, pending, online, sending ->
            if (asked && pending > 0) LogoutBlocked(pending, online, sending) else null
        }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        // Once everything is sent the refusal is over: a later change does not bring it back by itself
        scope.launch { pendingChanges.count.collect { if (it == 0) asked.value = false } }
    }

    /** "Terminar sessão": logs out when nothing waits on the device; otherwise refuses and says why. */
    fun logout(): Job = scope.launch {
        if (pendingChanges.count.first() > 0) asked.value = true else logoutUseCase()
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

    fun dismiss() {
        asked.value = false
    }
}
