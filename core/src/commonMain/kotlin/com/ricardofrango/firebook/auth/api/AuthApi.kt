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

/** The signed-in user, returned by login, refresh, and `GET /auth/me`. */
@Serializable
data class UserResponse(
    val id: String,
    val email: String,
    val name: String,
    val role: Role,
)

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
}
