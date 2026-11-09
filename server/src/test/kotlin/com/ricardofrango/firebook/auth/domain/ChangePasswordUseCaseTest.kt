package com.ricardofrango.firebook.auth.domain

import kotlin.test.*

class ChangePasswordUseCaseTest {
    private val clock = MutableClock()
    private val users = InMemoryUserRepository()
    private val sessions = InMemorySessionRepository()
    private val hasher = FakePasswordHasher()
    private val changePassword = ChangePasswordUseCase(users, sessions, hasher, clock)
    private val user = testUser(password = "temporary-1", mustChangePassword = true).also { users.create(it, clock.now) }
    private val current = sessions.open(user.id, clock.now)

    @Test
    fun change_storesNewPassword_clearsTemporaryFlag_andEndsOtherSessions() {
        val other = sessions.open(user.id, clock.now)

        assertEquals(ChangePasswordUseCase.Result.Changed, changePassword(user.id, current.id, "temporary-1", "my-new-password-1"))

        val stored = users.findById(user.id)!!
        assertTrue(hasher.verify("my-new-password-1", stored.passwordHash))
        assertFalse(stored.mustChangePassword)
        assertNull(sessions.findById(current.id)!!.revokedAt)
        assertNotNull(sessions.findById(other.id)!!.revokedAt)
    }

    @Test
    fun change_rejectsWrongCurrentPassword() {
        assertEquals(
            ChangePasswordUseCase.Result.WrongCurrentPassword,
            changePassword(user.id, current.id, "wrong", "my-new-password-1"),
        )
        assertTrue(users.findById(user.id)!!.mustChangePassword)
    }

    @Test
    fun change_rejectsNewPasswordOutsideLengthRules() {
        assertEquals(ChangePasswordUseCase.Result.InvalidNewPassword, changePassword(user.id, current.id, "temporary-1", "a".repeat(11)))
        assertEquals(ChangePasswordUseCase.Result.InvalidNewPassword, changePassword(user.id, current.id, "temporary-1", "a".repeat(257)))
        assertEquals(ChangePasswordUseCase.Result.Changed, changePassword(user.id, current.id, "temporary-1", "a".repeat(12)))
    }

    @Test
    fun change_rejectsSamePassword() {
        val longPassword = "temporary-password-1"
        val other = testUser(email = "b@alarmes24.pt", password = longPassword).also { users.create(it, clock.now) }

        assertEquals(ChangePasswordUseCase.Result.SameAsCurrent, changePassword(other.id, current.id, longPassword, longPassword))
    }
}
