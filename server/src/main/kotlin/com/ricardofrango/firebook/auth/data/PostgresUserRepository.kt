package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.database.toUtc
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.util.UUID

class PostgresUserRepository(private val database: Database) : UserRepository {

    override fun findByEmail(email: String): User? = transaction(database) {
        UsersTable.selectAll().where { UsersTable.email.lowerCase() eq email.lowercase() }.toUsers().singleOrNull()
    }

    override fun findById(id: UUID): User? = transaction(database) {
        UsersTable.selectAll().where { UsersTable.id eq id }.toUsers().singleOrNull()
    }

    override fun create(user: User, now: Instant) {
        transaction(database) {
            UsersTable.insert {
                it[id] = user.id
                it[email] = user.email
                it[name] = user.name
                it[passwordHash] = user.passwordHash
                it[active] = user.active
                it[mustChangePassword] = user.mustChangePassword
                it[nif] = user.nif
                it[signature] = user.signature
                it[createdAt] = now.toUtc()
                it[updatedAt] = now.toUtc()
            }
            saveRoles(user)
        }
    }

    override fun update(user: User, now: Instant) {
        transaction(database) {
            UsersTable.update({ UsersTable.id eq user.id }) {
                it[email] = user.email
                it[name] = user.name
                it[passwordHash] = user.passwordHash
                it[active] = user.active
                it[mustChangePassword] = user.mustChangePassword
                it[nif] = user.nif
                it[updatedAt] = now.toUtc()
            }
            UserRolesTable.deleteWhere { UserRolesTable.userId eq user.id }
            saveRoles(user)
        }
    }

    override fun updateSignature(id: UUID, signature: String, now: Instant) {
        transaction(database) {
            UsersTable.update({ UsersTable.id eq id }) {
                it[UsersTable.signature] = signature
                it[updatedAt] = now.toUtc()
            }
        }
    }

    private fun saveRoles(user: User) {
        UserRolesTable.batchInsert(user.roles.sortedBy { it.ordinal }) {
            this[UserRolesTable.userId] = user.id
            this[UserRolesTable.role] = it.id
        }
    }

    override fun findAll(): List<User> = transaction(database) {
        UsersTable.selectAll().orderBy(UsersTable.name.lowerCase() to SortOrder.ASC, UsersTable.email to SortOrder.ASC).toUsers()
    }

    override fun count(): Long = transaction(database) { UsersTable.selectAll().count() }

    override fun countActiveAdministrators(): Long = transaction(database) {
        UsersTable.innerJoin(UserRolesTable).selectAll()
            .where { (UserRolesTable.role eq Role.ADMINISTRATOR.id) and (UsersTable.active eq true) }
            .count()
    }

    /** The users in this query, each with its profiles (one extra query for all of them). */
    private fun Iterable<ResultRow>.toUsers(): List<User> {
        val rows = toList()
        val roles = UserRolesTable.selectAll().where { UserRolesTable.userId inList rows.map { it[UsersTable.id] } }
            .groupBy({ it[UserRolesTable.userId] }, { Role.fromId(it[UserRolesTable.role]) })
        return rows.map { row ->
            User(
                id = row[UsersTable.id],
                email = row[UsersTable.email],
                name = row[UsersTable.name],
                roles = roles.getValue(row[UsersTable.id]).toSet(),
                active = row[UsersTable.active],
                passwordHash = row[UsersTable.passwordHash],
                mustChangePassword = row[UsersTable.mustChangePassword],
                nif = row[UsersTable.nif],
                signature = row[UsersTable.signature],
            )
        }
    }
}
