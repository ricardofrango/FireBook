package com.ricardofrango.firebook.presentation.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.MAINTENANCE_PROFILES
import com.ricardofrango.firebook.auth.domain.VALIDATION_PROFILES
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Follows the session so the app shows login when there is none, the change password screen while the user
 * has a temporary password, and the signed-in screens otherwise.
 */
// A user may do anything one of their profiles allows. The technician in charge has the coordinator's permissions.

/** Profiles that create and edit customers and installations (REQUIREMENTS sections 3.1, 3.2, 3.4). */
private val CUSTOMER_MANAGERS = setOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.ADMINISTRATIVE)

private val EXTINGUISHER_MANAGERS = setOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE)

class AppViewModel(
    observeSignedInUseCase: ObserveSignedInUseCase,
    observeSignedInUserUseCase: ObserveSignedInUserUseCase,
) : ViewModel() {

    private val signedIn = observeSignedInUseCase()
    private val user = observeSignedInUserUseCase()

    val uiState: StateFlow<AppUiState> = combine(signedIn, user, ::toUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, toUiState(signedIn.value, user.value))

    private fun toUiState(signedIn: Boolean, user: AuthUser?): AppUiState = when {
        !signedIn -> AppUiState.SignedOut
        user?.mustChangePassword == true -> AppUiState.PasswordChangeRequired
        // After a restart the user is loaded by the home screen; until then no administrator menus
        else -> AppUiState.SignedIn(
            isAdministrator = user?.holdsAny(setOf(Role.ADMINISTRATOR)) == true,
            canManageCustomers = user?.holdsAny(CUSTOMER_MANAGERS) == true,
            canManageExtinguishers = user?.holdsAny(EXTINGUISHER_MANAGERS) == true,
            canDoMaintenance = user?.holdsAny(MAINTENANCE_PROFILES) == true,
            canValidateVisits = user?.holdsAny(VALIDATION_PROFILES) == true,
        )
    }
}
