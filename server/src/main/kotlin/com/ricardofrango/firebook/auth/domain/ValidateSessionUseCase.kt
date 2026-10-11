package com.ricardofrango.firebook.auth.domain

import java.time.Clock
import java.util.UUID

/**
 * Checks, on every authenticated request, that the access token's session is still active and its
 * user still active. This is what makes revocation take effect before the token expires.
 *
 * @return The user, or null if the request must be rejected.
 */
class ValidateSessionUseCase(
    private val users: UserRepository,
    private val sessions: SessionRepository,
    private val clock: Clock,
) {
    operator fun invoke(userId: UUID, sessionId: UUID): User? {
        val session = sessions.findById(sessionId) ?: return null
        if (session.userId != userId || !session.isActive(clock.instant())) return null
        return users.findById(userId)?.takeIf { it.active }
    }
}
