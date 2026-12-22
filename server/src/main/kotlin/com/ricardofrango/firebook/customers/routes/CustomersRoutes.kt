package com.ricardofrango.firebook.customers.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.legacyRole
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.routes.UserPrincipal
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.ContactDto
import com.ricardofrango.firebook.customers.api.CustomerPageResponse
import com.ricardofrango.firebook.customers.api.CustomerRefDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.CustomerSummaryResponse
import com.ricardofrango.firebook.customers.api.InstallationOptionResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.customers.api.InstallationSummaryResponse
import com.ricardofrango.firebook.customers.api.MainContactDto
import com.ricardofrango.firebook.customers.api.TechnicianResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.TECHNICIAN_ROLES
import com.ricardofrango.firebook.customers.domain.CreateCustomerUseCase
import com.ricardofrango.firebook.customers.domain.CreateInstallationUseCase
import com.ricardofrango.firebook.customers.domain.CustomerContact
import com.ricardofrango.firebook.customers.domain.CustomerDetails
import com.ricardofrango.firebook.customers.domain.CustomerInput
import com.ricardofrango.firebook.customers.domain.GetCustomerUseCase
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.InputError
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationDetails
import com.ricardofrango.firebook.customers.domain.InstallationInput
import com.ricardofrango.firebook.customers.domain.ListTechniciansUseCase
import com.ricardofrango.firebook.customers.domain.MainContact
import com.ricardofrango.firebook.customers.domain.SaveCustomerResult
import com.ricardofrango.firebook.customers.domain.SaveInstallationResult
import com.ricardofrango.firebook.customers.domain.SearchCustomersUseCase
import com.ricardofrango.firebook.customers.domain.SearchInstallationsUseCase
import com.ricardofrango.firebook.customers.domain.UpdateCustomerUseCase
import com.ricardofrango.firebook.customers.domain.UpdateInstallationUseCase
import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.planning.api.NextMaintenanceDto
import com.ricardofrango.firebook.planning.domain.MaintenanceSchedule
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

/** Every profile can see customers and installations (REQUIREMENTS section 3). */
private val READ_ROLES = Role.entries.toTypedArray()

/** Administrators, coordinator technicians, and administrative staff manage them (sections 3.1, 3.2, 3.4). */
private val WRITE_ROLES = arrayOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.ADMINISTRATIVE)

class CustomerUseCases(
    val search: SearchCustomersUseCase,
    val get: GetCustomerUseCase,
    val create: CreateCustomerUseCase,
    val update: UpdateCustomerUseCase,
    val getInstallation: GetInstallationUseCase,
    val createInstallation: CreateInstallationUseCase,
    val updateInstallation: UpdateInstallationUseCase,
    val listTechnicians: ListTechniciansUseCase,
    val searchInstallations: SearchInstallationsUseCase,
    /** For the next maintenance shown with an installation. */
    val schedule: MaintenanceSchedule,
    val clock: Clock,
)

/**
 * Customers and installations (REQUIREMENTS sections 4.2 and 4.3):
 * - `GET /customers?query=&status=&limit=&offset=`: a page of customers in name order;
 * - `GET /customers/{id}`: a customer with its contacts and installations;
 * - `POST /customers`, `PUT /customers/{id}`: create and edit;
 * - `POST /customers/{id}/installations`: add an installation;
 * - `GET /installations/{id}`, `PUT /installations/{id}`: see and edit an installation;
 * - `GET /installations?query=`: active installations by name or customer, to choose a transfer destination;
 * - `GET /technicians`: the choices for an installation's usual technician.
 */
fun Route.customersRoutes(useCases: CustomerUseCases, users: UserRepository) {
    authenticate {
        withRoles(*READ_ROLES) {
            get("/customers") {
                val status = call.request.queryParameters["status"]?.let { value ->
                    CustomerStatus.entries.firstOrNull { it.id == value } ?: return@get call.respondInvalidRequest("Unknown status")
                }
                val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: SearchCustomersUseCase.DEFAULT_PAGE_SIZE
                val offset = call.request.queryParameters["offset"]?.toIntOrNull() ?: 0
                val page = withContext(Dispatchers.IO) { useCases.search(call.request.queryParameters["query"], status, limit, offset) }
                call.respond(
                    CustomerPageResponse(
                        items = page.items.map {
                            CustomerSummaryResponse(it.id.toString(), it.number, it.name, it.taxNumber, it.city, it.status, it.installationCount)
                        },
                        total = page.total,
                    ),
                )
            }
            get("/customers/{id}") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val details = withContext(Dispatchers.IO) { useCases.get(id)?.toResponse(users) } ?: return@get call.respondNotFound()
                call.respond(details)
            }
            get("/installations") {
                val query = call.request.queryParameters["query"]
                val found = withContext(Dispatchers.IO) { useCases.searchInstallations(query) }
                call.respond(
                    found.map { (installation, customer) ->
                        InstallationOptionResponse(
                            installation.id.toString(), installation.name, customer.id.toString(), customer.name, installation.address.toDto(),
                        )
                    },
                )
            }
            get("/installations/{id}") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val details = withContext(Dispatchers.IO) { useCases.getInstallation(id)?.toResponse(users, useCases) }
                    ?: return@get call.respondNotFound()
                call.respond(details)
            }
            get("/technicians") {
                val technicians = withContext(Dispatchers.IO) { useCases.listTechnicians() }
                call.respond(technicians.map { it.toTechnicianResponse() })
            }
        }

        withRoles(*WRITE_ROLES) {
            post("/customers") {
                val request = call.receive<CustomerRequest>()
                val result = withContext(Dispatchers.IO) { useCases.create(call.actorId(), request.toInput()) }
                call.respondCustomer(result, useCases, users, HttpStatusCode.Created)
            }
            put("/customers/{id}") {
                val id = call.idParameter() ?: return@put call.respondNotFound()
                val request = call.receive<CustomerRequest>()
                val result = withContext(Dispatchers.IO) { useCases.update(call.actorId(), id, request.toInput()) }
                call.respondCustomer(result, useCases, users, HttpStatusCode.OK)
            }
            post("/customers/{id}/installations") {
                val customerId = call.idParameter() ?: return@post call.respondNotFound()
                val request = call.receive<InstallationRequest>()
                val input = try { request.toInput() } catch (e: RequestError) { return@post call.respondError(e.error) }
                val result = withContext(Dispatchers.IO) { useCases.createInstallation(call.actorId(), customerId, input) }
                call.respondInstallation(result, useCases, users, HttpStatusCode.Created)
            }
            put("/installations/{id}") {
                val id = call.idParameter() ?: return@put call.respondNotFound()
                val request = call.receive<InstallationRequest>()
                val input = try { request.toInput() } catch (e: RequestError) { return@put call.respondError(e.error) }
                val result = withContext(Dispatchers.IO) { useCases.updateInstallation(call.actorId(), id, input) }
                call.respondInstallation(result, useCases, users, HttpStatusCode.OK)
            }
        }
    }
}

private suspend fun ApplicationCall.respondCustomer(
    result: SaveCustomerResult,
    useCases: CustomerUseCases,
    users: UserRepository,
    successStatus: HttpStatusCode,
) {
    when (result) {
        is SaveCustomerResult.Saved -> {
            val details = withContext(Dispatchers.IO) { useCases.get(result.customer.id)?.toResponse(users) }
            if (details == null) respondNotFound() else respond(successStatus, details)
        }
        is SaveCustomerResult.Invalid -> respondError(result.error)
        SaveCustomerResult.NumberInUse -> respond(
            HttpStatusCode.Conflict,
            ErrorResponse(ErrorCodes.CUSTOMER_NUMBER_IN_USE, "A customer with this number already exists"),
        )
        SaveCustomerResult.NotFound -> respondNotFound()
    }
}

private suspend fun ApplicationCall.respondInstallation(
    result: SaveInstallationResult,
    useCases: CustomerUseCases,
    users: UserRepository,
    successStatus: HttpStatusCode,
) {
    when (result) {
        is SaveInstallationResult.Saved -> {
            val details = withContext(Dispatchers.IO) { useCases.getInstallation(result.installation.id)?.toResponse(users, useCases) }
            if (details == null) respondNotFound() else respond(successStatus, details)
        }
        is SaveInstallationResult.Invalid -> respondError(result.error)
        SaveInstallationResult.NotFound -> respondNotFound()
    }
}

private suspend fun ApplicationCall.respondError(error: InputError) {
    val (code, message) = when (error) {
        InputError.INVALID_NUMBER -> ErrorCodes.INVALID_CUSTOMER_NUMBER to "Enter the customer number"
        InputError.INVALID_NAME -> ErrorCodes.INVALID_NAME to "Enter the name"
        InputError.INVALID_TAX_NUMBER -> ErrorCodes.INVALID_TAX_NUMBER to "Enter a valid Portuguese tax number (NIF)"
        InputError.INVALID_POSTAL_CODE -> ErrorCodes.INVALID_POSTAL_CODE to "Enter the postal code as 0000-000"
        InputError.INVALID_EMAIL -> ErrorCodes.INVALID_EMAIL to "Enter a valid email"
        InputError.INVALID_CONTACT -> ErrorCodes.INVALID_CONTACT to "Every additional contact needs a name"
        InputError.INVALID_COORDINATES -> ErrorCodes.INVALID_COORDINATES to "Enter both coordinates, in decimal degrees"
        InputError.INVALID_MONTH -> ErrorCodes.INVALID_MONTH to "The planned month must be 1 to 12"
        InputError.INVALID_TECHNICIAN -> ErrorCodes.INVALID_TECHNICIAN to "Choose an active technician"
        InputError.TEXT_TOO_LONG -> ErrorCodes.TEXT_TOO_LONG to "A field is too long"
        InputError.INVALID_DATE -> ErrorCodes.INVALID_DATE to "The last maintenance must be a date, not in the future"
    }
    respond(HttpStatusCode.BadRequest, ErrorResponse(code, message))
}

private suspend fun ApplicationCall.respondNotFound() =
    respond(HttpStatusCode.NotFound, ErrorResponse(ErrorCodes.NOT_FOUND, "Not found"))

private suspend fun ApplicationCall.respondInvalidRequest(message: String) =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, message))

private fun ApplicationCall.idParameter(): UUID? = parameters["id"]?.let { runCatching { UUID.fromString(it) }.getOrNull() }

private fun ApplicationCall.actorId(): UUID = principal<UserPrincipal>()!!.userId

private fun CustomerRequest.toInput() = CustomerInput(
    number = number,
    name = name,
    taxNumber = taxNumber,
    billingAddress = billingAddress.toDomain(),
    mainContact = MainContact(mainContact.name, mainContact.phone, mainContact.email),
    additionalContacts = additionalContacts.map { CustomerContact(it.name, it.role, it.phone, it.email) },
    status = status,
    adminNotes = adminNotes,
    reportEmailConsent = reportEmailConsent,
    dataProcessingConsent = dataProcessingConsent,
)

/** A request value that cannot even be read, such as a technician ID that is not a UUID. */
private class RequestError(val error: InputError) : Exception(error.name)

/** @throws RequestError when the technician ID is not a UUID or the last maintenance is not a date. */
private fun InstallationRequest.toInput(): InstallationInput {
    val technicianId = usualTechnicianId?.takeIf { it.isNotBlank() }?.let {
        runCatching { UUID.fromString(it) }.getOrElse { throw RequestError(InputError.INVALID_TECHNICIAN) }
    }
    val lastMaintenance = lastMaintenanceOn?.takeIf { it.isNotBlank() }?.let {
        runCatching { LocalDate.parse(it) }.getOrElse { throw RequestError(InputError.INVALID_DATE) }
    }
    return InstallationInput(
        name = name,
        address = address.toDomain(),
        building = building,
        block = block,
        floor = floor,
        zone = zone,
        latitude = latitude,
        longitude = longitude,
        accessInstructions = accessInstructions,
        siteContactName = siteContactName,
        siteContactPhone = siteContactPhone,
        periodicity = periodicity,
        plannedMonth = plannedMonth,
        usualTechnicianId = technicianId,
        status = status,
        technicalNotes = technicalNotes,
        lastMaintenanceOn = lastMaintenance,
    )
}

private fun AddressDto.toDomain() = Address(street, postalCode, city, municipality, district)

private fun Address.toDto() = AddressDto(street, postalCode, city, municipality, district)

/** A user reference with the user's name. Users are never deleted, so the lookup always finds them. */
private fun UserRepository.ref(id: UUID): UserRefDto = UserRefDto(id.toString(), findById(id)?.name.orEmpty())

private fun CustomerDetails.toResponse(users: UserRepository): CustomerResponse = with(customer) {
    CustomerResponse(
        id = id.toString(),
        number = number,
        name = name,
        taxNumber = taxNumber,
        billingAddress = billingAddress.toDto(),
        mainContact = MainContactDto(mainContact.name, mainContact.phone, mainContact.email),
        additionalContacts = additionalContacts.map { ContactDto(it.name, it.role, it.phone, it.email) },
        status = status,
        adminNotes = adminNotes,
        reportEmailConsent = reportEmailConsent,
        dataProcessingConsent = dataProcessingConsent,
        createdAt = audit.createdAt.toString(),
        createdBy = users.ref(audit.createdBy),
        updatedAt = audit.updatedAt.toString(),
        updatedBy = users.ref(audit.updatedBy),
        installations = installations.map { it.toSummary() },
    )
}

private fun Installation.toSummary() =
    InstallationSummaryResponse(id.toString(), name, address.toDto(), periodicity, plannedMonth, status, building, block, floor, zone)

private fun InstallationDetails.toResponse(users: UserRepository, useCases: CustomerUseCases): InstallationResponse = with(installation) {
    val next = useCases.schedule.next(this, useCases.clock.today())
    InstallationResponse(
        id = id.toString(),
        customer = CustomerRefDto(customer.id.toString(), customer.number, customer.name, customer.status),
        name = name,
        address = address.toDto(),
        building = building,
        block = block,
        floor = floor,
        zone = zone,
        latitude = latitude,
        longitude = longitude,
        accessInstructions = accessInstructions,
        siteContactName = siteContactName,
        siteContactPhone = siteContactPhone,
        periodicity = periodicity,
        plannedMonth = plannedMonth,
        usualTechnician = usualTechnicianId?.let(users::ref),
        status = status,
        technicalNotes = technicalNotes,
        createdAt = audit.createdAt.toString(),
        createdBy = users.ref(audit.createdBy),
        updatedAt = audit.updatedAt.toString(),
        updatedBy = users.ref(audit.updatedBy),
        lastMaintenanceOn = lastMaintenanceOn?.toString(),
        nextMaintenance = NextMaintenanceDto(next.month?.toString(), next.status),
    )
}

/** Among the user's technician profiles, `role` is the one older apps know ([legacyRole]). */
private fun User.toTechnicianResponse() =
    TechnicianResponse(id.toString(), name, legacyRole(roles intersect TECHNICIAN_ROLES), roles)
