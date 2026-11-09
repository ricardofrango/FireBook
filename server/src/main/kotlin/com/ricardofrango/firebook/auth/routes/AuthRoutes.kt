package com.ricardofrango.firebook.auth.routes

import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.auth.api.UserResponse
import com.ricardofrango.firebook.auth.domain.AuthenticatedSession
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.RefreshSessionUseCase
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.logging.logSignedIn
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
 * - `GET /auth/me`: the signed-in user (requires sign-in).
 */
fun Route.authRoutes(
    login: LoginUseCase,
    refreshSession: RefreshSessionUseCase,
    logout: LogoutUseCase,
    users: UserRepository,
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

private fun User.toResponse() = UserResponse(id = id.toString(), email = email, name = name, role = role)
