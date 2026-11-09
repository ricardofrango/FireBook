package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.isValidEmail

/** Loads every user, active or not, ordered by name. */
class GetUsersUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(): UsersResult = repository.list()
}

/** Validates the new user form and creates the user with a temporary password. */
class CreateUserUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(name: String, email: String, role: Role?): CreateUserResult {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()
        if (trimmedName.isEmpty()) return CreateUserResult.MissingName
        if (!isValidEmail(trimmedEmail)) return CreateUserResult.InvalidEmail
        if (role == null) return CreateUserResult.MissingRole
        return repository.create(trimmedEmail, trimmedName, role)
    }
}

/** Validates the edit user form and saves it. */
class UpdateUserUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(id: String, name: String, email: String, role: Role, active: Boolean): UpdateUserResult {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()
        if (trimmedName.isEmpty()) return UpdateUserResult.MissingName
        if (!isValidEmail(trimmedEmail)) return UpdateUserResult.InvalidEmail
        return repository.update(id, trimmedEmail, trimmedName, role, active)
    }
}

/** Gives a user a new temporary password; the server ends their sessions. */
class ResetUserPasswordUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(id: String): ResetPasswordResult = repository.resetPassword(id)
}
