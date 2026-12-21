package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.FakePasswordGenerator
import com.ricardofrango.firebook.auth.domain.FakePasswordHasher
import com.ricardofrango.firebook.auth.domain.InMemorySessionRepository
import com.ricardofrango.firebook.auth.domain.InMemoryUserRepository
import com.ricardofrango.firebook.auth.domain.MutableClock
import com.ricardofrango.firebook.auth.domain.testUser
import java.util.UUID
import kotlin.test.*

class UserManagementUseCasesTest {
    private val clock = MutableClock()
    private val users = InMemoryUserRepository()
    private val sessions = InMemorySessionRepository()
    private val hasher = FakePasswordHasher()
    private val generator = FakePasswordGenerator()
    private val createUser = CreateUserUseCase(users, hasher, generator, clock)
    private val updateUser = UpdateUserUseCase(users, sessions, clock)
    private val resetPassword = ResetUserPasswordUseCase(users, sessions, hasher, generator, clock)
    private val admin = testUser(email = "admin@alarmes24.pt", role = Role.ADMINISTRATOR, name = "Admin").also { users.create(it, clock.now) }

    // Create

    @Test
    fun create_storesUserWithTemporaryPassword() {
        val result = createUser("  Ana.Mendes@Alarmes24.pt ", "  Ana Mendes ", setOf(Role.MAINTENANCE_TECHNICIAN))

        val created = assertIs<CreateUserUseCase.Result.Created>(result)
        assertEquals("temporary-1", created.temporaryPassword)
        val stored = users.findById(created.user.id)!!
        assertEquals("ana.mendes@alarmes24.pt", stored.email)
        assertEquals("Ana Mendes", stored.name)
        assertEquals(Role.MAINTENANCE_TECHNICIAN, stored.role)
        assertTrue(stored.active)
        assertTrue(stored.mustChangePassword)
        assertTrue(hasher.verify("temporary-1", stored.passwordHash))
        // The temporary password never appears when the result is printed or logged
        assertFalse(result.toString().contains("temporary-1"))
    }

    @Test
    fun create_rejectsInvalidEmailOrName() {
        assertEquals(CreateUserUseCase.Result.InvalidEmail, createUser("ana@", "Ana", setOf(Role.ADMINISTRATIVE)))
        assertEquals(CreateUserUseCase.Result.InvalidName, createUser("ana@alarmes24.pt", "   ", setOf(Role.ADMINISTRATIVE)))
        assertEquals(CreateUserUseCase.Result.InvalidName, createUser("ana@alarmes24.pt", "a".repeat(101), setOf(Role.ADMINISTRATIVE)))
        assertEquals(1, users.count())
    }

    @Test
    fun create_rejectsEmailInUseIgnoringCase() {
        assertEquals(CreateUserUseCase.Result.EmailInUse, createUser("ADMIN@alarmes24.pt", "Other", setOf(Role.ADMINISTRATIVE)))
    }

    // Update

    @Test
    fun update_changesFields() {
        val user = testUser(email = "ana@alarmes24.pt").also { users.create(it, clock.now) }

        val result = updateUser(admin.id, user.id, "ana.m@alarmes24.pt", "Ana M", setOf(Role.COORDINATOR_TECHNICIAN), active = true)

        val updated = assertIs<UpdateUserUseCase.Result.Updated>(result).user
        assertEquals(updated, users.findById(user.id))
        assertEquals("ana.m@alarmes24.pt", updated.email)
        assertEquals(Role.COORDINATOR_TECHNICIAN, updated.role)
        assertEquals(user.passwordHash, updated.passwordHash)
    }

    @Test
    fun update_deactivatingEndsAllSessions() {
        val user = testUser().also { users.create(it, clock.now) }
        val first = sessions.open(user.id, clock.now)
        val second = sessions.open(user.id, clock.now)
        val adminSession = sessions.open(admin.id, clock.now)

        updateUser(admin.id, user.id, user.email, user.name, user.roles, active = false)

        assertFalse(users.findById(user.id)!!.active)
        assertNotNull(sessions.findById(first.id)!!.revokedAt)
        assertNotNull(sessions.findById(second.id)!!.revokedAt)
        assertNull(sessions.findById(adminSession.id)!!.revokedAt)
    }

    @Test
    fun update_keepingActive_doesNotEndSessions() {
        val user = testUser().also { users.create(it, clock.now) }
        val session = sessions.open(user.id, clock.now)

        updateUser(admin.id, user.id, user.email, "New Name", setOf(Role.ADMINISTRATIVE), active = true)

        assertNull(sessions.findById(session.id)!!.revokedAt)
    }

    @Test
    fun update_rejectsUnknownUserAndInvalidFields() {
        assertEquals(UpdateUserUseCase.Result.NotFound, updateUser(admin.id, UUID.randomUUID(), "a@b.pt", "A", setOf(Role.ADMINISTRATIVE), true))
        val user = testUser().also { users.create(it, clock.now) }
        assertEquals(UpdateUserUseCase.Result.InvalidEmail, updateUser(admin.id, user.id, "nope", "A", user.roles, true))
        assertEquals(UpdateUserUseCase.Result.InvalidName, updateUser(admin.id, user.id, user.email, "", user.roles, true))
        assertEquals(UpdateUserUseCase.Result.EmailInUse, updateUser(admin.id, user.id, "Admin@alarmes24.pt", "A", user.roles, true))
    }

    @Test
    fun update_keepingOwnEmail_isNotEmailInUse() {
        val user = testUser(email = "ana@alarmes24.pt").also { users.create(it, clock.now) }

        assertIs<UpdateUserUseCase.Result.Updated>(updateUser(admin.id, user.id, "ANA@alarmes24.pt", "Ana", user.roles, true))
    }

    @Test
    fun update_ownProfileOrStatus_isRefused_butOwnNameCanChange() {
        users.create(testUser(email = "admin2@alarmes24.pt", role = Role.ADMINISTRATOR), clock.now)

        assertEquals(UpdateUserUseCase.Result.OwnAccess, updateUser(admin.id, admin.id, admin.email, admin.name, setOf(Role.ADMINISTRATIVE), true))
        assertEquals(UpdateUserUseCase.Result.OwnAccess, updateUser(admin.id, admin.id, admin.email, admin.name, admin.roles, false))
        assertIs<UpdateUserUseCase.Result.Updated>(updateUser(admin.id, admin.id, admin.email, "Renamed", admin.roles, true))
    }

    @Test
    fun update_lastActiveAdministrator_cannotBeDemotedOrDeactivated() {
        // Another admin acts on the only *active* administrator: the acting one is inactive in this setup
        val inactiveAdmin = testUser(email = "old@alarmes24.pt", role = Role.ADMINISTRATOR, active = false).also { users.create(it, clock.now) }

        assertEquals(
            UpdateUserUseCase.Result.LastAdministrator,
            updateUser(inactiveAdmin.id, admin.id, admin.email, admin.name, setOf(Role.ADMINISTRATIVE), true),
        )
        assertEquals(
            UpdateUserUseCase.Result.LastAdministrator,
            updateUser(inactiveAdmin.id, admin.id, admin.email, admin.name, admin.roles, false),
        )
    }

    @Test
    fun update_administratorCanBeDemoted_whenAnotherIsActive() {
        val other = testUser(email = "admin2@alarmes24.pt", role = Role.ADMINISTRATOR).also { users.create(it, clock.now) }

        assertIs<UpdateUserUseCase.Result.Updated>(updateUser(admin.id, other.id, other.email, other.name, setOf(Role.ADMINISTRATIVE), true))
        assertEquals(1, users.countActiveAdministrators())
    }

    // Reset password

    @Test
    fun resetPassword_givesNewTemporaryPasswordAndEndsSessions() {
        val user = testUser(password = "chosen-password-1").also { users.create(it, clock.now) }
        val session = sessions.open(user.id, clock.now)

        val result = assertIs<ResetUserPasswordUseCase.Result.Reset>(resetPassword(admin.id, user.id))

        assertEquals("temporary-1", result.temporaryPassword)
        val stored = users.findById(user.id)!!
        assertTrue(hasher.verify("temporary-1", stored.passwordHash))
        assertFalse(hasher.verify("chosen-password-1", stored.passwordHash))
        assertTrue(stored.mustChangePassword)
        assertNotNull(sessions.findById(session.id)!!.revokedAt)
        assertFalse(result.toString().contains("temporary-1"))
    }

    @Test
    fun resetPassword_refusesOwnAccountAndUnknownUser() {
        assertEquals(ResetUserPasswordUseCase.Result.OwnAccount, resetPassword(admin.id, admin.id))
        assertEquals(ResetUserPasswordUseCase.Result.NotFound, resetPassword(admin.id, UUID.randomUUID()))
    }

    // List

    @Test
    fun list_returnsAllUsersByName() {
        users.create(testUser(email = "z@alarmes24.pt", name = "zé", active = false), clock.now)
        users.create(testUser(email = "b@alarmes24.pt", name = "Beatriz"), clock.now)

        assertEquals(listOf("Admin", "Beatriz", "zé"), ListUsersUseCase(users)().map { it.name })
    }

    // Several profiles

    @Test
    fun create_acceptsSeveralProfiles_andNeedsAtLeastOne() {
        val both = setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)

        val created = assertIs<CreateUserUseCase.Result.Created>(createUser("ana@alarmes24.pt", "Ana", both, nif = "501964843"))

        assertEquals(both, users.findById(created.user.id)!!.roles)
        assertEquals(Role.TECHNICIAN_IN_CHARGE, created.user.role)
        assertEquals(CreateUserUseCase.Result.MissingRoles, createUser("b@alarmes24.pt", "B", emptySet()))
        // The NIF is required as soon as the profiles include technician in charge
        assertEquals(CreateUserUseCase.Result.InvalidTaxNumber, createUser("c@alarmes24.pt", "C", both))
    }

    @Test
    fun update_lastAdministratorCannotLoseTheProfile_evenWhenKeepingOthers() {
        val result = updateUser(
            actorId = UUID.randomUUID(), userId = admin.id, email = admin.email, name = admin.name,
            roles = setOf(Role.COORDINATOR_TECHNICIAN), active = true,
        )

        assertEquals(UpdateUserUseCase.Result.LastAdministrator, result)
        // Another administrator makes it possible; holding the profile among several is enough
        users.create(testUser(email = "admin2@alarmes24.pt", role = Role.ADMINISTRATOR), clock.now)
        assertIs<UpdateUserUseCase.Result.Updated>(
            updateUser(UUID.randomUUID(), admin.id, admin.email, admin.name, setOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN), true),
        )
        assertEquals(2, users.countActiveAdministrators())
    }
}
