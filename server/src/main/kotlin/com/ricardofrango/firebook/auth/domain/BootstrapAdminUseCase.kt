package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role
import java.time.Clock
import java.util.UUID

/**
 * Creates the first administrator when the database has no users yet, so a new environment can be
 * signed into. Does nothing once any user exists.
 */
class BootstrapAdminUseCase(
    private val users: UserRepository,
    private val passwordHasher: PasswordHasher,
    private val clock: Clock,
) {
    /** @return True if the administrator was created. */
    operator fun invoke(email: String, password: String, name: String): Boolean {
        if (users.count() > 0) return false
        val normalizedEmail = normalizeEmail(email)
        require(normalizedEmail.contains('@')) { "Bootstrap admin email is not valid" }
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "Bootstrap admin password must have at least $MIN_PASSWORD_LENGTH characters"
        }
        users.create(
            User(
                id = UUID.randomUUID(),
                email = normalizedEmail,
                name = name,
                roles = setOf(Role.ADMINISTRATOR),
                active = true,
                passwordHash = passwordHasher.hash(password),
            ),
            now = clock.instant(),
        )
        return true
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = PasswordRules.MIN_LENGTH
    }
}
