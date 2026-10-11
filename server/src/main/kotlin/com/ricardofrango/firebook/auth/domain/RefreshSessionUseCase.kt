package com.ricardofrango.firebook.auth.domain

import java.time.Clock

/**
 * Exchanges a refresh token for a new token pair and extends the session.
 *
 * Each refresh token works once. Presenting a token that was already replaced means it may have
 * been stolen, so the whole session is revoked and the user must log in again.
 */
class RefreshSessionUseCase(
    private val users: UserRepository,
    private val sessions: SessionRepository,
    private val accessTokenIssuer: AccessTokenIssuer,
    private val policy: AuthPolicy,
    private val clock: Clock,
) {
    sealed interface Result {
        data class Success(val session: AuthenticatedSession) : Result
        data object Invalid : Result
    }

    operator fun invoke(refreshToken: String): Result {
        val now = clock.instant()
        val presented = RefreshToken.parse(refreshToken) ?: return Result.Invalid
        val session = sessions.findById(presented.sessionId) ?: return Result.Invalid
        if (!session.isActive(now)) return Result.Invalid

        if (!RefreshToken.hashesMatch(presented.hash(), session.refreshTokenHash)) {
            sessions.revoke(session.id, now)
            return Result.Invalid
        }

        val user = users.findById(session.userId)
        if (user == null || !user.active) {
            sessions.revoke(session.id, now)
            return Result.Invalid
        }

        val next = RefreshToken.generate(session.id)
        val rotated = sessions.rotateRefreshToken(
            id = session.id,
            expectedHash = session.refreshTokenHash,
            newHash = next.hash(),
            newExpiresAt = now + policy.refreshTokenTtl,
            now = now,
        )
        if (!rotated) return Result.Invalid

        return Result.Success(AuthenticatedSession(user, session.id, issueSessionTokens(accessTokenIssuer, policy, user, next, now)))
    }
}
