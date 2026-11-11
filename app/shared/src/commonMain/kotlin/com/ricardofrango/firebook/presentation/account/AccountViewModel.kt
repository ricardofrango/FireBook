package com.ricardofrango.firebook.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The account menu: who is signed in, and logout. When the session ends the app returns to login (see AppViewModel). */
class AccountViewModel(observeSignedInUserUseCase: ObserveSignedInUserUseCase, private val logoutUseCase: LogoutUseCase) : ViewModel() {

    /** Null until the user is loaded (the dashboard loads it after a restart). */
    val user: StateFlow<AuthUser?> = observeSignedInUserUseCase()

    fun logout() {
        viewModelScope.launch { logoutUseCase() }
    }
}
