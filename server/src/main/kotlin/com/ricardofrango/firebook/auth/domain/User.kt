package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role
import java.util.UUID

/** A person who can sign in. Only [active] users can access the application. */
data class User(
    val id: UUID,
    val email: String,
    val name: String,
    val role: Role,
    val active: Boolean,
    val passwordHash: String,
) {
    // Keeps the password hash out of logs and error messages
    override fun toString(): String = "User(id=$id, email=$email, role=${role.id}, active=$active)"
}

/** Emails are compared and stored without case or surrounding whitespace. */
fun normalizeEmail(email: String): String = email.trim().lowercase()
