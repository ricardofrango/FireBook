package com.ricardofrango.firebook.users.domain

import com.ricardofrango.firebook.auth.Role

/**
 * A user as administrators see it in user management.
 *
 * @property roles Every profile of the user (at least one).
 * @property nif Portuguese tax number; always present for a technician in charge.
 * @property mustChangePassword The user still has the temporary password an administrator gave them.
 */
data class ManagedUser(
    val id: String,
    val email: String,
    val name: String,
    val roles: Set<Role>,
    val active: Boolean,
    val mustChangePassword: Boolean,
    val nif: String? = null,
)
