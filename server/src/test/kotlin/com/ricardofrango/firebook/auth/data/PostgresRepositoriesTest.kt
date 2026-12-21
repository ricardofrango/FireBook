package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.Session
import com.ricardofrango.firebook.auth.domain.testUser
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.database.connectExposed
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.database.migrate
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class PostgresRepositoriesTest {
    private val dataSource = createDataSource(TestDatabase.newDatabase()).also { migrate(it) }
    private val database = connectExposed(dataSource)
    private val users = PostgresUserRepository(database)
    private val sessions = PostgresSessionRepository(database)
    private val failedLogins = PostgresFailedLoginRepository(database)
    private val now = Instant.parse("2026-10-01T10:00:00Z")

    @AfterTest
    fun closeDataSource() = dataSource.close()

    @Test
    fun users_roundTripAndFindByEmailIgnoringCase() {
        val user = testUser(email = "tecnico@alarmes24.pt", role = Role.ADMINISTRATIVE)
        users.create(user, now)

        assertEquals(user, users.findById(user.id))
        assertEquals(user, users.findByEmail("TECNICO@alarmes24.pt"))
        assertNull(users.findByEmail("other@alarmes24.pt"))
        assertEquals(1, users.count())
    }

    @Test
    fun users_injectionAttemptIsTreatedAsPlainValue() {
        users.create(testUser(email = "tecnico@alarmes24.pt"), now)

        assertNull(users.findByEmail("' OR '1'='1"))
        assertNull(users.findByEmail("x'; DROP TABLE users; --"))
        assertEquals(1, users.count())
    }

    @Test
    fun users_emailIsUniqueIgnoringCase() {
        users.create(testUser(email = "tecnico@alarmes24.pt"), now)

        assertFails { users.create(testUser(email = "Tecnico@Alarmes24.pt"), now) }
    }

    @Test
    fun users_updateFindAllAndCountActiveAdministrators() {
        val admin = testUser(email = "admin@alarmes24.pt", role = Role.ADMINISTRATOR, name = "Zélia").also { users.create(it, now) }
        val user = testUser(email = "ana@alarmes24.pt", name = "ana", mustChangePassword = true).also { users.create(it, now) }
        assertEquals(user, users.findById(user.id))
        assertEquals(1, users.countActiveAdministrators())

        val changed = user.copy(
            email = "ana.m@alarmes24.pt", name = "Ana M", roles = setOf(Role.ADMINISTRATOR), active = false,
            passwordHash = "new-hash", mustChangePassword = false,
        )
        users.update(changed, now + Duration.ofMinutes(1))

        assertEquals(changed, users.findById(user.id))
        assertEquals(admin, users.findById(admin.id))
        // Inactive administrators do not count
        assertEquals(1, users.countActiveAdministrators())
        assertEquals(listOf("Ana M", "Zélia"), users.findAll().map { it.name })
    }

    @Test
    fun updateSignature_changesOnlyTheSignature_andUpdateKeepsIt() {
        val user = testUser(role = Role.MAINTENANCE_TECHNICIAN).also { users.create(it, now) }
        val staleRead = users.findById(user.id)!!
        // An administrator deactivates the user and changes the profiles after the stale read
        users.update(staleRead.copy(active = false, roles = setOf(Role.ADMINISTRATIVE)), now)

        users.updateSignature(user.id, "M0 0 L1 1", now)

        val stored = users.findById(user.id)!!
        assertEquals("M0 0 L1 1", stored.signature)
        assertFalse(stored.active)
        assertEquals(setOf(Role.ADMINISTRATIVE), stored.roles)
        // A later administrator edit built from a read before the signature does not wipe it
        users.update(staleRead.copy(name = "Renamed"), now)
        assertEquals("M0 0 L1 1", users.findById(user.id)!!.signature)
    }

    @Test
    fun sessions_revokeAllForUser_keepsOtherUsersAndTheExceptedSession() {
        val user = testUser().also { users.create(it, now) }
        val other = testUser(email = "other@alarmes24.pt").also { users.create(it, now) }
        fun open(userId: UUID) = Session(UUID.randomUUID(), userId, "hash", now, now + Duration.ofHours(24), revokedAt = null)
            .also { sessions.create(it) }
        val kept = open(user.id)
        val revoked = open(user.id)
        val othersSession = open(other.id)
        val later = now + Duration.ofMinutes(5)

        sessions.revokeAllForUser(user.id, later, except = kept.id)

        assertNull(sessions.findById(kept.id)!!.revokedAt)
        assertEquals(later, sessions.findById(revoked.id)!!.revokedAt)
        assertNull(sessions.findById(othersSession.id)!!.revokedAt)

        sessions.revokeAllForUser(user.id, later)
        assertEquals(later, sessions.findById(kept.id)!!.revokedAt)
    }

    @Test
    fun sessions_roundTripRotateAndRevoke() {
        val user = testUser().also { users.create(it, now) }
        val session = Session(UUID.randomUUID(), user.id, "hash-1", now, now + Duration.ofHours(24), revokedAt = null)
        sessions.create(session)
        assertEquals(session, sessions.findById(session.id))

        val later = now + Duration.ofHours(1)
        assertTrue(sessions.rotateRefreshToken(session.id, "hash-1", "hash-2", later + Duration.ofHours(24), later))
        assertFalse(sessions.rotateRefreshToken(session.id, "hash-1", "hash-3", later + Duration.ofHours(24), later))
        assertEquals("hash-2", sessions.findById(session.id)!!.refreshTokenHash)

        sessions.revoke(session.id, later)
        sessions.revoke(session.id, later + Duration.ofMinutes(5))
        assertEquals(later, sessions.findById(session.id)!!.revokedAt)
        assertFalse(sessions.rotateRefreshToken(session.id, "hash-2", "hash-4", later + Duration.ofHours(24), later))
    }

    @Test
    fun sessions_expiredSessionCannotRotate() {
        val user = testUser().also { users.create(it, now) }
        val session = Session(UUID.randomUUID(), user.id, "hash-1", now, now + Duration.ofHours(1), revokedAt = null)
        sessions.create(session)

        val afterExpiry = now + Duration.ofHours(2)
        assertFalse(sessions.rotateRefreshToken(session.id, "hash-1", "hash-2", afterExpiry + Duration.ofHours(24), afterExpiry))
    }

    @Test
    fun failedLogins_countWithinWindowAndClear() {
        failedLogins.record("a@alarmes24.pt", now - Duration.ofMinutes(20))
        failedLogins.record("a@alarmes24.pt", now - Duration.ofMinutes(5))
        failedLogins.record("b@alarmes24.pt", now - Duration.ofMinutes(5))

        assertEquals(1, failedLogins.countSince("a@alarmes24.pt", now - Duration.ofMinutes(15)))

        failedLogins.clear("a@alarmes24.pt")
        assertEquals(0, failedLogins.countSince("a@alarmes24.pt", now - Duration.ofHours(1)))
        assertEquals(1, failedLogins.countSince("b@alarmes24.pt", now - Duration.ofHours(1)))
    }
}
