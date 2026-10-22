package com.ricardofrango.firebook.presentation.login

/** States of the login screen. The form text lives in the screen; this is only the request status. */
sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Error(val error: LoginError) : LoginUiState
}

/** Why login failed, shown to the user as a message. */
enum class LoginError {
    MISSING_FIELDS,
    INVALID_EMAIL,
    INVALID_CREDENTIALS,
    TOO_MANY_ATTEMPTS,
    NO_CONNECTION,
    SERVER_NOT_CONFIGURED,
    UNEXPECTED,
}
