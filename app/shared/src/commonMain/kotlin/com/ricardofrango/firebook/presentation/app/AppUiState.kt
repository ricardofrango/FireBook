package com.ricardofrango.firebook.presentation.app

/** Which part of the app to show: login, or the signed-in screens. */
sealed interface AppUiState {
    data object SignedOut : AppUiState
    data object SignedIn : AppUiState
}
