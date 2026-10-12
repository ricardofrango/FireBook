package com.ricardofrango.firebook.auth.domain

import java.time.Instant
import java.util.UUID

/**
 * A signed-in session, created at login. It stays valid until [expiresAt] (moved forward on
 * every refresh) unless it is revoked first, for example by logout.
 *
 * The session ID is the `sid` claim of every access token issued for it, so revoking the session
 * also rejects access tokens that have not expired yet.
 *
 * @property refreshTokenHash Hash of the only refresh token currently valid for this session.
 */
data class Session(
    val id: UUID,
    val userId: UUID,
    val refreshTokenHash: String,
    val createdAt: Instant,
    val expiresAt: Instant,
    val revokedAt: Instant?,
) {
    fun isActive(now: Instant): Boolean = revokedAt == null && now.isBefore(expiresAt)
}
