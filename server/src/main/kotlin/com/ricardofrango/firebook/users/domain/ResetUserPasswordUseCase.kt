package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.domain.PasswordGenerator
import com.ricardofrango.firebook.auth.domain.PasswordHasher
import com.ricardofrango.firebook.auth.domain.SessionRepository
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import java.time.Clock
import java.util.UUID

/**
 * An administrator gives a user a new temporary password, for example when they forgot theirs (until
 * FOUND-005 lets users reset it themselves). All the user's sessions end, and they must choose their own
 * password at the next login. Administrators change their own password with `ChangePasswordUseCase`.
 */
class ResetUserPasswordUseCase(
    private val users: UserRepository,
    private val sessions: SessionRepository,
    private val passwordHasher: PasswordHasher,
    private val passwordGenerator: PasswordGenerator,
    private val clock: Clock,
) {
    sealed interface Result {
        data class Reset(val user: User, val temporaryPassword: String) : Result {
            override fun toString() = "Reset(user=$user)"
        }
        data object NotFound : Result
        data object OwnAccount : Result
    }

    operator fun invoke(actorId: UUID, userId: UUID): Result {
        if (userId == actorId) return Result.OwnAccount
        val user = users.findById(userId) ?: return Result.NotFound
        val temporaryPassword = passwordGenerator.generate()
        val updated = user.copy(passwordHash = passwordHasher.hash(temporaryPassword), mustChangePassword = true)
        val now = clock.instant()
        users.update(updated, now)
        sessions.revokeAllForUser(userId, now)
        return Result.Reset(updated, temporaryPassword)
    }
}
