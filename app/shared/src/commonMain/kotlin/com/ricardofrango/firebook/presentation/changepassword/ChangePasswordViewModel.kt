package com.ricardofrango.firebook.presentation.changepassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.ChangePasswordResult
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Replaces the signed-in user's password: forced after logging in with a temporary password, or by choice.
 * After a forced change the app leaves this screen by itself (see AppViewModel).
 */
class ChangePasswordViewModel(
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val logoutUseCase: LogoutUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ChangePasswordUiState>(ChangePasswordUiState.Idle)
    val uiState: StateFlow<ChangePasswordUiState> = _uiState.asStateFlow()

    fun change(currentPassword: String, newPassword: String, confirmation: String) {
        if (_uiState.value == ChangePasswordUiState.Saving) return
        _uiState.value = ChangePasswordUiState.Saving
        viewModelScope.launch {
            _uiState.value = when (changePasswordUseCase(currentPassword, newPassword, confirmation)) {
                ChangePasswordResult.Changed -> ChangePasswordUiState.Changed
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

    fun logout() {
        viewModelScope.launch { logoutUseCase() }
    }
}
