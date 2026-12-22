package com.ricardofrango.firebook.auth.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

class RoleAuthorizationConfig {
    var allowedRoles: Set<Role> = emptySet()
}

private val RoleAuthorization = createRouteScopedPlugin("RoleAuthorization", ::RoleAuthorizationConfig) {
    val allowedRoles = pluginConfig.allowedRoles
    on(AuthenticationChecked) { call ->
        val principal = call.principal<UserPrincipal>() ?: return@on
        if (principal.mustChangePassword) {
            call.respondPasswordChangeRequired()
        } else if (principal.roles.none { it in allowedRoles }) {
            call.respond(
                HttpStatusCode.Forbidden,
                ErrorResponse(ErrorCodes.FORBIDDEN, "Your profile does not allow this action"),
            )
        }
    }
}

/** The answer to a user who still has a temporary password, on every route that refuses them. */
internal suspend fun ApplicationCall.respondPasswordChangeRequired() = respond(
    HttpStatusCode.Forbidden,
    ErrorResponse(ErrorCodes.PASSWORD_CHANGE_REQUIRED, "Choose a new password to continue"),
)

/**
 * Limits the routes in [build] to users with one of [roles] (REQUIREMENTS section 3). Must be
 * used inside `authenticate { ... }`. Other signed-in users get `403 forbidden`, and users who still
 * have a temporary password get `403 password_change_required`.
 *
 * Every feature route goes inside `withRoles`. Only the `/auth` routes a user needs with a temporary
 * password (`/auth/me`, `/auth/change-password`, `/auth/logout`) are outside it, and `PUT /auth/me/signature`, which
 * is for every profile and refuses such a user itself.
 */
fun Route.withRoles(vararg roles: Role, build: Route.() -> Unit): Route {
    val route = createChild(RolesRouteSelector(roles.toSet()))
    route.install(RoleAuthorization) { allowedRoles = roles.toSet() }
    route.build()
    return route
}

private class RolesRouteSelector(private val roles: Set<Role>) : RouteSelector() {
    override suspend fun evaluate(context: RoutingResolveContext, segmentIndex: Int) = RouteSelectorEvaluation.Transparent

    override fun toString(): String = "(roles ${roles.joinToString { it.id }})"
}
