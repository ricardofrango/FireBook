package com.ricardofrango.firebook.users.api

import com.ricardofrango.firebook.auth.Role
import kotlinx.serialization.Serializable

// Request and response bodies of the /users endpoints (administrators only), shared by the server and the apps.

/** A user as administrators see it. Returned by `GET /users` and `PUT /users/{id}`. */
@Serializable
data class ManagedUserResponse(
    val id: String,
    val email: String,
    val name: String,
    val role: Role,
    val active: Boolean,
    /** True until the user replaces the temporary password from an administrator. */
    val mustChangePassword: Boolean,
    /** Portuguese tax number; always present for a technician in charge. */
    val nif: String? = null,
)

/** Body of `POST /users`. */
@Serializable
data class CreateUserRequest(
    val email: String,
    val name: String,
    val role: Role,
    /** Required for a technician in charge; optional otherwise. Must pass the Portuguese check digit. */
    val nif: String? = null,
)

/** Body of `PUT /users/{id}`: the full new state of the user. */
@Serializable
data class UpdateUserRequest(
    val email: String,
    val name: String,
    val role: Role,
    val active: Boolean,
    val nif: String? = null,
)

/** An active user with a saved signature, offered when concluding a visit. */
@Serializable
data class SignerResponse(
    val id: String,
    val name: String,
    /** SVG path data (600×200 box). */
    val signature: String,
)

/** Returned by `GET /signers`: who can sign as technician in charge and as coordinator. */
@Serializable
data class SignersResponse(
    val techniciansInCharge: List<SignerResponse>,
    val coordinators: List<SignerResponse>,
)

/**
 * Returned by `POST /users` (201) and `POST /users/{id}/reset-password` (200). [temporaryPassword] is
 * shown only in this response; the server keeps only its hash.
 */
@Serializable
data class TemporaryPasswordResponse(
    val user: ManagedUserResponse,
    val temporaryPassword: String,
) {
    override fun toString() = "TemporaryPasswordResponse(user=$user)"
}
