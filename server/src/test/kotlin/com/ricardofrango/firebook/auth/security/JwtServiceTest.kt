package com.ricardofrango.firebook.auth.security

import com.auth0.jwt.exceptions.JWTVerificationException
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.auth.domain.testUser
import com.ricardofrango.firebook.config.AuthConfig
import java.time.Duration
import java.util.UUID
import kotlin.test.*

class JwtServiceTest {
    private val config = AuthConfig(
        jwtSecret = "test-secret-with-at-least-32-characters",
        jwtIssuer = "firebook",
        jwtAudience = "firebook-app",
        accessTokenTtl = Duration.ofMinutes(60),
        refreshTokenTtl = Duration.ofHours(24),
        bootstrapAdmin = null,
    )
    private val clock = MutableClock()
    private val service = JwtService(config, clock)
    private val user = testUser(role = Role.COORDINATOR_TECHNICIAN)
    private val sessionId = UUID.randomUUID()

    @Test
    fun issuedToken_carriesUserSessionAndRole() {
        val decoded = service.verifier.verify(service.issue(user, sessionId, clock.now))

        assertEquals(user.id.toString(), decoded.subject)
        assertEquals(sessionId.toString(), decoded.getClaim(JwtService.SESSION_ID_CLAIM).asString())
        assertEquals("coordinator_technician", decoded.getClaim(JwtService.ROLE_CLAIM).asString())
        assertEquals(clock.now + config.accessTokenTtl, decoded.expiresAtAsInstant)
    }

    @Test
    fun issuedToken_carriesEveryProfile() {
        val several = user.copy(roles = setOf(Role.MAINTENANCE_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE))

        val decoded = service.verifier.verify(service.issue(several, sessionId, clock.now))

        assertEquals(listOf("technician_in_charge", "maintenance_technician"), decoded.getClaim(JwtService.ROLES_CLAIM).asList(String::class.java))
        // The single claim older code reads never names the profile it does not know
        assertEquals("coordinator_technician", decoded.getClaim(JwtService.ROLE_CLAIM).asString())
    }

    @Test
    fun expiredToken_isRejected() {
        val token = service.issue(user, sessionId, clock.now)
        clock.advance(config.accessTokenTtl + Duration.ofSeconds(1))

        assertFailsWith<JWTVerificationException> { service.verifier.verify(token) }
    }

    @Test
    fun tokenSignedWithAnotherSecret_isRejected() {
        val other = JwtService(config.copy(jwtSecret = "another-secret-with-at-least-32-chars"), clock)

        assertFailsWith<JWTVerificationException> { service.verifier.verify(other.issue(user, sessionId, clock.now)) }
    }

    @Test
    fun tokenForAnotherAudience_isRejected() {
        val other = JwtService(config.copy(jwtAudience = "backoffice"), clock)

        assertFailsWith<JWTVerificationException> { service.verifier.verify(other.issue(user, sessionId, clock.now)) }
    }
}
