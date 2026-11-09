package com.ricardofrango.firebook.presentation.users

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.users.domain.ManagedUser

/** State of the user list. */
sealed interface UsersUiState {
    data object Loading : UsersUiState

    data class Error(val error: UsersError) : UsersUiState

    /**
     * @property users The users that match the search and profile filter.
     * @property hasOtherUsers False when the signed-in administrator is the only user, to show the empty state.
     */
    data class Content(val users: List<ManagedUser>, val hasOtherUsers: Boolean) : UsersUiState
}

enum class UsersError { NO_CONNECTION, UNEXPECTED }

/** Search text (name or email) and profile filter of the list; a null [role] shows every profile. */
data class UsersFilter(val query: String = "", val role: Role? = null)
