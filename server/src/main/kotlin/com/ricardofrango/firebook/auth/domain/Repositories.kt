package com.ricardofrango.firebook.auth.domain

import java.time.Instant
import java.util.UUID

interface UserRepository {
    /** Finds a user by email, ignoring case. */
    fun findByEmail(email: String): User?

    fun findById(id: UUID): User?

    fun create(user: User, now: Instant)

    /** Saves every field of [user] except its ID and its signature (see [updateSignature]). */
    fun update(user: User, now: Instant)

    /** Sets only the signature of [id], so a save never undoes a concurrent change to the user's other fields. */
    fun updateSignature(id: UUID, signature: String, now: Instant)

    /** All users, ordered by name. */
    fun findAll(): List<User>

    fun count(): Long

    fun countActiveAdministrators(): Long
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

    /** Revokes every active session of [userId], except [except] if given (the session making the request). */
    fun revokeAllForUser(userId: UUID, now: Instant, except: UUID? = null)
}

/** Creates the temporary passwords administrators hand to users. */
fun interface PasswordGenerator {
    fun generate(): String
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
