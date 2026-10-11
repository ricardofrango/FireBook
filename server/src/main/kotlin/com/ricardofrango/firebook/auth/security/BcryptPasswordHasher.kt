package com.ricardofrango.firebook.auth.security

import at.favre.lib.crypto.bcrypt.BCrypt
import at.favre.lib.crypto.bcrypt.LongPasswordStrategies
import com.ricardofrango.firebook.auth.domain.PasswordHasher

/**
 * Salted bcrypt password hashes. Passwords longer than bcrypt's 72-byte limit are pre-hashed with
 * SHA-512 instead of being cut off or rejected.
 *
 * @param cost Work factor. Each step doubles the time per hash; tests use the minimum (4).
 */
class BcryptPasswordHasher(private val cost: Int = DEFAULT_COST) : PasswordHasher {
    private val version = BCrypt.Version.VERSION_2B
    private val longPasswordStrategy = LongPasswordStrategies.hashSha512(version)
    private val hasher = BCrypt.with(version, longPasswordStrategy)
    private val verifier = BCrypt.verifyer(version, longPasswordStrategy)

    override fun hash(password: String): String = hasher.hashToString(cost, password.toCharArray())

    override fun verify(password: String, hash: String): Boolean =
        runCatching { verifier.verify(password.toCharArray(), hash).verified }.getOrDefault(false)

    companion object {
        const val DEFAULT_COST = 12
    }
}
