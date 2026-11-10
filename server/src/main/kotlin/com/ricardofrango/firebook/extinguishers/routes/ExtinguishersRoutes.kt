package com.ricardofrango.firebook.extinguishers.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.routes.UserPrincipal
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.InstallationDetails
import com.ricardofrango.firebook.extinguishers.api.DueDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherEventDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRefDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherSummaryResponse
import com.ricardofrango.firebook.extinguishers.api.InstallationRefDto
import com.ricardofrango.firebook.extinguishers.api.ReplaceRequest
import com.ricardofrango.firebook.extinguishers.api.StatusReasonRequest
import com.ricardofrango.firebook.extinguishers.api.TransferRequest
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.ChangeStatusResult
import com.ricardofrango.firebook.extinguishers.domain.CreateExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.Due
import com.ricardofrango.firebook.extinguishers.domain.DueDates
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherDetails
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherError
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherEvent
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherInput
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherListItem
import com.ricardofrango.firebook.extinguishers.domain.GetExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.extinguishers.domain.SaveExtinguisherResult
import com.ricardofrango.firebook.extinguishers.domain.UpdateExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.toApi
import com.ricardofrango.firebook.extinguishers.domain.today
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

/** Every profile can see extinguishers (REQUIREMENTS section 3). */
private val READ_ROLES = Role.entries.toTypedArray()

/** Administrators and coordinator technicians manage the registry (to confirm with the client, see section 21). */
private val WRITE_ROLES = arrayOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN)

class ExtinguisherUseCases(
    val list: ListExtinguishersUseCase,
    val get: GetExtinguisherUseCase,
    val create: CreateExtinguisherUseCase,
    val update: UpdateExtinguisherUseCase,
    val changeStatus: ChangeExtinguisherStatusUseCase,
    val getInstallation: GetInstallationUseCase,
    val dueDates: DueDates,
    val clock: Clock,
)

/**
 * Extinguisher registry (REQUIREMENTS section 4.4):
 * - `GET /installations/{id}/extinguishers?query=&filter=all|active|out_of_service`: the installation's extinguishers;
 * - `POST /installations/{id}/extinguishers`: register one;
 * - `GET /extinguishers/{id}`, `PUT /extinguishers/{id}`: see and edit one;
 * - `POST /extinguishers/{id}/remove`, `/reactivate`, `/scrap`, `/replace`, `/transfer`: registry changes, each
 *   returning the changed extinguisher.
 */
fun Route.extinguishersRoutes(useCases: ExtinguisherUseCases, users: UserRepository) {
    authenticate {
        withRoles(*READ_ROLES) {
            get("/installations/{id}/extinguishers") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val filter = when (call.request.queryParameters["filter"]) {
                    null, "all" -> ExtinguisherFilter.ALL
                    "active" -> ExtinguisherFilter.ACTIVE
                    "out_of_service" -> ExtinguisherFilter.OUT_OF_SERVICE
                    else -> return@get call.respondInvalidRequest("Unknown filter")
                }
                val items = withContext(Dispatchers.IO) {
                    useCases.list(id, call.request.queryParameters["query"], filter)?.map { it.toSummary(useCases) }
                } ?: return@get call.respondNotFound()
                call.respond(items)
            }
            get("/extinguishers/{id}") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                call.respondExtinguisher(id, useCases, users, HttpStatusCode.OK)
            }
        }

        withRoles(*WRITE_ROLES) {
            post("/installations/{id}/extinguishers") {
                val installationId = call.idParameter() ?: return@post call.respondNotFound()
                val request = call.receive<ExtinguisherRequest>()
                val result = withContext(Dispatchers.IO) { useCases.create(call.actorId(), installationId, request.toInput()) }
                call.respondSaved(result, useCases, users, HttpStatusCode.Created)
            }
            put("/extinguishers/{id}") {
                val id = call.idParameter() ?: return@put call.respondNotFound()
                val request = call.receive<ExtinguisherRequest>()
                val result = withContext(Dispatchers.IO) { useCases.update(call.actorId(), id, request.toInput()) }
                call.respondSaved(result, useCases, users, HttpStatusCode.OK)
            }
            post("/extinguishers/{id}/remove") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val reason = call.receive<StatusReasonRequest>().reason
                call.respondChanged(id, useCases, users) { useCases.changeStatus.remove(call.actorId(), id, reason) }
            }
            post("/extinguishers/{id}/reactivate") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                call.respondChanged(id, useCases, users) { useCases.changeStatus.reactivate(call.actorId(), id) }
            }
            post("/extinguishers/{id}/scrap") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val reason = call.receive<StatusReasonRequest>().reason
                call.respondChanged(id, useCases, users) { useCases.changeStatus.scrap(call.actorId(), id, reason) }
            }
            post("/extinguishers/{id}/replace") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val replacementId = call.receive<ReplaceRequest>().replacementId.toUuidOrNull()
                    ?: return@post call.respondError(ExtinguisherError.INVALID_REPLACEMENT)
                call.respondChanged(id, useCases, users) { useCases.changeStatus.replace(call.actorId(), id, replacementId) }
            }
            post("/extinguishers/{id}/transfer") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val destinationId = call.receive<TransferRequest>().installationId.toUuidOrNull()
                    ?: return@post call.respondError(ExtinguisherError.INVALID_DESTINATION)
                call.respondChanged(id, useCases, users) { useCases.changeStatus.transfer(call.actorId(), id, destinationId) }
            }
        }
    }
}

private suspend fun ApplicationCall.respondExtinguisher(id: UUID, useCases: ExtinguisherUseCases, users: UserRepository, status: HttpStatusCode) {
    val response = withContext(Dispatchers.IO) { useCases.get(id)?.toResponse(useCases, users) }
    if (response == null) respondNotFound() else respond(status, response)
}

private suspend fun ApplicationCall.respondSaved(
    result: SaveExtinguisherResult,
    useCases: ExtinguisherUseCases,
    users: UserRepository,
    successStatus: HttpStatusCode,
) {
    when (result) {
        is SaveExtinguisherResult.Saved -> respondExtinguisher(result.extinguisher.id, useCases, users, successStatus)
        is SaveExtinguisherResult.Invalid -> respondError(result.error)
        SaveExtinguisherResult.NotFound -> respondNotFound()
    }
}

private suspend fun ApplicationCall.respondChanged(
    id: UUID,
    useCases: ExtinguisherUseCases,
    users: UserRepository,
    change: () -> ChangeStatusResult,
) {
    when (val result = withContext(Dispatchers.IO) { change() }) {
        ChangeStatusResult.Changed -> respondExtinguisher(id, useCases, users, HttpStatusCode.OK)
        is ChangeStatusResult.Invalid -> respondError(result.error)
        ChangeStatusResult.NotFound -> respondNotFound()
    }
}

private suspend fun ApplicationCall.respondError(error: ExtinguisherError) {
    val (status, code, message) = when (error) {
        ExtinguisherError.INVALID_NUMBER -> Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_EXTINGUISHER_NUMBER, "Enter the identification number")
        ExtinguisherError.NUMBER_IN_USE ->
            Triple(HttpStatusCode.Conflict, ErrorCodes.EXTINGUISHER_NUMBER_IN_USE, "An extinguisher in this installation already has this number")
        ExtinguisherError.SERIAL_NUMBER_IN_USE ->
            Triple(HttpStatusCode.Conflict, ErrorCodes.SERIAL_NUMBER_IN_USE, "An extinguisher with this serial number already exists")
        ExtinguisherError.MISSING_AGENT_DESCRIPTION ->
            Triple(HttpStatusCode.BadRequest, ErrorCodes.MISSING_AGENT_DESCRIPTION, "Describe the extinguisher type")
        ExtinguisherError.INVALID_MEASURE ->
            Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_MEASURE, "Enter positive values, and the unit with the capacity")
        ExtinguisherError.INVALID_DATE -> Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_DATE, "Dates must be valid and not in the future")
        ExtinguisherError.DATE_BEFORE_MANUFACTURE ->
            Triple(HttpStatusCode.BadRequest, ErrorCodes.DATE_BEFORE_MANUFACTURE, "The last test and charge cannot be before manufacture")
        ExtinguisherError.TEXT_TOO_LONG -> Triple(HttpStatusCode.BadRequest, ErrorCodes.TEXT_TOO_LONG, "A field is too long")
        ExtinguisherError.MISSING_REASON -> Triple(HttpStatusCode.BadRequest, ErrorCodes.MISSING_REASON, "Enter the reason")
        ExtinguisherError.INVALID_STATUS_CHANGE ->
            Triple(HttpStatusCode.Conflict, ErrorCodes.INVALID_STATUS_CHANGE, "This change does not apply to the extinguisher's status")
        ExtinguisherError.INVALID_REPLACEMENT ->
            Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REPLACEMENT, "Choose another active extinguisher of the same installation")
        ExtinguisherError.INVALID_DESTINATION ->
            Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_DESTINATION, "Choose another active installation")
    }
    respond(status, ErrorResponse(code, message))
}

private suspend fun ApplicationCall.respondNotFound() =
    respond(HttpStatusCode.NotFound, ErrorResponse(ErrorCodes.NOT_FOUND, "Not found"))

private suspend fun ApplicationCall.respondInvalidRequest(message: String) =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, message))

private fun ApplicationCall.idParameter(): UUID? = parameters["id"]?.toUuidOrNull()

private fun String.toUuidOrNull(): UUID? = runCatching { UUID.fromString(this) }.getOrNull()

private fun ApplicationCall.actorId(): UUID = principal<UserPrincipal>()!!.userId

private fun ExtinguisherRequest.toInput() = ExtinguisherInput(
    number = number, registryNumber = registryNumber, serialNumber = serialNumber, brand = brand,
    agent = agent, agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
    pressureBar = pressureBar, tareKg = tareKg, nominalChargeKg = nominalChargeKg, expectedWeightKg = expectedWeightKg,
    manufacturedOn = manufacturedOn, inServiceOn = inServiceOn, lastHydraulicTestOn = lastHydraulicTestOn, lastChargeOn = lastChargeOn,
    building = building, block = block, floor = floor, zone = zone, locationDetail = locationDetail, notes = notes,
)

private fun UserRepository.ref(id: UUID): UserRefDto = UserRefDto(id.toString(), findById(id)?.name.orEmpty())

private fun InstallationDetails.toRef() =
    InstallationRefDto(installation.id.toString(), installation.name, customer.id.toString(), customer.name)

private fun ExtinguisherUseCases.installationRef(id: UUID?): InstallationRefDto? = id?.let(getInstallation::invoke)?.toRef()

private fun Due.toDto() = DueDto(date?.toString(), status)

private fun ExtinguisherListItem.toSummary(useCases: ExtinguisherUseCases): ExtinguisherSummaryResponse = with(extinguisher) {
    val today = useCases.clock.today()
    ExtinguisherSummaryResponse(
        id = id.toString(), number = number, serialNumber = serialNumber, brand = brand,
        agent = agent, agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
        building = building, block = block, floor = floor, zone = zone, locationDetail = locationDetail,
        status = this@toSummary.status,
        nextHydraulicTest = useCases.dueDates.nextHydraulicTest(this, today).toDto(),
        nextCharge = useCases.dueDates.nextCharge(this, today).toDto(),
        transferredTo = useCases.installationRef(transferredTo),
    )
}

private fun ExtinguisherDetails.toResponse(useCases: ExtinguisherUseCases, users: UserRepository): ExtinguisherResponse = with(extinguisher) {
    val today: LocalDate = useCases.clock.today()
    ExtinguisherResponse(
        id = id.toString(),
        installation = installation.toRef(),
        number = number, registryNumber = registryNumber, serialNumber = serialNumber, brand = brand,
        agent = agent, agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
        pressureBar = pressureBar, tareKg = tareKg, nominalChargeKg = nominalChargeKg, expectedWeightKg = expectedWeightKg,
        manufacturedOn = manufacturedOn?.toString(), inServiceOn = inServiceOn?.toString(),
        lastHydraulicTestOn = lastHydraulicTestOn?.toString(), lastChargeOn = lastChargeOn?.toString(),
        building = building, block = block, floor = floor, zone = zone, locationDetail = locationDetail, notes = notes,
        status = status.toApi(),
        replaces = replaces?.let { ExtinguisherRefDto(it.id.toString(), it.number) },
        replacedBy = replacedBy?.let { ExtinguisherRefDto(it.id.toString(), it.number) },
        lastEvent = lastEvent?.toDto(useCases, users, listOfNotNull(replaces, replacedBy)),
        statusEvent = statusEvent?.toDto(useCases, users, listOfNotNull(replaces, replacedBy)),
        nextHydraulicTest = useCases.dueDates.nextHydraulicTest(this, today).toDto(),
        nextCharge = useCases.dueDates.nextCharge(this, today).toDto(),
        createdAt = audit.createdAt.toString(),
        createdBy = users.ref(audit.createdBy),
        updatedAt = audit.updatedAt.toString(),
        updatedBy = users.ref(audit.updatedBy),
    )
}

private fun ExtinguisherEvent.toDto(useCases: ExtinguisherUseCases, users: UserRepository, linked: List<Extinguisher>) = ExtinguisherEventDto(
    type = type,
    reason = reason,
    occurredAt = occurredAt.toString(),
    occurredBy = users.ref(occurredBy),
    toInstallation = useCases.installationRef(toInstallationId),
    relatedExtinguisher = relatedExtinguisherId?.let { relatedId -> linked.firstOrNull { it.id == relatedId }?.let { ExtinguisherRefDto(it.id.toString(), it.number) } },
)
