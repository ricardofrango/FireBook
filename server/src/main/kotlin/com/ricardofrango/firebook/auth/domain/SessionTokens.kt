package com.ricardofrango.firebook.auth.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** Tokens handed to the app after login or refresh. */
data class SessionTokens(
    val accessToken: String,
    val accessTokenTtl: Duration,
    val refreshToken: String,
    val refreshTokenTtl: Duration,
)

/** Creates signed access tokens. Implemented with JWT in the security package. */
interface AccessTokenIssuer {
    val ttl: Duration

    fun issue(user: User, sessionId: UUID, now: Instant): String
}

/**
 * A refresh token is `<session id>.<random secret>`. Only the SHA-256 hash of the secret is stored,
 * so a database leak does not expose usable tokens. The secret is random and long, so a plain hash
 * is enough (unlike passwords).
 */
data class RefreshToken(val sessionId: UUID, val secret: String) {
    val value: String get() = "$sessionId.$secret"

    fun hash(): String = hashSecret(secret)

    companion object {
        private val random = SecureRandom()

        fun generate(sessionId: UUID): RefreshToken {
            val bytes = ByteArray(32).also(random::nextBytes)
            return RefreshToken(sessionId, Base64.getUrlEncoder().withoutPadding().encodeToString(bytes))
        }

        /** Returns null if [value] is not a well-formed refresh token. */
        fun parse(value: String): RefreshToken? {
            val sessionId = value.substringBefore('.', missingDelimiterValue = "")
            val secret = value.substringAfter('.', missingDelimiterValue = "")
            if (secret.isEmpty()) return null
            return runCatching { RefreshToken(UUID.fromString(sessionId), secret) }.getOrNull()
        }

        fun hashSecret(secret: String): String =
            MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()).joinToString("") { "%02x".format(it) }

        /** Compares hashes in constant time. */
        fun hashesMatch(a: String, b: String): Boolean = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
    }
}
