package com.ricardofrango.firebook.auth.domain

import com.ricardofrango.firebook.auth.Role

/**
 * The signed-in user, as returned by the server.
 *
 * @property email Empty for a user restored from the stored session after a restart, until the server answers.
 * @property mustChangePassword True while the user has a temporary password from an administrator. The app
 * shows only the change password screen until they choose their own.
 */
data class AuthUser(
    val id: String,
    val email: String,
    val name: String,
    val role: Role,
    val mustChangePassword: Boolean = false,
)
