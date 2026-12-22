package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.SessionRepository
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.domain.isValidEmail
import com.ricardofrango.firebook.auth.domain.normalizeEmail
import java.time.Clock
import java.util.UUID

/**
 * An administrator changes a user's email, name, profiles, or active status.
 *
 * - Administrators cannot change their own profile or deactivate themselves, so nobody locks themselves out
 *   by mistake;
 * - The last active administrator cannot lose that profile or be deactivated;
 * - Deactivating a user ends all their sessions. A profile change applies at once to existing sessions,
 *   because each request reads the profile from the database.
 */
class UpdateUserUseCase(
    private val users: UserRepository,
    private val sessions: SessionRepository,
    private val clock: Clock,
) {
    sealed interface Result {
        data class Updated(val user: User) : Result
        data object NotFound : Result
        data object InvalidEmail : Result
        data object InvalidName : Result
        data object MissingRoles : Result
        data object InvalidTaxNumber : Result
        data object EmailInUse : Result
        data object OwnAccess : Result
        data object LastAdministrator : Result
    }

    operator fun invoke(actorId: UUID, userId: UUID, email: String, name: String, roles: Set<Role>, active: Boolean,
        nif: String? = null, fromOldApp: Boolean = false,
    ): Result {
        val current = users.findById(userId) ?: return Result.NotFound
        val normalizedEmail = normalizeEmail(email)
        val normalizedName = normalizeName(name)
        if (!isValidEmail(normalizedEmail)) return Result.InvalidEmail
        if (!isValidName(normalizedName)) return Result.InvalidName
        // An older app knows one profile: sending back the one it was given keeps all of theirs. Any other was chosen there
        // on purpose and replaces them, even one the user holds, so taking a profile away never silently does nothing
        val keepsProfiles = fromOldApp && roles.singleOrNull() == current.legacyRole
        val newRoles = if (keepsProfiles) current.roles else roles
        if (newRoles.isEmpty()) return Result.MissingRoles
        // No NIF in the request (an older app) keeps the current one; an empty one clears it
        val checkedNif = when (val result = checkNif(nif ?: current.nif, newRoles)) {
            NifResult.Invalid -> return Result.InvalidTaxNumber
            is NifResult.Valid -> result.nif
        }
        if (users.findByEmail(normalizedEmail)?.takeIf { it.id != userId } != null) return Result.EmailInUse

        val losesAdministration = Role.ADMINISTRATOR in current.roles && current.active &&
            (Role.ADMINISTRATOR !in newRoles || !active)
        if (userId == actorId && (newRoles != current.roles || active != current.active)) return Result.OwnAccess
        if (losesAdministration && users.countActiveAdministrators() <= 1) return Result.LastAdministrator

        val updated = current.copy(email = normalizedEmail, name = normalizedName, roles = newRoles, active = active, nif = checkedNif)
        val now = clock.instant()
        users.update(updated, now)
        if (current.active && !active) sessions.revokeAllForUser(userId, now)
        return Result.Updated(updated)
    }
}
