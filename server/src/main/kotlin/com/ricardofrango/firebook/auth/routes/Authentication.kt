package com.ricardofrango.firebook.auth.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.ValidateSessionUseCase
import com.ricardofrango.firebook.auth.security.JwtService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * The signed-in user of an authenticated request.
 *
 * @property roles The user's profiles; a route is allowed if any of them is.
 * @property mustChangePassword The user has a temporary password; [withRoles] routes, and saving a signature, refuse the request.
 */
data class UserPrincipal(val userId: UUID, val sessionId: UUID, val roles: Set<Role>, val mustChangePassword: Boolean = false)

/**
 * Installs bearer-token authentication. A request is accepted only if its access token is valid
 * and not expired, and its session and user are still active.
 *
 * Wrap routes with `authenticate { ... }` to require it.
 */
fun Application.configureAuthentication(jwtService: JwtService, validateSession: ValidateSessionUseCase) {
    install(Authentication) {
        jwt {
            verifier(jwtService.verifier)
            validate { credential ->
                val userId = credential.subject?.toUuidOrNull() ?: return@validate null
                val sessionId = credential.payload.getClaim(JwtService.SESSION_ID_CLAIM).asString()?.toUuidOrNull()
                    ?: return@validate null
                val user = withContext(Dispatchers.IO) { validateSession(userId, sessionId) } ?: return@validate null
                // The profiles come from the database, not the token, so a change applies to existing sessions and an older
                // token with a single `role` claim keeps working
                UserPrincipal(user.id, sessionId, user.roles, user.mustChangePassword)
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ErrorResponse(ErrorCodes.UNAUTHORIZED, "Sign in to continue"),
                )
            }
        }
    }
}

private fun String.toUuidOrNull(): UUID? = runCatching { UUID.fromString(this) }.getOrNull()
