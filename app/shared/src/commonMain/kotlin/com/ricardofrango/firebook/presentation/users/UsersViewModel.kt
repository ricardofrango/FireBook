package com.ricardofrango.firebook.presentation.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.users.domain.GetUsersUseCase
import com.ricardofrango.firebook.users.domain.ManagedUser
import com.ricardofrango.firebook.users.domain.UsersResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** User list for administrators: loads the users and filters them by search text and profile. */
class UsersViewModel(
    private val getUsersUseCase: GetUsersUseCase,
    private val observeSignedInUserUseCase: ObserveSignedInUserUseCase,
) : ViewModel() {

    private sealed interface Loaded {
        data object Loading : Loaded
        data class Failed(val error: UsersError) : Loaded
        data class Users(val users: List<ManagedUser>) : Loaded
    }

    private val loaded = MutableStateFlow<Loaded>(Loaded.Loading)
    private val _filter = MutableStateFlow(UsersFilter())

    val filter: StateFlow<UsersFilter> = _filter.asStateFlow()

    val uiState: StateFlow<UsersUiState> = combine(loaded, _filter, ::toUiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UsersUiState.Loading)

    init {
        load()
    }

    /**
     * Loads the list. With [quietly], the current list stays on screen while it reloads, for example after a
     * user was created or edited.
     */
    fun load(quietly: Boolean = false) {
        if (!quietly || loaded.value !is Loaded.Users) loaded.value = Loaded.Loading
        viewModelScope.launch {
            loaded.value = when (val result = getUsersUseCase()) {
                is UsersResult.Success -> Loaded.Users(result.users)
                UsersResult.NoConnection -> Loaded.Failed(UsersError.NO_CONNECTION)
                UsersResult.UnexpectedError -> Loaded.Failed(UsersError.UNEXPECTED)
            }
        }
    }

    fun onQueryChanged(query: String) {
        _filter.value = _filter.value.copy(query = query)
    }

    fun onRoleFilterChanged(role: Role?) {
        _filter.value = _filter.value.copy(role = role)
    }

    /** The loaded user with [id], for the edit screen. */
    fun user(id: String): ManagedUser? = (loaded.value as? Loaded.Users)?.users?.firstOrNull { it.id == id }

    private fun toUiState(loaded: Loaded, filter: UsersFilter): UsersUiState = when (loaded) {
        Loaded.Loading -> UsersUiState.Loading
        is Loaded.Failed -> UsersUiState.Error(loaded.error)
        is Loaded.Users -> {
            val signedInId = observeSignedInUserUseCase().value?.id
            UsersUiState.Content(
                users = loaded.users.filter { it.matches(filter) },
                hasOtherUsers = loaded.users.any { it.id != signedInId },
            )
        }
    }
}

/** Search ignores case and surrounding spaces, and looks in the name and the email. */
internal fun ManagedUser.matches(filter: UsersFilter): Boolean {
    val query = filter.query.trim()
    val matchesQuery = query.isEmpty() || name.contains(query, ignoreCase = true) || email.contains(query, ignoreCase = true)
    return matchesQuery && (filter.role == null || filter.role in roles)
}
