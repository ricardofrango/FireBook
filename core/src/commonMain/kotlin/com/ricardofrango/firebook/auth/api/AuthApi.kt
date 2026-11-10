package com.ricardofrango.firebook.auth.api

import com.ricardofrango.firebook.auth.Role
import kotlinx.serialization.Serializable

// Request and response bodies of the /auth endpoints, shared by the server and the apps.

/** Body of `POST /auth/login`. */
@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

/** Body of `POST /auth/refresh`. */
@Serializable
data class RefreshRequest(
    val refreshToken: String,
)

/**
 * Tokens returned by login and refresh.
 *
 * The access token goes in the `Authorization: Bearer` header of every request. The refresh token
 * is used once to get a new pair; it is replaced on every refresh.
 */
@Serializable
data class AuthResponse(
    val accessToken: String,
    val accessTokenExpiresInSeconds: Long,
    val refreshToken: String,
    val refreshTokenExpiresInSeconds: Long,
    val user: UserResponse,
)

/**
 * The signed-in user, returned by login, refresh, and `GET /auth/me`.
 *
 * While [mustChangePassword] is true the user has a temporary password: the app must ask for a new one
 * (`POST /auth/change-password`), and other protected routes answer `403 password_change_required`.
 */
@Serializable
data class UserResponse(
    val id: String,
    val email: String,
    val name: String,
    val role: Role,
    val mustChangePassword: Boolean = false,
)

/** Body of `POST /auth/change-password`. */
@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String,
) {
    override fun toString() = "ChangePasswordRequest(***)"
}

/** Body of every error response. [code] is stable and meant for the apps; [message] is for people. */
@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
)

/** Values of [ErrorResponse.code]. */
object ErrorCodes {
    const val INVALID_REQUEST = "invalid_request"
    const val INVALID_CREDENTIALS = "invalid_credentials"
    const val TOO_MANY_ATTEMPTS = "too_many_attempts"
    const val INVALID_REFRESH_TOKEN = "invalid_refresh_token"
    const val UNAUTHORIZED = "unauthorized"
    const val FORBIDDEN = "forbidden"

    /** The user still has a temporary password; only `/auth/me`, `/auth/change-password`, and `/auth/logout` work. */
    const val PASSWORD_CHANGE_REQUIRED = "password_change_required"
    const val WRONG_PASSWORD = "wrong_password"

    /** The new password does not have 12 to 256 characters. */
    const val INVALID_PASSWORD = "invalid_password"
    const val SAME_PASSWORD = "same_password"

    // User management (/users)
    const val NOT_FOUND = "not_found"
    const val INVALID_EMAIL = "invalid_email"
    const val INVALID_NAME = "invalid_name"
    const val EMAIL_IN_USE = "email_in_use"

    /** Administrators cannot change their own profile, deactivate themselves, or reset their own password. */
    const val OWN_ACCOUNT = "own_account"
    const val LAST_ADMINISTRATOR = "last_administrator"

    // Customers and installations
    const val CUSTOMER_NUMBER_IN_USE = "customer_number_in_use"
    const val INVALID_CUSTOMER_NUMBER = "invalid_customer_number"
    const val INVALID_TAX_NUMBER = "invalid_tax_number"
    const val INVALID_POSTAL_CODE = "invalid_postal_code"
    const val INVALID_CONTACT = "invalid_contact"
    const val INVALID_COORDINATES = "invalid_coordinates"
    const val INVALID_MONTH = "invalid_month"
    const val INVALID_TECHNICIAN = "invalid_technician"

    /** A text field is longer than allowed. */
    const val TEXT_TOO_LONG = "text_too_long"
}
