package com.ricardofrango.firebook.users.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.users.api.SignerResponse
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.users.domain.ListSignersUseCase
import io.ktor.server.auth.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * `GET /signers`: the active users with a saved signature who can sign a visit as technician in charge or as
 * coordinator, by name. Every signed-in profile (a technician picks them when concluding a visit).
 */
fun Route.signersRoutes(listSigners: ListSignersUseCase) {
    authenticate {
        withRoles(*Role.entries.toTypedArray()) {
            get("/signers") {
                val signers = withContext(Dispatchers.IO) { listSigners() }
                call.respond(signers.toResponse())
            }
        }
    }
}

/** The signers as `GET /signers` and the offline package return them. */
fun ListSignersUseCase.Signers.toResponse() = SignersResponse(
    techniciansInCharge = techniciansInCharge.map { it.toSigner() },
    coordinators = coordinators.map { it.toSigner() },
)

private fun User.toSigner() = SignerResponse(id = id.toString(), name = name, signature = signature!!)
