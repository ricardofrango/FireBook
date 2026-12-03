package com.ricardofrango.firebook.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.LoginResult
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.credentials.PasswordSaveRequests
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Login screen logic. On success the app leaves this screen because the session starts
 * (see AppViewModel), so the state only goes back to [LoginUiState.Idle]. A successful login with the user's own
 * password offers it to the password manager; one with a temporary password does not.
 */
class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    private val passwordSaveRequests: PasswordSaveRequests,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login(email: String, password: String) = submit(email, password, fromPasswordManager = false)

    /**
     * Signs in with a login the user chose from the password manager. It is already saved there, so the success does
     * not offer to save it again.
     */
    fun loginFromPasswordManager(email: String, password: String) = submit(email, password, fromPasswordManager = true)

    private fun submit(email: String, password: String, fromPasswordManager: Boolean) {
        if (_uiState.value == LoginUiState.Loading) return
        _uiState.value = LoginUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = loginUseCase(email, password)) {
                is LoginResult.Success -> {
                    if (!fromPasswordManager && !result.user.mustChangePassword) {
                        passwordSaveRequests.offer(result.user.email, password)
                    }
                    LoginUiState.Idle
                }
                LoginResult.MissingFields -> LoginUiState.Error(LoginError.MISSING_FIELDS)
                LoginResult.InvalidEmail -> LoginUiState.Error(LoginError.INVALID_EMAIL)
                LoginResult.InvalidCredentials -> LoginUiState.Error(LoginError.INVALID_CREDENTIALS)
                LoginResult.TooManyAttempts -> LoginUiState.Error(LoginError.TOO_MANY_ATTEMPTS)
                LoginResult.NoConnection -> LoginUiState.Error(LoginError.NO_CONNECTION)
                LoginResult.ServerNotConfigured -> LoginUiState.Error(LoginError.SERVER_NOT_CONFIGURED)
                LoginResult.UnexpectedError -> LoginUiState.Error(LoginError.UNEXPECTED)
            }
        }
    }

    /** Hides the error once the user edits the form. */
    fun onInputChanged() {
        if (_uiState.value is LoginUiState.Error) _uiState.value = LoginUiState.Idle
    }
}
