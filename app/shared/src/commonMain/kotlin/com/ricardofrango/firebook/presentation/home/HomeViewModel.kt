package com.ricardofrango.firebook.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.offline.NoOfflineHome
import com.ricardofrango.firebook.offline.OfflineHomeSource
import com.ricardofrango.firebook.planning.domain.GetPlanningSummaryUseCase
import com.ricardofrango.firebook.planning.domain.TechnicianChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The home dashboard: this month's maintenance counts and the alerts (REQUIREMENTS sections 5.2 and 12.2). Loads the
 * signed-in user first, which also gives the account menu its name after a restart. Technicians see their
 * installations by default.
 */
class HomeViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getPlanningSummaryUseCase: GetPlanningSummaryUseCase,
    /** Shown in place of the error when the server cannot be reached and the device holds the package. */
    private val offlineHome: OfflineHomeSource = NoOfflineHome,
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var user: AuthUser? = null
    private var mine: Boolean? = null

    init {
        load()
    }

    /** Loads again. With [quietly], the current numbers stay on screen meanwhile (for example when coming back). */
    fun load(quietly: Boolean = false) {
        val current = _uiState.value
        _uiState.value = if (quietly && current is HomeUiState.Content) current.copy(refreshing = true) else HomeUiState.Loading
        viewModelScope.launch {
            val signedIn = user ?: when (val result = getCurrentUserUseCase()) {
                is CurrentUserResult.Success -> result.user.also { user = it }
                CurrentUserResult.NoConnection -> return@launch showOfflineOr(HomeError.NO_CONNECTION)
                CurrentUserResult.UnexpectedError -> return@launch fail(HomeError.UNEXPECTED)
                // The app is already returning to login
                CurrentUserResult.SignedOut -> return@launch
            }
            val technician = signedIn.role in TECHNICIAN_ROLES
            val onlyMine = mine ?: technician
            val choice = if (onlyMine) TechnicianChoice.Is(signedIn.id) else TechnicianChoice.Any
            when (val result = getPlanningSummaryUseCase(choice)) {
                is LoadResult.Loaded -> _uiState.value = HomeUiState.Content(signedIn, result.value, onlyMine, technician)
                LoadResult.NoConnection -> showOfflineOr(HomeError.NO_CONNECTION)
                LoadResult.NotFound, LoadResult.UnexpectedError -> _uiState.value = HomeUiState.Error(HomeError.UNEXPECTED)
            }
        }
    }

    /** "As minhas" or "Todas", for technicians. */
    fun onMineChanged(onlyMine: Boolean) {
        if (mine == onlyMine) return
        mine = onlyMine
        load(quietly = true)
    }

    private fun fail(error: HomeError) {
        _uiState.value = HomeUiState.Error(error)
    }

    /** Without a connection: the offline home when the device has the package, otherwise the error. */
    private suspend fun showOfflineOr(error: HomeError) {
        _uiState.value = offlineHome.load()?.let { HomeUiState.Offline(it) } ?: HomeUiState.Error(error)
    }

    private companion object {
        val TECHNICIAN_ROLES = setOf(Role.COORDINATOR_TECHNICIAN, Role.MAINTENANCE_TECHNICIAN)
    }
}
