package com.ricardofrango.firebook.presentation.userform

/** State of the new user and edit user form. The field values live in the screen. */
sealed interface UserFormUiState {
    data object Idle : UserFormUiState

    data object Saving : UserFormUiState

    data class Error(val error: UserFormError) : UserFormUiState

    /**
     * The user was created, or their password was reset: show [password] once.
     *
     * @property reset True after a password reset, false after creating the user.
     */
    data class TemporaryPassword(val password: String, val reset: Boolean) : UserFormUiState {
        override fun toString() = "TemporaryPassword(reset=$reset)"
    }

    /** The edits were saved; the form closes. */
    data object Saved : UserFormUiState
}

enum class UserFormError {
    MISSING_NAME,
    INVALID_EMAIL,
    MISSING_ROLE,
    MISSING_NIF,
    INVALID_NIF,
    EMAIL_IN_USE,
    OWN_ACCOUNT,
    LAST_ADMINISTRATOR,
    NOT_FOUND,
    NO_CONNECTION,
    UNEXPECTED,
}
