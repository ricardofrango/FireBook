package com.ricardofrango.firebook.auth.routes

import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ChangePasswordRequest
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.auth.domain.AuthenticatedSession
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.RefreshSessionUseCase
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.api.SaveSignatureRequest
import com.ricardofrango.firebook.logging.logSignedIn
import com.ricardofrango.firebook.users.domain.SaveOwnSignatureUseCase
import io.ktor.http.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * - `POST /auth/login`: email and password in, tokens out.
 * - `POST /auth/refresh`: refresh token in, new tokens out. The old refresh token stops working.
 * - `POST /auth/logout`: ends the current session (requires sign-in).
 * - `POST /auth/change-password`: replaces the password and ends the user's other sessions (requires sign-in;
 *   works with a temporary password).
 * - `GET /auth/me`: the signed-in user, with their saved signature if any (requires sign-in).
 * - `PUT /auth/me/signature`: saves or replaces the user's own signature (requires sign-in; `403
 *   password_change_required` with a temporary password, which an administrator knows and could sign with).
 */
fun Route.authRoutes(
    login: LoginUseCase,
    refreshSession: RefreshSessionUseCase,
    logout: LogoutUseCase,
    changePassword: ChangePasswordUseCase,
    users: UserRepository,
    saveSignature: SaveOwnSignatureUseCase,
) {
    route("/auth") {
        post("/login") {
            val request = call.receive<LoginRequest>()
            when (val result = withContext(Dispatchers.IO) { login(request.email, request.password) }) {
                is LoginUseCase.Result.Success -> {
                    call.logSignedIn(result.session.user.id, result.session.sessionId)
                    call.respond(result.session.toResponse())
                }
                LoginUseCase.Result.InvalidCredentials -> call.respond(
                    HttpStatusCode.Unauthorized,
                    ErrorResponse(ErrorCodes.INVALID_CREDENTIALS, "Invalid email or password"),
                )
                LoginUseCase.Result.TooManyAttempts -> call.respond(
                    HttpStatusCode.TooManyRequests,
                    ErrorResponse(ErrorCodes.TOO_MANY_ATTEMPTS, "Too many failed attempts. Try again later"),
                )
            }
        }

        post("/refresh") {
            val request = call.receive<RefreshRequest>()
            when (val result = withContext(Dispatchers.IO) { refreshSession(request.refreshToken) }) {
                is RefreshSessionUseCase.Result.Success -> {
                    call.logSignedIn(result.session.user.id, result.session.sessionId)
                    call.respond(result.session.toResponse())
                }
                RefreshSessionUseCase.Result.Invalid -> call.respond(
                    HttpStatusCode.Unauthorized,
                    ErrorResponse(ErrorCodes.INVALID_REFRESH_TOKEN, "Session ended. Sign in again"),
                )
            }
        }

        authenticate {
            post("/logout") {
                val principal = call.principal<UserPrincipal>()!!
                withContext(Dispatchers.IO) { logout(principal.sessionId) }
                call.respond(HttpStatusCode.NoContent)
            }

            post("/change-password") {
                val principal = call.principal<UserPrincipal>()!!
                val request = call.receive<ChangePasswordRequest>()
                val result = withContext(Dispatchers.IO) {
                    changePassword(principal.userId, principal.sessionId, request.currentPassword, request.newPassword)
                }
                when (result) {
                    ChangePasswordUseCase.Result.Changed -> call.respond(HttpStatusCode.NoContent)
                    ChangePasswordUseCase.Result.WrongCurrentPassword -> call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(ErrorCodes.WRONG_PASSWORD, "The current password is wrong"),
                    )
                    ChangePasswordUseCase.Result.InvalidNewPassword -> call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(ErrorCodes.INVALID_PASSWORD, "The new password must have 12 to 256 characters"),
                    )
                    ChangePasswordUseCase.Result.SameAsCurrent -> call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(ErrorCodes.SAME_PASSWORD, "The new password must be different from the current one"),
                    )
                }
            }

            put("/me/signature") {
                val principal = call.principal<UserPrincipal>()!!
                // The administrator who gave the temporary password knows it, and could sign as the user
                if (principal.mustChangePassword) return@put call.respondPasswordChangeRequired()
                val request = call.receive<SaveSignatureRequest>()
                when (withContext(Dispatchers.IO) { saveSignature(principal.userId, request.signature) }) {
                    SaveOwnSignatureUseCase.Result.Saved -> call.respond(HttpStatusCode.NoContent)
                    SaveOwnSignatureUseCase.Result.Missing -> call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(ErrorCodes.MISSING_SIGNATURE, "Draw a signature"),
                    )
                    SaveOwnSignatureUseCase.Result.TooLong -> call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(ErrorCodes.SIGNATURE_TOO_LONG, "The signature is too long"),
                    )
                    SaveOwnSignatureUseCase.Result.NotFound -> call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse(ErrorCodes.NOT_FOUND, "User not found"),
                    )
                }
            }

            get("/me") {
                val principal = call.principal<UserPrincipal>()!!
                val user = withContext(Dispatchers.IO) { users.findById(principal.userId) }!!
                call.respond(user.toResponse())
            }
        }
    }
}

private fun AuthenticatedSession.toResponse() = AuthResponse(
    accessToken = tokens.accessToken,
    accessTokenExpiresInSeconds = tokens.accessTokenTtl.seconds,
    refreshToken = tokens.refreshToken,
    refreshTokenExpiresInSeconds = tokens.refreshTokenTtl.seconds,
    user = user.toResponse(),
)

private fun User.toResponse() = UserResponse(
    id = id.toString(),
    email = email,
    name = name,
    role = legacyRole,
    roles = roles,
    mustChangePassword = mustChangePassword,
    hasSignature = !signature.isNullOrBlank(),
    signature = signature?.takeIf { it.isNotBlank() },
)
