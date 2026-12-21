package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

// In-memory test doubles for the auth domain. The Postgres repositories have their own tests.

class MutableClock(var now: Instant = Instant.parse("2026-10-01T10:00:00Z")) : Clock() {
    fun advance(duration: Duration) {
        now += duration
    }

    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
}

class InMemoryUserRepository : UserRepository {
    val users = mutableMapOf<UUID, User>()

    override fun findByEmail(email: String) = users.values.firstOrNull { it.email.equals(email, ignoreCase = true) }
    override fun findById(id: UUID) = users[id]
    override fun create(user: User, now: Instant) {
        users[user.id] = user
    }
    override fun update(user: User, now: Instant) {
        check(user.id in users) { "No user ${user.id}" }
        // Like the real repository: the signature is changed only by updateSignature
        users[user.id] = user.copy(signature = users.getValue(user.id).signature)
    }
    override fun updateSignature(id: UUID, signature: String, now: Instant) {
        users[id] = users.getValue(id).copy(signature = signature)
    }
    override fun findAll() = users.values.sortedBy { it.name.lowercase() }
    override fun count() = users.size.toLong()
    override fun countActiveAdministrators() = users.values.count { Role.ADMINISTRATOR in it.roles && it.active }.toLong()

    fun deactivate(id: UUID) {
        users[id] = users.getValue(id).copy(active = false)
    }
}

class InMemorySessionRepository : SessionRepository {
    val sessions = mutableMapOf<UUID, Session>()

    override fun create(session: Session) {
        sessions[session.id] = session
    }
    override fun findById(id: UUID) = sessions[id]
    override fun rotateRefreshToken(id: UUID, expectedHash: String, newHash: String, newExpiresAt: Instant, now: Instant): Boolean {
        val session = sessions[id] ?: return false
        if (session.refreshTokenHash != expectedHash || !session.isActive(now)) return false
        sessions[id] = session.copy(refreshTokenHash = newHash, expiresAt = newExpiresAt)
        return true
    }
    override fun revoke(id: UUID, now: Instant) {
        sessions[id]?.takeIf { it.revokedAt == null }?.let { sessions[id] = it.copy(revokedAt = now) }
    }
    override fun revokeAllForUser(userId: UUID, now: Instant, except: UUID?) {
        sessions.values.filter { it.userId == userId && it.id != except }.forEach { revoke(it.id, now) }
    }

    /** Opens an active session for [userId] directly, as a login would. */
    fun open(userId: UUID, now: Instant): Session =
        Session(UUID.randomUUID(), userId, "hash", now, now + Duration.ofHours(24), revokedAt = null).also(::create)
}

/** Returns "temporary-1", "temporary-2", ... so tests can check which password was given out. */
class FakePasswordGenerator : PasswordGenerator {
    private var count = 0
    override fun generate() = "temporary-${++count}"
}

class InMemoryFailedLoginRepository : FailedLoginRepository {
    val attempts = mutableListOf<Pair<String, Instant>>()

    override fun record(email: String, at: Instant) {
        attempts += email to at
    }
    override fun countSince(email: String, since: Instant) = attempts.count { it.first == email && it.second.isAfter(since) }
    override fun clear(email: String) {
        attempts.removeAll { it.first == email }
    }
}

/** Stores passwords as "hashed:<password>" so tests run fast. */
class FakePasswordHasher : PasswordHasher {
    override fun hash(password: String) = "hashed:$password"
    override fun verify(password: String, hash: String) = hash == "hashed:$password"
}

class FakeAccessTokenIssuer : AccessTokenIssuer {
    override val ttl: Duration = Duration.ofHours(1)
    override fun issue(user: User, sessionId: UUID, now: Instant) = "access:${user.id}:$sessionId:$now"
}

fun testUser(
    email: String = "tecnico@alarmes24.pt",
    password: String = "correct-password",
    role: Role = Role.MAINTENANCE_TECHNICIAN,
    active: Boolean = true,
    name: String = "Test User",
    mustChangePassword: Boolean = false,
) = User(
    id = UUID.randomUUID(),
    email = email,
    name = name,
    role = role,
    active = active,
    passwordHash = FakePasswordHasher().hash(password),
    mustChangePassword = mustChangePassword,
)
