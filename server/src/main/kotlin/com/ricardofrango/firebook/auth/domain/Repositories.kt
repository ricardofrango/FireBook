package com.ricardofrango.firebook.auth.domain

import java.time.Instant
import java.util.UUID

interface UserRepository {
    /** Finds a user by email, ignoring case. */
    fun findByEmail(email: String): User?

    fun findById(id: UUID): User?

    fun create(user: User, now: Instant)

    fun count(): Long
}

interface SessionRepository {
    fun create(session: Session)

    fun findById(id: UUID): Session?

    /**
     * Replaces the refresh token of an active session, only if its current hash is still
     * [expectedHash]. This stops two refreshes with the same token from both succeeding.
     *
     * @return False if the session changed in the meantime.
     */
    fun rotateRefreshToken(id: UUID, expectedHash: String, newHash: String, newExpiresAt: Instant, now: Instant): Boolean

    /** Revokes the session if it is not revoked yet. */
    fun revoke(id: UUID, now: Instant)
}

/** Failed login attempts per email, used to limit password guessing. */
interface FailedLoginRepository {
    fun record(email: String, at: Instant)

    fun countSince(email: String, since: Instant): Int

    fun clear(email: String)
}

interface PasswordHasher {
    fun hash(password: String): String

    fun verify(password: String, hash: String): Boolean
}
