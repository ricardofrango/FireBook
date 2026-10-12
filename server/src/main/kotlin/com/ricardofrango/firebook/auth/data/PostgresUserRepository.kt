package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.database.toUtc
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant
import java.util.UUID

class PostgresUserRepository(private val database: Database) : UserRepository {

    override fun findByEmail(email: String): User? = transaction(database) {
        UsersTable.selectAll()
            .where { UsersTable.email.lowerCase() eq email.lowercase() }
            .singleOrNull()
            ?.toUser()
    }

    override fun findById(id: UUID): User? = transaction(database) {
        UsersTable.selectAll().where { UsersTable.id eq id }.singleOrNull()?.toUser()
    }

    override fun create(user: User, now: Instant) {
        transaction(database) {
            UsersTable.insert {
                it[id] = user.id
                it[email] = user.email
                it[name] = user.name
                it[passwordHash] = user.passwordHash
                it[role] = user.role.id
                it[active] = user.active
                it[createdAt] = now.toUtc()
                it[updatedAt] = now.toUtc()
            }
        }
    }

    override fun count(): Long = transaction(database) { UsersTable.selectAll().count() }

    private fun ResultRow.toUser() = User(
        id = this[UsersTable.id],
        email = this[UsersTable.email],
        name = this[UsersTable.name],
        role = Role.fromId(this[UsersTable.role]),
        active = this[UsersTable.active],
        passwordHash = this[UsersTable.passwordHash],
    )
}
