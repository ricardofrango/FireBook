package com.ricardofrango.firebook.auth.domain

import java.time.Instant
import java.util.UUID

/** Builds the token pair for a session. Shared by login and refresh. */
internal fun issueSessionTokens(
    accessTokenIssuer: AccessTokenIssuer,
    policy: AuthPolicy,
    user: User,
    refreshToken: RefreshToken,
    now: Instant,
): SessionTokens = SessionTokens(
    accessToken = accessTokenIssuer.issue(user, refreshToken.sessionId, now),
    accessTokenTtl = accessTokenIssuer.ttl,
    refreshToken = refreshToken.value,
    refreshTokenTtl = policy.refreshTokenTtl,
)

/** A successful login or refresh. */
data class AuthenticatedSession(val user: User, val sessionId: UUID, val tokens: SessionTokens)
