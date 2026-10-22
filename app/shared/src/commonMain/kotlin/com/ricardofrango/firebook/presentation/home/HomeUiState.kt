package com.ricardofrango.firebook.presentation.home

import com.ricardofrango.firebook.auth.domain.AuthUser

/** States of the home screen. */
sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Content(val user: AuthUser) : HomeUiState
    data class Error(val error: HomeError) : HomeUiState
}

enum class HomeError {
    NO_CONNECTION,
    UNEXPECTED,
}
