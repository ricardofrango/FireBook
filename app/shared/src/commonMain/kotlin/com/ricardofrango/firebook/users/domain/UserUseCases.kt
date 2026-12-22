package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.isValidEmail
import com.ricardofrango.firebook.customers.isValidPortugueseTaxNumber

/** Loads every user, active or not, ordered by name. */
class GetUsersUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(): UsersResult = repository.list()
}

/** Validates the new user form and creates the user with a temporary password. */
class CreateUserUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(name: String, email: String, roles: Set<Role>, nif: String): CreateUserResult {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()
        if (trimmedName.isEmpty()) return CreateUserResult.MissingName
        if (!isValidEmail(trimmedEmail)) return CreateUserResult.InvalidEmail
        if (roles.isEmpty()) return CreateUserResult.MissingRole
        val trimmedNif = nif.trim()
        if (Role.TECHNICIAN_IN_CHARGE in roles && trimmedNif.isEmpty()) return CreateUserResult.MissingNif
        if (trimmedNif.isNotEmpty() && !isValidPortugueseTaxNumber(trimmedNif)) return CreateUserResult.InvalidNif
        return repository.create(trimmedEmail, trimmedName, roles, trimmedNif)
    }
}

/**
 * Validates the edit user form and saves it. An empty [nif] clears the saved one (the form always sends what it
 * shows), unless the user is a technician in charge, who needs it.
 */
class UpdateUserUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(id: String, name: String, email: String, roles: Set<Role>, active: Boolean, nif: String): UpdateUserResult {
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()
        if (trimmedName.isEmpty()) return UpdateUserResult.MissingName
        if (!isValidEmail(trimmedEmail)) return UpdateUserResult.InvalidEmail
        if (roles.isEmpty()) return UpdateUserResult.MissingRole
        val trimmedNif = nif.trim()
        if (Role.TECHNICIAN_IN_CHARGE in roles && trimmedNif.isEmpty()) return UpdateUserResult.MissingNif
        if (trimmedNif.isNotEmpty() && !isValidPortugueseTaxNumber(trimmedNif)) return UpdateUserResult.InvalidNif
        return repository.update(id, trimmedEmail, trimmedName, roles, active, trimmedNif)
    }
}

/** Gives a user a new temporary password; the server ends their sessions. */
class ResetUserPasswordUseCase(private val repository: UsersRepository) {
    suspend operator fun invoke(id: String): ResetPasswordResult = repository.resetPassword(id)
}
