package com.ricardofrango.firebook.auth.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.ricardofrango.firebook.auth.domain.AccessTokenIssuer
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.config.AuthConfig
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Issues and verifies access tokens: JWTs signed with HS256 using the environment's `JWT_SECRET`.
 *
 * Claims: `sub` (user ID), `sid` (session ID), `roles` (array of profile ids), `role` (the one profile older code reads, see [com.ricardofrango.firebook.auth.domain.legacyRole]), `iss`, `aud`, `iat`, and `exp`.
 */
class JwtService(config: AuthConfig, clock: Clock) : AccessTokenIssuer {
    private val algorithm = Algorithm.HMAC256(config.jwtSecret)
    private val issuer = config.jwtIssuer
    private val audience = config.jwtAudience

    override val ttl: Duration = config.accessTokenTtl

    val verifier: JWTVerifier = (JWT.require(algorithm).withIssuer(issuer).withAudience(audience)
        .withClaimPresence(SESSION_ID_CLAIM) as JWTVerifier.BaseVerification).build(clock)

    override fun issue(user: User, sessionId: UUID, now: Instant): String =
        JWT.create()
            .withIssuer(issuer)
            .withAudience(audience)
            .withSubject(user.id.toString())
            .withClaim(SESSION_ID_CLAIM, sessionId.toString())
            .withClaim(ROLE_CLAIM, user.legacyRole.id)
            .withArrayClaim(ROLES_CLAIM, user.roles.sortedBy { it.ordinal }.map { it.id }.toTypedArray())
            .withIssuedAt(now)
            .withExpiresAt(now + ttl)
            .sign(algorithm)

    companion object {
        const val SESSION_ID_CLAIM = "sid"
        const val ROLE_CLAIM = "role"
        const val ROLES_CLAIM = "roles"
    }
}
