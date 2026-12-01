package com.ricardofrango.firebook.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow

/**
 * The account menu: who is signed in, and logout. When the session ends the app returns to login (see AppViewModel).
 *
 * Logout is refused while changes made offline wait on the device ([logoutBlocked], see [LogoutGuard]).
 */
class AccountViewModel(
    observeSignedInUserUseCase: ObserveSignedInUserUseCase,
    logoutUseCase: LogoutUseCase,
    pendingOfflineChanges: PendingOfflineChanges,
) : ViewModel() {

    /** Null until the user is loaded (the dashboard loads it after a restart). */
    val user: StateFlow<AuthUser?> = observeSignedInUserUseCase()

    private val guard = LogoutGuard(pendingOfflineChanges, logoutUseCase, viewModelScope)

    /** While logout is refused: how many changes wait and whether they can be sent now. Null otherwise. */
    val logoutBlocked: StateFlow<LogoutBlocked?> = guard.blocked

    /** Why the last logout did not end the session: it needs a connection, or the server failed. Null otherwise. */
    val logoutError: StateFlow<LogoutError?> = guard.error

    /** "Terminar sessão": logs out through the server, or refuses while changes wait to be sent or with no connection. */
    fun logout(): Job = guard.logout()

    /** "Enviar agora" on the refusal: a sync pass. */
    fun sendNow(): Job? = guard.sendNow()

    fun dismissLogoutBlocked() = guard.dismiss()
}
