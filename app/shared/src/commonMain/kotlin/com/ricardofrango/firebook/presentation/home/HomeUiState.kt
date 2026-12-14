package com.ricardofrango.firebook.presentation.home

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.offline.OfflineHome
import com.ricardofrango.firebook.planning.domain.PlanningSummary

/** States of the home dashboard. */
sealed interface HomeUiState {
    data object Loading : HomeUiState

    /**
     * @property mine Only the installations where the user is the usual technician.
     * @property canChooseMine Technicians choose between "As minhas" (the default) and "Todas".
     * @property refreshing Loading again with the current numbers still shown (after switching "As minhas").
     */
    data class Content(
        val user: AuthUser,
        val summary: PlanningSummary,
        val mine: Boolean,
        val canChooseMine: Boolean,
        val refreshing: Boolean = false,
    ) : HomeUiState {
        /** Coordinators and administrators validate submitted visits, and see how many await them. */
        val canValidateVisits: Boolean get() = user.role == Role.ADMINISTRATOR || user.role == Role.COORDINATOR_TECHNICIAN
    }

    data class Error(val error: HomeError) : HomeUiState

    /** No connection, but the device holds the offline package: its installations, to work from without one. */
    data class Offline(val home: OfflineHome) : HomeUiState
}

enum class HomeError {
    NO_CONNECTION,
    UNEXPECTED,
}
