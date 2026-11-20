package com.ricardofrango.firebook.presentation.app

/** Which part of the app to show: login, the forced password change, or the signed-in screens. */
sealed interface AppUiState {
    data object SignedOut : AppUiState

    /** Signed in with a temporary password: only the change password screen is shown until it is replaced. */
    data object PasswordChangeRequired : AppUiState

    /**
     * @property isAdministrator Shows the administrators' menus, such as "Utilizadores". False until the user is loaded.
     * @property canManageCustomers Administrators, coordinators, and administrative staff create and edit customers and
     * installations; maintenance technicians only look them up. False until the user is loaded.
     * @property canManageExtinguishers Administrators and coordinators register extinguishers and change their status;
     * everyone else only looks them up (REQUIREMENTS section 21, decision 23, to confirm). False until the user is loaded.
     * @property canDoMaintenance Administrators, coordinators, and maintenance technicians start and record maintenance
     * visits; administrative staff do not (REQUIREMENTS section 7). False until the user is loaded.
     * @property canValidateVisits Administrators and coordinators correct and validate submitted visits (REQUIREMENTS
     * sections 3.1 and 3.2). False until the user is loaded.
     */
    data class SignedIn(
        val isAdministrator: Boolean,
        val canManageCustomers: Boolean = false,
        val canManageExtinguishers: Boolean = false,
        val canDoMaintenance: Boolean = false,
        val canValidateVisits: Boolean = false,
    ) : AppUiState
}
