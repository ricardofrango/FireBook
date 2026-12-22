package com.ricardofrango.firebook.auth.data

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

// Exposed mappings of the tables created by V2__users_and_sessions.sql and V3__user_management.sql. Flyway migrations
// remain the only place the schema is defined or changed; these objects only describe it.

object UsersTable : Table("users") {
    val id = javaUUID("id")
    val email = text("email")
    val name = text("name")
    val passwordHash = text("password_hash")
    val active = bool("active")
    val mustChangePassword = bool("must_change_password")
    val nif = text("nif").nullable()
    val signature = text("signature").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")

    override val primaryKey = PrimaryKey(id)
}

/** One row per profile a user holds (V13). */
object UserRolesTable : Table("user_roles") {
    val userId = javaUUID("user_id").references(UsersTable.id)
    val role = text("role")

    override val primaryKey = PrimaryKey(userId, role)
}

object SessionsTable : Table("sessions") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id").references(UsersTable.id)
    val refreshTokenHash = text("refresh_token_hash")
    val createdAt = timestampWithTimeZone("created_at")
    val lastRefreshedAt = timestampWithTimeZone("last_refreshed_at")
    val expiresAt = timestampWithTimeZone("expires_at")
    val revokedAt = timestampWithTimeZone("revoked_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

object FailedLoginsTable : Table("failed_logins") {
    val id = long("id").autoIncrement()
    val email = text("email")
    val attemptedAt = timestampWithTimeZone("attempted_at")

    override val primaryKey = PrimaryKey(id)
}
