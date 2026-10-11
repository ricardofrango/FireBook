package com.ricardofrango.firebook.auth.domain

import java.time.Duration
import kotlin.test.*

class RefreshSessionUseCaseTest {
    private val clock = MutableClock()
    private val users = InMemoryUserRepository()
    private val sessions = InMemorySessionRepository()
    private val policy = AuthPolicy()
    private val login = LoginUseCase(users, sessions, InMemoryFailedLoginRepository(), FakePasswordHasher(), FakeAccessTokenIssuer(), policy, clock)
    private val refresh = RefreshSessionUseCase(users, sessions, FakeAccessTokenIssuer(), policy, clock)
    private val user = testUser().also { users.create(it, clock.now) }

    private fun loginTokens() = assertIs<LoginUseCase.Result.Success>(login(user.email, "correct-password")).session

    @Test
    fun validToken_returnsNewTokensAndExtendsSession() {
        val first = loginTokens()
        clock.advance(Duration.ofHours(2))

        val result = assertIs<RefreshSessionUseCase.Result.Success>(refresh(first.tokens.refreshToken))

        assertEquals(first.sessionId, result.session.sessionId)
        assertNotEquals(first.tokens.refreshToken, result.session.tokens.refreshToken)
        assertEquals(clock.now + policy.refreshTokenTtl, sessions.findById(first.sessionId)!!.expiresAt)
    }

    @Test
    fun reusedToken_isRejectedAndRevokesSession() {
        val first = loginTokens()
        val second = assertIs<RefreshSessionUseCase.Result.Success>(refresh(first.tokens.refreshToken)).session

        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh(first.tokens.refreshToken))

        assertNotNull(sessions.findById(first.sessionId)!!.revokedAt)
        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh(second.tokens.refreshToken))
    }

    @Test
    fun expiredSession_isRejected() {
        val first = loginTokens()
        clock.advance(policy.refreshTokenTtl + Duration.ofSeconds(1))

        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh(first.tokens.refreshToken))
    }

    @Test
    fun revokedSession_isRejected() {
        val first = loginTokens()
        sessions.revoke(first.sessionId, clock.now)

        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh(first.tokens.refreshToken))
    }

    @Test
    fun deactivatedUser_isRejectedAndSessionRevoked() {
        val first = loginTokens()
        users.deactivate(user.id)

        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh(first.tokens.refreshToken))
        assertNotNull(sessions.findById(first.sessionId)!!.revokedAt)
    }

    @Test
    fun malformedOrUnknownToken_isRejected() {
        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh("not-a-token"))
        assertEquals(RefreshSessionUseCase.Result.Invalid, refresh(RefreshToken.generate(java.util.UUID.randomUUID()).value))
    }
}
