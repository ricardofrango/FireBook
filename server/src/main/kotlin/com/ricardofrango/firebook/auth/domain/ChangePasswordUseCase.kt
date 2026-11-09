package com.ricardofrango.firebook.auth.domain

import java.time.Clock
import java.util.UUID

/**
 * A signed-in user replaces their password, for example the temporary one from an administrator.
 * Ends the user's other sessions; the session making the request stays signed in.
 */
class ChangePasswordUseCase(
    private val users: UserRepository,
    private val sessions: SessionRepository,
    private val passwordHasher: PasswordHasher,
    private val clock: Clock,
) {
    sealed interface Result {
        data object Changed : Result
        data object WrongCurrentPassword : Result
        data object InvalidNewPassword : Result
        data object SameAsCurrent : Result
    }

    operator fun invoke(userId: UUID, sessionId: UUID, currentPassword: String, newPassword: String): Result {
        val user = users.findById(userId) ?: return Result.WrongCurrentPassword
        if (!passwordHasher.verify(currentPassword, user.passwordHash)) return Result.WrongCurrentPassword
        if (!PasswordRules.isValidLength(newPassword)) return Result.InvalidNewPassword
        if (newPassword == currentPassword) return Result.SameAsCurrent

        val now = clock.instant()
        users.update(user.copy(passwordHash = passwordHasher.hash(newPassword), mustChangePassword = false), now)
        sessions.revokeAllForUser(userId, now, except = sessionId)
        return Result.Changed
    }
}
