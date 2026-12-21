package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.PasswordGenerator
import com.ricardofrango.firebook.auth.domain.PasswordHasher
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.domain.isValidEmail
import com.ricardofrango.firebook.auth.domain.normalizeEmail
import java.time.Clock
import java.util.UUID

/**
 * An administrator creates a user with one or more profiles. The user gets a generated temporary password, returned
 * once so the administrator can hand it over, and must choose their own at the first login.
 */
class CreateUserUseCase(
    private val users: UserRepository,
    private val passwordHasher: PasswordHasher,
    private val passwordGenerator: PasswordGenerator,
    private val clock: Clock,
) {
    sealed interface Result {
        /** [temporaryPassword] is not stored anywhere; it cannot be shown again. */
        data class Created(val user: User, val temporaryPassword: String) : Result {
            override fun toString() = "Created(user=$user)"
        }
        data object InvalidEmail : Result
        data object InvalidName : Result
        data object MissingRoles : Result
        data object InvalidTaxNumber : Result
        data object EmailInUse : Result
    }

    operator fun invoke(email: String, name: String, roles: Set<Role>, nif: String? = null): Result {
        val normalizedEmail = normalizeEmail(email)
        val normalizedName = normalizeName(name)
        if (!isValidEmail(normalizedEmail)) return Result.InvalidEmail
        if (!isValidName(normalizedName)) return Result.InvalidName
        if (roles.isEmpty()) return Result.MissingRoles
        val checkedNif = when (val result = checkNif(nif, roles)) {
            NifResult.Invalid -> return Result.InvalidTaxNumber
            is NifResult.Valid -> result.nif
        }
        if (users.findByEmail(normalizedEmail) != null) return Result.EmailInUse

        val temporaryPassword = passwordGenerator.generate()
        val user = User(
            id = UUID.randomUUID(),
            email = normalizedEmail,
            name = normalizedName,
            roles = roles,
            active = true,
            passwordHash = passwordHasher.hash(temporaryPassword),
            mustChangePassword = true,
            nif = checkedNif,
        )
        users.create(user, clock.instant())
        return Result.Created(user, temporaryPassword)
    }
}
