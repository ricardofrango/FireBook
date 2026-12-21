package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role
import java.util.UUID

/**
 * A person who can sign in. Only [active] users can access the application.
 *
 * @property mustChangePassword True while the user has a temporary password from an administrator.
 * Until they choose their own, only the routes to see their account, change the password, save their signature, and log out work.
 */
data class User(
    val id: UUID,
    val email: String,
    val name: String,
    val roles: Set<Role>,
    val active: Boolean,
    val passwordHash: String,
    val mustChangePassword: Boolean = false,
    /** Portuguese tax number, digits only. Always set for a user holding [Role.TECHNICIAN_IN_CHARGE]. */
    val nif: String? = null,
    /** The user's own saved signature as SVG path data (600×200 box). */
    val signature: String? = null,
) {
    init {
        require(roles.isNotEmpty()) { "A user holds at least one profile" }
    }

    /** A user with a single profile. */
    constructor(
        id: UUID, email: String, name: String, role: Role, active: Boolean, passwordHash: String,
        mustChangePassword: Boolean = false, nif: String? = null, signature: String? = null,
    ) : this(id, email, name, setOf(role), active, passwordHash, mustChangePassword, nif, signature)

    /** The first of the user's profiles in the order of [Role]; what older app versions show. */
    val role: Role get() = Role.entries.first { it in roles }

    /** Whether the user holds any of [allowed]; permissions are the union of the user's profiles. */
    fun holdsAny(allowed: Collection<Role>): Boolean = roles.any { it in allowed }

    // Keeps the password hash out of logs and error messages
    override fun toString(): String =
        "User(id=$id, email=$email, roles=${roles.joinToString { it.id }}, active=$active, mustChangePassword=$mustChangePassword)"
}

/** Emails are compared and stored without case or surrounding whitespace. */
fun normalizeEmail(email: String): String = email.trim().lowercase()

private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/** Whether a normalized email looks valid: something, `@`, a domain with a dot. The same check as the apps. */
fun isValidEmail(normalizedEmail: String): Boolean = emailPattern.matches(normalizedEmail)

/** Password length rules for passwords people choose (REQUIREMENTS section 17). */
object PasswordRules {
    const val MIN_LENGTH = 12

    // Long enough for passphrases; bcrypt pre-hashing handles the length, this only bounds the work
    const val MAX_LENGTH = 256

    fun isValidLength(password: String): Boolean = password.length in MIN_LENGTH..MAX_LENGTH
}
