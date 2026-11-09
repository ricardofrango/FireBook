package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.domain.Session
import com.ricardofrango.firebook.auth.domain.SessionRepository
import com.ricardofrango.firebook.database.toUtc
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.UUID

class PostgresSessionRepository(private val database: Database) : SessionRepository {

    override fun create(session: Session) {
        transaction(database) {
            SessionsTable.insert {
                it[id] = session.id
                it[userId] = session.userId
                it[refreshTokenHash] = session.refreshTokenHash
                it[createdAt] = session.createdAt.toUtc()
                it[lastRefreshedAt] = session.createdAt.toUtc()
                it[expiresAt] = session.expiresAt.toUtc()
                it[revokedAt] = session.revokedAt?.toUtc()
            }
        }
    }

    override fun findById(id: UUID): Session? = transaction(database) {
        SessionsTable.selectAll().where { SessionsTable.id eq id }.singleOrNull()?.let { row ->
            Session(
                id = row[SessionsTable.id],
                userId = row[SessionsTable.userId],
                refreshTokenHash = row[SessionsTable.refreshTokenHash],
                createdAt = row[SessionsTable.createdAt].toInstant(),
                expiresAt = row[SessionsTable.expiresAt].toInstant(),
                revokedAt = row[SessionsTable.revokedAt]?.toInstant(),
            )
        }
    }

    override fun rotateRefreshToken(
        id: UUID,
        expectedHash: String,
        newHash: String,
        newExpiresAt: Instant,
        now: Instant,
    ): Boolean = transaction(database) {
        // A single conditional UPDATE, so two refreshes with the same token cannot both succeed
        val updated = SessionsTable.update({
            (SessionsTable.id eq id) and
                (SessionsTable.refreshTokenHash eq expectedHash) and
                SessionsTable.revokedAt.isNull() and
                (SessionsTable.expiresAt greater now.toUtc())
        }) {
            it[refreshTokenHash] = newHash
            it[expiresAt] = newExpiresAt.toUtc()
            it[lastRefreshedAt] = now.toUtc()
        }
        updated == 1
    }

    override fun revokeAllForUser(userId: UUID, now: Instant, except: UUID?) {
        transaction(database) {
            SessionsTable.update({
                val active = (SessionsTable.userId eq userId) and SessionsTable.revokedAt.isNull()
                if (except != null) active and (SessionsTable.id neq except) else active
            }) {
                it[revokedAt] = now.toUtc()
            }
        }
    }

    override fun revoke(id: UUID, now: Instant) {
        transaction(database) {
            SessionsTable.update({ (SessionsTable.id eq id) and SessionsTable.revokedAt.isNull() }) {
                it[revokedAt] = now.toUtc()
            }
        }
    }
}
