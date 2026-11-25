package com.ricardofrango.firebook.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The account menu: who is signed in, and logout. When the session ends the app returns to login (see AppViewModel).
 *
 * With changes made offline still waiting on the device, logout first asks for a confirmation ([confirmingLogout]):
 * the changes stay on the device and are sent only when the same technician signs in again. Nothing is deleted.
 */
class AccountViewModel(
    observeSignedInUserUseCase: ObserveSignedInUserUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val pendingOfflineChanges: PendingOfflineChanges,
) : ViewModel() {

    /** Null until the user is loaded (the dashboard loads it after a restart). */
    val user: StateFlow<AuthUser?> = observeSignedInUserUseCase()

    private val _confirmingLogout = MutableStateFlow<Int?>(null)

    /** While the user is asked to confirm logout: how many changes wait on the device. Null otherwise. */
    val confirmingLogout: StateFlow<Int?> = _confirmingLogout.asStateFlow()

    /** "Terminar sessão": logs out at once, or asks first when changes wait to be sent. */
    fun logout(): Job = viewModelScope.launch {
        val pending = pendingOfflineChanges.count()
        if (pending > 0) _confirmingLogout.value = pending else logoutUseCase()
    }

    /** The user confirmed: logs out; the changes stay on the device. */
    fun confirmLogout(): Job? {
        if (_confirmingLogout.value == null) return null
        _confirmingLogout.value = null
        return viewModelScope.launch { logoutUseCase() }
    }

    fun cancelLogout() {
        _confirmingLogout.value = null
    }
}
