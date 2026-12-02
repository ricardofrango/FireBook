package com.ricardofrango.firebook.presentation.changepassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.ChangePasswordResult
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.credentials.PasswordSaveRequests
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import com.ricardofrango.firebook.presentation.account.LogoutBlocked
import com.ricardofrango.firebook.presentation.account.LogoutError
import com.ricardofrango.firebook.presentation.account.LogoutGuard
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Replaces the signed-in user's password: forced after logging in with a temporary password, or by choice.
 * After a forced change the app leaves this screen by itself (see AppViewModel). The forced screen's logout is refused
 * while changes made offline wait on the device, as the account menu's is ([LogoutGuard]). A successful change offers
 * the new password to the password manager, to update the saved one; the email is the signed-in user's.
 */
class ChangePasswordViewModel(
    private val changePasswordUseCase: ChangePasswordUseCase,
    logoutUseCase: LogoutUseCase,
    pendingOfflineChanges: PendingOfflineChanges,
    private val observeSignedInUserUseCase: ObserveSignedInUserUseCase,
    private val passwordSaveRequests: PasswordSaveRequests,
) : ViewModel() {

    private val guard = LogoutGuard(pendingOfflineChanges, logoutUseCase, viewModelScope)

    /** While logout is refused: how many changes wait and whether they can be sent now. Null otherwise. */
    val logoutBlocked: StateFlow<LogoutBlocked?> = guard.blocked

    /** Why the last logout did not end the session: it needs a connection, or the server failed. Null otherwise. */
    val logoutError: StateFlow<LogoutError?> = guard.error

    private val _uiState = MutableStateFlow<ChangePasswordUiState>(ChangePasswordUiState.Idle)
    val uiState: StateFlow<ChangePasswordUiState> = _uiState.asStateFlow()

    fun change(currentPassword: String, newPassword: String, confirmation: String) {
        if (_uiState.value == ChangePasswordUiState.Saving) return
        _uiState.value = ChangePasswordUiState.Saving
        viewModelScope.launch {
            _uiState.value = when (changePasswordUseCase(currentPassword, newPassword, confirmation)) {
                ChangePasswordResult.Changed -> {
                    observeSignedInUserUseCase().value?.email?.let { passwordSaveRequests.offer(it, newPassword) }
                    ChangePasswordUiState.Changed
                }
                ChangePasswordResult.WrongCurrentPassword -> ChangePasswordUiState.Error(ChangePasswordError.WRONG_CURRENT)
                ChangePasswordResult.TooShort -> ChangePasswordUiState.Error(ChangePasswordError.TOO_SHORT)
                ChangePasswordResult.Mismatch -> ChangePasswordUiState.Error(ChangePasswordError.MISMATCH)
                ChangePasswordResult.SameAsCurrent -> ChangePasswordUiState.Error(ChangePasswordError.SAME_AS_CURRENT)
                ChangePasswordResult.NoConnection -> ChangePasswordUiState.Error(ChangePasswordError.NO_CONNECTION)
                ChangePasswordResult.UnexpectedError -> ChangePasswordUiState.Error(ChangePasswordError.UNEXPECTED)
            }
        }
    }

    /** Clears an error or the confirmation once the user edits the form. */
    fun onInputChanged() {
        val state = _uiState.value
        if (state is ChangePasswordUiState.Error || state == ChangePasswordUiState.Changed) _uiState.value = ChangePasswordUiState.Idle
    }

    /** "Terminar sessão": logs out through the server, or refuses while changes wait to be sent or with no connection. */
    fun logout(): Job = guard.logout()

    /** "Enviar agora" on the refusal: a sync pass. */
    fun sendNow(): Job? = guard.sendNow()

    fun dismissLogoutBlocked() = guard.dismiss()
}
