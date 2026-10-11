package com.ricardofrango.firebook.auth.domain

import java.time.Duration
import kotlin.test.*

class LoginUseCaseTest {
    private val clock = MutableClock()
    private val users = InMemoryUserRepository()
    private val sessions = InMemorySessionRepository()
    private val failedLogins = InMemoryFailedLoginRepository()
    private val policy = AuthPolicy()
    private val login = LoginUseCase(users, sessions, failedLogins, FakePasswordHasher(), FakeAccessTokenIssuer(), policy, clock)
    private val user = testUser().also { users.create(it, clock.now) }

    @Test
    fun correctCredentials_openSessionAndReturnTokens() {
        val result = assertIs<LoginUseCase.Result.Success>(login(user.email, "correct-password"))

        val session = assertNotNull(sessions.findById(result.session.sessionId))
        assertEquals(user.id, session.userId)
        assertEquals(clock.now + policy.refreshTokenTtl, session.expiresAt)
        assertEquals(user, result.session.user)
        val refreshToken = assertNotNull(RefreshToken.parse(result.session.tokens.refreshToken))
        assertEquals(session.id, refreshToken.sessionId)
        assertEquals(session.refreshTokenHash, refreshToken.hash())
    }

    @Test
    fun emailIgnoresCaseAndWhitespace() {
        assertIs<LoginUseCase.Result.Success>(login("  TECNICO@Alarmes24.pt ", "correct-password"))
    }

    @Test
    fun passwordIsCaseSensitive() {
        assertEquals(LoginUseCase.Result.InvalidCredentials, login(user.email, "CORRECT-PASSWORD"))
    }

    @Test
    fun wrongPassword_isRejectedAndRecorded() {
        assertEquals(LoginUseCase.Result.InvalidCredentials, login(user.email, "wrong"))

        assertEquals(1, failedLogins.attempts.size)
        assertTrue(sessions.sessions.isEmpty())
    }

    @Test
    fun unknownEmail_givesSameResultAsWrongPassword() {
        assertEquals(LoginUseCase.Result.InvalidCredentials, login("nobody@alarmes24.pt", "correct-password"))
    }

    @Test
    fun inactiveUser_isRejectedEvenWithCorrectPassword() {
        users.deactivate(user.id)

        assertEquals(LoginUseCase.Result.InvalidCredentials, login(user.email, "correct-password"))
    }

    @Test
    fun emptyCredentials_areRejected() {
        assertEquals(LoginUseCase.Result.InvalidCredentials, login("", "correct-password"))
        assertEquals(LoginUseCase.Result.InvalidCredentials, login(user.email, ""))
    }

    @Test
    fun tooManyFailures_blockLoginEvenWithCorrectPassword() {
        repeat(policy.maxFailedLogins) { login(user.email, "wrong") }

        assertEquals(LoginUseCase.Result.TooManyAttempts, login(user.email, "correct-password"))
    }

    @Test
    fun failuresBelowLimit_doNotBlock() {
        repeat(policy.maxFailedLogins - 1) { login(user.email, "wrong") }

        assertIs<LoginUseCase.Result.Success>(login(user.email, "correct-password"))
    }

    @Test
    fun blockEnds_whenFailuresLeaveTheWindow() {
        repeat(policy.maxFailedLogins) { login(user.email, "wrong") }
        clock.advance(policy.failedLoginWindow + Duration.ofSeconds(1))

        assertIs<LoginUseCase.Result.Success>(login(user.email, "correct-password"))
    }

    @Test
    fun successfulLogin_clearsFailures() {
        repeat(policy.maxFailedLogins - 1) { login(user.email, "wrong") }
        login(user.email, "correct-password")

        assertTrue(failedLogins.attempts.isEmpty())
    }
}
