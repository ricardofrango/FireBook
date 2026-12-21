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
 * An administrator changes a user's email, name, profile, or active status.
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
        data object InvalidTaxNumber : Result
        data object EmailInUse : Result
        data object OwnAccess : Result
        data object LastAdministrator : Result
    }

    operator fun invoke(actorId: UUID, userId: UUID, email: String, name: String, role: Role, active: Boolean, nif: String? = null): Result {
        val current = users.findById(userId) ?: return Result.NotFound
        val normalizedEmail = normalizeEmail(email)
        val normalizedName = normalizeName(name)
        if (!isValidEmail(normalizedEmail)) return Result.InvalidEmail
        if (!isValidName(normalizedName)) return Result.InvalidName
        val checkedNif = when (val result = checkNif(nif, role)) {
            NifResult.Invalid -> return Result.InvalidTaxNumber
            is NifResult.Valid -> result.nif
        }
        if (users.findByEmail(normalizedEmail)?.takeIf { it.id != userId } != null) return Result.EmailInUse

        val losesAdministration = current.role == Role.ADMINISTRATOR && current.active &&
            (role != Role.ADMINISTRATOR || !active)
        if (userId == actorId && (role != current.role || active != current.active)) return Result.OwnAccess
        if (losesAdministration && users.countActiveAdministrators() <= 1) return Result.LastAdministrator

        val updated = current.copy(email = normalizedEmail, name = normalizedName, role = role, active = active, nif = checkedNif)
        val now = clock.instant()
        users.update(updated, now)
        if (current.active && !active) sessions.revokeAllForUser(userId, now)
        return Result.Updated(updated)
    }
}
