package com.ricardofrango.firebook.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Home screen logic. For now it shows who is signed in and allows logout; the menus of each
 * profile come with their features. When the session ends, the app returns to login (see AppViewModel).
 */
class HomeViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val logoutUseCase: LogoutUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadUser()
    }

    fun loadUser() {
        _uiState.value = HomeUiState.Loading
        viewModelScope.launch {
            when (val result = getCurrentUserUseCase()) {
                is CurrentUserResult.Success -> _uiState.value = HomeUiState.Content(result.user)
                CurrentUserResult.NoConnection -> _uiState.value = HomeUiState.Error(HomeError.NO_CONNECTION)
                CurrentUserResult.UnexpectedError -> _uiState.value = HomeUiState.Error(HomeError.UNEXPECTED)
                // The app is already returning to login
                CurrentUserResult.SignedOut -> Unit
            }
        }
    }

    fun logout() {
        _uiState.value = HomeUiState.Loading
        viewModelScope.launch { logoutUseCase() }
    }
}
