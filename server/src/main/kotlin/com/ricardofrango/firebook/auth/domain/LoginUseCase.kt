package com.ricardofrango.firebook.auth.domain

import java.time.Clock
import java.util.UUID

/**
 * Signs a user in with email and password and opens a new session.
 *
 * Unknown emails, wrong passwords, and inactive accounts all give [Result.InvalidCredentials], so
 * a caller cannot tell which emails exist. After [AuthPolicy.maxFailedLogins] failures within
 * [AuthPolicy.failedLoginWindow], the email is blocked until older failures leave the window.
 */
class LoginUseCase(
    private val users: UserRepository,
    private val sessions: SessionRepository,
    private val failedLogins: FailedLoginRepository,
    private val passwordHasher: PasswordHasher,
    private val accessTokenIssuer: AccessTokenIssuer,
    private val policy: AuthPolicy,
    private val clock: Clock,
) {
    sealed interface Result {
        data class Success(val session: AuthenticatedSession) : Result
        data object InvalidCredentials : Result
        data object TooManyAttempts : Result
    }

    // Verified when the email is unknown, so both cases take about the same time
    private val unknownUserHash by lazy { passwordHasher.hash(UUID.randomUUID().toString()) }

    operator fun invoke(email: String, password: String): Result {
        val now = clock.instant()
        val normalizedEmail = normalizeEmail(email)
        if (normalizedEmail.isEmpty() || password.isEmpty()) return Result.InvalidCredentials

        if (failedLogins.countSince(normalizedEmail, now - policy.failedLoginWindow) >= policy.maxFailedLogins) {
            return Result.TooManyAttempts
        }

        val user = users.findByEmail(normalizedEmail)
        val passwordMatches = passwordHasher.verify(password, user?.passwordHash ?: unknownUserHash)
        if (user == null || !passwordMatches || !user.active) {
            failedLogins.record(normalizedEmail, now)
            return Result.InvalidCredentials
        }
        failedLogins.clear(normalizedEmail)

        val refreshToken = RefreshToken.generate(UUID.randomUUID())
        sessions.create(
            Session(
                id = refreshToken.sessionId,
                userId = user.id,
                refreshTokenHash = refreshToken.hash(),
                createdAt = now,
                expiresAt = now + policy.refreshTokenTtl,
                revokedAt = null,
            )
        )
        val tokens = issueSessionTokens(accessTokenIssuer, policy, user, refreshToken, now)
        return Result.Success(AuthenticatedSession(user, refreshToken.sessionId, tokens))
    }
}
