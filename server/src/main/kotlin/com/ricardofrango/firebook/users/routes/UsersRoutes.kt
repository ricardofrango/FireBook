package com.ricardofrango.firebook.users.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.routes.UserPrincipal
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.users.api.CreateUserRequest
import com.ricardofrango.firebook.users.api.ManagedUserResponse
import com.ricardofrango.firebook.users.api.TemporaryPasswordResponse
import com.ricardofrango.firebook.users.api.UpdateUserRequest
import com.ricardofrango.firebook.users.domain.CreateUserUseCase
import com.ricardofrango.firebook.users.domain.ListUsersUseCase
import com.ricardofrango.firebook.users.domain.ResetUserPasswordUseCase
import com.ricardofrango.firebook.users.domain.UpdateUserUseCase
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * User management, for administrators only (REQUIREMENTS section 3.1):
 * - `GET /users`: every user, ordered by name;
 * - `POST /users`: creates a user with a temporary password, returned once (201);
 * - `PUT /users/{id}`: changes email, name, NIF, profiles, and active status;
 * - `POST /users/{id}/reset-password`: gives the user a new temporary password and ends their sessions.
 */
fun Route.usersRoutes(
    listUsers: ListUsersUseCase,
    createUser: CreateUserUseCase,
    updateUser: UpdateUserUseCase,
    resetPassword: ResetUserPasswordUseCase,
) {
    authenticate {
        withRoles(Role.ADMINISTRATOR) {
            route("/users") {
                get {
                    val users = withContext(Dispatchers.IO) { listUsers() }
                    call.respond(users.map { it.toManagedResponse() })
                }

                post {
                    val request = call.receive<CreateUserRequest>()
                    when (val result = withContext(Dispatchers.IO) { createUser(request.email, request.name, request.profiles(), request.nif) }) {
                        is CreateUserUseCase.Result.Created -> call.respond(
                            HttpStatusCode.Created,
                            TemporaryPasswordResponse(result.user.toManagedResponse(), result.temporaryPassword),
                        )
                        CreateUserUseCase.Result.InvalidEmail -> call.respondInvalidEmail()
                        CreateUserUseCase.Result.InvalidName -> call.respondInvalidName()
                        CreateUserUseCase.Result.MissingRoles -> call.respondMissingRoles()
                        CreateUserUseCase.Result.InvalidTaxNumber -> call.respondInvalidTaxNumber()
                        CreateUserUseCase.Result.EmailInUse -> call.respondEmailInUse()
                    }
                }

                put("/{id}") {
                    val userId = call.userIdParameter() ?: return@put call.respondNotFound()
                    val request = call.receive<UpdateUserRequest>()
                    val actorId = call.principal<UserPrincipal>()!!.userId
                    val result = withContext(Dispatchers.IO) {
                        updateUser(actorId, userId, request.email, request.name, request.profiles(), request.active, request.nif, fromOldApp = request.roles.isEmpty())
                    }
                    when (result) {
                        is UpdateUserUseCase.Result.Updated -> call.respond(result.user.toManagedResponse())
                        UpdateUserUseCase.Result.NotFound -> call.respondNotFound()
                        UpdateUserUseCase.Result.InvalidEmail -> call.respondInvalidEmail()
                        UpdateUserUseCase.Result.InvalidName -> call.respondInvalidName()
                        UpdateUserUseCase.Result.MissingRoles -> call.respondMissingRoles()
                        UpdateUserUseCase.Result.InvalidTaxNumber -> call.respondInvalidTaxNumber()
                        UpdateUserUseCase.Result.EmailInUse -> call.respondEmailInUse()
                        UpdateUserUseCase.Result.OwnAccess -> call.respondOwnAccount(
                            "You cannot change your own profile or deactivate your own account",
                        )
                        UpdateUserUseCase.Result.LastAdministrator -> call.respond(
                            HttpStatusCode.Conflict,
                            ErrorResponse(ErrorCodes.LAST_ADMINISTRATOR, "There must be at least one active administrator"),
                        )
                    }
                }

                post("/{id}/reset-password") {
                    val userId = call.userIdParameter() ?: return@post call.respondNotFound()
                    val actorId = call.principal<UserPrincipal>()!!.userId
                    when (val result = withContext(Dispatchers.IO) { resetPassword(actorId, userId) }) {
                        is ResetUserPasswordUseCase.Result.Reset -> call.respond(
                            TemporaryPasswordResponse(result.user.toManagedResponse(), result.temporaryPassword),
                        )
                        ResetUserPasswordUseCase.Result.NotFound -> call.respondNotFound()
                        ResetUserPasswordUseCase.Result.OwnAccount -> call.respondOwnAccount(
                            "Change your own password with POST /auth/change-password",
                        )
                    }
                }
            }
        }
    }
}

private fun ApplicationCall.userIdParameter(): UUID? =
    parameters["id"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }

private suspend fun ApplicationCall.respondNotFound() =
    respond(HttpStatusCode.NotFound, ErrorResponse(ErrorCodes.NOT_FOUND, "User not found"))

private suspend fun ApplicationCall.respondInvalidEmail() =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_EMAIL, "Enter a valid email"))

private suspend fun ApplicationCall.respondInvalidName() =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_NAME, "Enter a name of up to 100 characters"))

private suspend fun ApplicationCall.respondMissingRoles() =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, "Choose at least one profile"))

/** The profiles asked for: `roles`, or an older app's single `role`. */
private fun CreateUserRequest.profiles(): Set<Role> = roles.ifEmpty { setOfNotNull(role) }

private fun UpdateUserRequest.profiles(): Set<Role> = roles.ifEmpty { setOfNotNull(role) }

private suspend fun ApplicationCall.respondInvalidTaxNumber() =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_TAX_NUMBER, "Enter a valid NIF (required for a technician in charge)"))

private suspend fun ApplicationCall.respondEmailInUse() =
    respond(HttpStatusCode.Conflict, ErrorResponse(ErrorCodes.EMAIL_IN_USE, "A user with this email already exists"))

private suspend fun ApplicationCall.respondOwnAccount(message: String) =
    respond(HttpStatusCode.Conflict, ErrorResponse(ErrorCodes.OWN_ACCOUNT, message))

private fun User.toManagedResponse() = ManagedUserResponse(
    id = id.toString(),
    email = email,
    name = name,
    role = legacyRole,
    roles = roles,
    active = active,
    mustChangePassword = mustChangePassword,
    nif = nif,
)
