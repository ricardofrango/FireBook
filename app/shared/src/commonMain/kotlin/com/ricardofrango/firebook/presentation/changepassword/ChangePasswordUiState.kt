package com.ricardofrango.firebook.presentation.changepassword

/** State of the change password screen. The field values live in the screen. */
sealed interface ChangePasswordUiState {
    data object Idle : ChangePasswordUiState

    data object Saving : ChangePasswordUiState

    data class Error(val error: ChangePasswordError) : ChangePasswordUiState

    /** Changed. A forced change continues to the app on its own; a voluntary one shows a confirmation. */
    data object Changed : ChangePasswordUiState
}

enum class ChangePasswordError { WRONG_CURRENT, TOO_SHORT, MISMATCH, SAME_AS_CURRENT, NO_CONNECTION, UNEXPECTED }
