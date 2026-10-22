package com.ricardofrango.firebook.presentation.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Follows the session so the app shows login when there is none, and the signed-in screens otherwise. */
class AppViewModel(observeSignedInUseCase: ObserveSignedInUseCase) : ViewModel() {

    private val signedIn = observeSignedInUseCase()

    val uiState: StateFlow<AppUiState> = signedIn
        .map { it.toUiState() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, signedIn.value.toUiState())

    private fun Boolean.toUiState() = if (this) AppUiState.SignedIn else AppUiState.SignedOut
}
