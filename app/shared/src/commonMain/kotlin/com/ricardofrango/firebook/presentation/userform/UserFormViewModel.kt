package com.ricardofrango.firebook.presentation.userform

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.users.domain.CreateUserResult
import com.ricardofrango.firebook.users.domain.CreateUserUseCase
import com.ricardofrango.firebook.users.domain.ManagedUser
import com.ricardofrango.firebook.users.domain.ResetPasswordResult
import com.ricardofrango.firebook.users.domain.ResetUserPasswordUseCase
import com.ricardofrango.firebook.users.domain.UpdateUserResult
import com.ricardofrango.firebook.users.domain.UpdateUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Creates a user, or edits [editing]. After creating a user or resetting a password, the temporary password
 * is shown once.
 */
class UserFormViewModel(
    val editing: ManagedUser?,
    private val createUserUseCase: CreateUserUseCase,
    private val updateUserUseCase: UpdateUserUseCase,
    private val resetUserPasswordUseCase: ResetUserPasswordUseCase,
    observeSignedInUserUseCase: ObserveSignedInUserUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<UserFormUiState>(UserFormUiState.Idle)
    val uiState: StateFlow<UserFormUiState> = _uiState.asStateFlow()

    /** Editing their own account: the profiles and the active switch are locked, and the password cannot be reset here. */
    val isOwnAccount: Boolean = editing != null && editing.id == observeSignedInUserUseCase().value?.id

    fun create(name: String, email: String, roles: Set<Role>, nif: String) = launchRequest {
        _uiState.value = when (val result = createUserUseCase(name, email, roles, nif)) {
            is CreateUserResult.Success -> UserFormUiState.TemporaryPassword(result.temporaryPassword, reset = false)
            CreateUserResult.MissingName -> UserFormUiState.Error(UserFormError.MISSING_NAME)
            CreateUserResult.InvalidEmail -> UserFormUiState.Error(UserFormError.INVALID_EMAIL)
            CreateUserResult.MissingRole -> UserFormUiState.Error(UserFormError.MISSING_ROLE)
            CreateUserResult.MissingNif -> UserFormUiState.Error(UserFormError.MISSING_NIF)
            CreateUserResult.InvalidNif -> UserFormUiState.Error(UserFormError.INVALID_NIF)
            CreateUserResult.EmailInUse -> UserFormUiState.Error(UserFormError.EMAIL_IN_USE)
            CreateUserResult.NoConnection -> UserFormUiState.Error(UserFormError.NO_CONNECTION)
            CreateUserResult.UnexpectedError -> UserFormUiState.Error(UserFormError.UNEXPECTED)
        }
    }

    /** Saves the edits. An empty [nif] clears the saved one. */
    fun save(name: String, email: String, roles: Set<Role>, active: Boolean, nif: String) = launchRequest {
        val user = editing ?: return@launchRequest
        _uiState.value = when (updateUserUseCase(user.id, name, email, roles, active, nif)) {
            is UpdateUserResult.Success -> UserFormUiState.Saved
            UpdateUserResult.MissingName -> UserFormUiState.Error(UserFormError.MISSING_NAME)
            UpdateUserResult.InvalidEmail -> UserFormUiState.Error(UserFormError.INVALID_EMAIL)
            UpdateUserResult.MissingRole -> UserFormUiState.Error(UserFormError.MISSING_ROLE)
            UpdateUserResult.MissingNif -> UserFormUiState.Error(UserFormError.MISSING_NIF)
            UpdateUserResult.InvalidNif -> UserFormUiState.Error(UserFormError.INVALID_NIF)
            UpdateUserResult.EmailInUse -> UserFormUiState.Error(UserFormError.EMAIL_IN_USE)
            UpdateUserResult.OwnAccount -> UserFormUiState.Error(UserFormError.OWN_ACCOUNT)
            UpdateUserResult.LastAdministrator -> UserFormUiState.Error(UserFormError.LAST_ADMINISTRATOR)
            UpdateUserResult.NotFound -> UserFormUiState.Error(UserFormError.NOT_FOUND)
            UpdateUserResult.NoConnection -> UserFormUiState.Error(UserFormError.NO_CONNECTION)
            UpdateUserResult.UnexpectedError -> UserFormUiState.Error(UserFormError.UNEXPECTED)
        }
    }

    fun resetPassword() = launchRequest {
        val user = editing ?: return@launchRequest
        _uiState.value = when (val result = resetUserPasswordUseCase(user.id)) {
            is ResetPasswordResult.Success -> UserFormUiState.TemporaryPassword(result.temporaryPassword, reset = true)
            ResetPasswordResult.OwnAccount -> UserFormUiState.Error(UserFormError.OWN_ACCOUNT)
            ResetPasswordResult.NotFound -> UserFormUiState.Error(UserFormError.NOT_FOUND)
            ResetPasswordResult.NoConnection -> UserFormUiState.Error(UserFormError.NO_CONNECTION)
            ResetPasswordResult.UnexpectedError -> UserFormUiState.Error(UserFormError.UNEXPECTED)
        }
    }

    /** Clears an error once the user edits the form. */
    fun onInputChanged() {
        if (_uiState.value is UserFormUiState.Error) _uiState.value = UserFormUiState.Idle
    }

    /** Runs [action] unless a request is already running, showing Saving meanwhile. */
    private fun launchRequest(action: suspend () -> Unit) {
        if (_uiState.value == UserFormUiState.Saving) return
        _uiState.value = UserFormUiState.Saving
        viewModelScope.launch { action() }
    }
}
