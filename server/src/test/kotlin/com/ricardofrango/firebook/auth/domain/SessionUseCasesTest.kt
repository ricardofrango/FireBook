package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role
import java.time.Duration
import java.util.UUID
import kotlin.test.*

class SessionUseCasesTest {
    private val clock = MutableClock()
    private val users = InMemoryUserRepository()
    private val sessions = InMemorySessionRepository()
    private val policy = AuthPolicy()
    private val login = LoginUseCase(users, sessions, InMemoryFailedLoginRepository(), FakePasswordHasher(), FakeAccessTokenIssuer(), policy, clock)
    private val validate = ValidateSessionUseCase(users, sessions, clock)
    private val logout = LogoutUseCase(sessions, clock)
    private val user = testUser().also { users.create(it, clock.now) }
    private val sessionId = assertIs<LoginUseCase.Result.Success>(login(user.email, "correct-password")).session.sessionId

    @Test
    fun validate_acceptsActiveSession() {
        assertEquals(user, validate(user.id, sessionId))
    }

    @Test
    fun validate_rejectsAfterLogout() {
        logout(sessionId)

        assertNull(validate(user.id, sessionId))
    }

    @Test
    fun validate_rejectsExpiredSession() {
        clock.advance(policy.refreshTokenTtl)

        assertNull(validate(user.id, sessionId))
    }

    @Test
    fun validate_rejectsDeactivatedUser() {
        users.deactivate(user.id)

        assertNull(validate(user.id, sessionId))
    }

    @Test
    fun validate_rejectsSessionOfAnotherUser() {
        assertNull(validate(UUID.randomUUID(), sessionId))
    }

    @Test
    fun validate_rejectsUnknownSession() {
        assertNull(validate(user.id, UUID.randomUUID()))
    }

    @Test
    fun logout_keepsFirstRevocationTime() {
        logout(sessionId)
        val revokedAt = sessions.findById(sessionId)!!.revokedAt
        clock.advance(Duration.ofMinutes(5))

        logout(sessionId)

        assertEquals(revokedAt, sessions.findById(sessionId)!!.revokedAt)
    }

    @Test
    fun bootstrapAdmin_createsAdministratorInEmptyDatabase() {
        val emptyUsers = InMemoryUserRepository()
        val bootstrap = BootstrapAdminUseCase(emptyUsers, FakePasswordHasher(), clock)

        assertTrue(bootstrap(" Admin@Alarmes24.pt", "long-enough-password", "Admin"))

        val admin = emptyUsers.users.values.single()
        assertEquals("admin@alarmes24.pt", admin.email)
        assertEquals(setOf(Role.ADMINISTRATOR), admin.roles)
        assertTrue(FakePasswordHasher().verify("long-enough-password", admin.passwordHash))
    }

    @Test
    fun bootstrapAdmin_doesNothingWhenUsersExist() {
        val bootstrap = BootstrapAdminUseCase(users, FakePasswordHasher(), clock)

        assertFalse(bootstrap("admin@alarmes24.pt", "long-enough-password", "Admin"))
        assertEquals(1, users.count())
    }

    @Test
    fun bootstrapAdmin_rejectsShortPassword() {
        val bootstrap = BootstrapAdminUseCase(InMemoryUserRepository(), FakePasswordHasher(), clock)

        assertFailsWith<IllegalArgumentException> { bootstrap("admin@alarmes24.pt", "short", "Admin") }
    }
}
