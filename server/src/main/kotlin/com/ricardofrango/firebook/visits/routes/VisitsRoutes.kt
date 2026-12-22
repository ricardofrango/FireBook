package com.ricardofrango.firebook.visits.routes

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.auth.routes.UserPrincipal
import com.ricardofrango.firebook.auth.routes.withRoles
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.InstallationDetails
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.routes.respondError
import com.ricardofrango.firebook.extinguishers.routes.toInput
import com.ricardofrango.firebook.reports.domain.ReportRepository
import com.ricardofrango.firebook.reports.routes.toDto
import com.ricardofrango.firebook.visits.api.CorrectVisitRecordRequest
import com.ricardofrango.firebook.visits.api.ReportDto
import com.ricardofrango.firebook.visits.api.ExtinguisherElsewhereResponse
import com.ricardofrango.firebook.visits.api.ExtinguisherHistoryItemDto
import com.ricardofrango.firebook.visits.api.ExtinguisherHistoryResponse
import com.ricardofrango.firebook.visits.api.HistoryCorrectionDto
import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryUseCase
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.users.routes.toResponse
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.PlannedExtinguisherDto
import com.ricardofrango.firebook.visits.api.PreviousRecordDto
import com.ricardofrango.firebook.visits.api.RejectionDto
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitBlockerDto
import com.ricardofrango.firebook.visits.api.VisitContactDto
import com.ricardofrango.firebook.visits.api.VisitCorrectionDto
import com.ricardofrango.firebook.visits.api.VisitExtinguisherDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitListResponse
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.api.VisitSignerDto
import com.ricardofrango.firebook.visits.api.VisitSummaryDto
import com.ricardofrango.firebook.visits.api.WorkshopDto
import com.ricardofrango.firebook.visits.domain.AddExtinguisherToVisitUseCase
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.CorrectVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.ListVisitsAwaitingValidationUseCase
import com.ricardofrango.firebook.visits.domain.OfflinePackageUseCase
import com.ricardofrango.firebook.visits.domain.OpenVisitResult
import com.ricardofrango.firebook.visits.domain.OpenVisitUseCase
import com.ricardofrango.firebook.visits.domain.PlannedExtinguisher
import com.ricardofrango.firebook.visits.domain.PrepareVisitUseCase
import com.ricardofrango.firebook.visits.domain.Rejection
import com.ricardofrango.firebook.visits.domain.SaveVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.SubmitVisitUseCase
import com.ricardofrango.firebook.visits.domain.ValidateVisitUseCase
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitDetails
import com.ricardofrango.firebook.visits.domain.VisitPreparation
import com.ricardofrango.firebook.visits.domain.OfflineInstallation
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import com.ricardofrango.firebook.visits.domain.PreviousRecord
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitRepository
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import com.ricardofrango.firebook.visits.domain.Workshop
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitResult
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

/** Every profile can see visits (REQUIREMENTS section 3). */
private val READ_ROLES = Role.entries.toTypedArray()

/** Those who carry out maintenance: technicians, their coordinators, and administrators. */
private val VISIT_ROLES = arrayOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)

/** Those who validate visits (REQUIREMENTS sections 3.1 and 3.2). */
val VALIDATION_ROLES = arrayOf(Role.ADMINISTRATOR, Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE)

class VisitUseCases(
    val prepare: PrepareVisitUseCase,
    val open: OpenVisitUseCase,
    val get: GetVisitUseCase,
    val saveRecord: SaveVisitRecordUseCase,
    val addExtinguisher: AddExtinguisherToVisitUseCase,
    val submit: SubmitVisitUseCase,
    val awaitingValidation: ListVisitsAwaitingValidationUseCase,
    val history: ExtinguisherHistoryUseCase,
    val correct: CorrectVisitRecordUseCase,
    val validate: ValidateVisitUseCase,
    val visits: VisitRepository,
    val reports: ReportRepository,
    val offlinePackage: OfflinePackageUseCase,
)

/**
 * Maintenance visits (MVP-007, REQUIREMENTS sections 6 and 7):
 * - `GET /installations/{id}/visit-preparation`: totals by operation, workshops, contacts, and the visit in progress;
 * - `POST /installations/{id}/visits`: open a visit (`409 visit_in_progress` if there is one);
 * - `GET /installations/{id}/visit`: the visit in progress, or 404;
 * - `GET /visits/{id}`: a visit with its extinguishers, blockers, and the rejection reasons;
 * - `PUT /visits/{id}/extinguishers/{extinguisherId}`: save what was recorded for one extinguisher;
 * - `POST /visits/{id}/extinguishers`: register an extinguisher on site (`409 extinguisher_in_other_installation`
 *   when its serial number is registered elsewhere), and `POST /visits/{id}/extinguishers/{extinguisherId}/move` to
 *   bring that one here;
 * - `POST /visits/{id}/submit`: conclude with the signatures.
 * Offline visits (the Android app's outbox may send a write again when it did not hear the answer):
 * - opening with the device's `visitId` again returns that visit (`201`); its `visitDate` is kept unless after today;
 * - a save with `If-Match: <version>` equal to the stored record changes nothing (`200`); over another version it is
 *   refused with `409 visit_changed`;
 * - `POST /visits/{id}/extinguishers?extinguisherId=<uuid>` registers it with the device's ID, once;
 * - submitting again with the same signatures returns the visit (`200`).
 * Validation, for coordinators and administrators:
 * - `GET /visits?status=submitted`: the visits awaiting validation, oldest submission first;
 * - `PUT /visits/{id}/extinguishers/{extinguisherId}/correction`: correct one extinguisher's record, with a reason;
 * - `POST /visits/{id}/validate`: validate the visit; the registry follows it.
 * Changes return the whole visit.
 */
fun Route.visitsRoutes(useCases: VisitUseCases, users: UserRepository) {
    authenticate {
        withRoles(*READ_ROLES) {
            get("/installations/{id}/visit-preparation") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val preparation = withContext(Dispatchers.IO) { useCases.prepare(id) } ?: return@get call.respondNotFound()
                call.respond(preparation.toResponse())
            }
            get("/installations/{id}/visit") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val visit = withContext(Dispatchers.IO) { useCases.visits.findInProgress(id) } ?: return@get call.respondNotFound()
                call.respondVisit(visit.id, useCases, users, HttpStatusCode.OK)
            }
            get("/visits/{id}") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                call.respondVisit(id, useCases, users, HttpStatusCode.OK)
            }
            get("/extinguishers/{id}/history") {
                val id = call.idParameter() ?: return@get call.respondNotFound()
                val entries = withContext(Dispatchers.IO) { useCases.history(id) }
                val items = withContext(Dispatchers.IO) {
                    entries.map { e ->
                        ExtinguisherHistoryItemDto(
                            visitId = e.visit.id.toString(),
                            visitDate = e.visit.visitDate.toString(),
                            installation = e.installation.toDto(),
                            technician = UserRefDto(e.visit.technicianId.toString(), users.findById(e.visit.technicianId)?.name.orEmpty()),
                            status = e.row.record.status,
                            record = e.row.record.toDto(),
                            corrections = e.corrections.map {
                                HistoryCorrectionDto(it.reason, it.correctedAt.toString(), UserRefDto(it.correctedBy.toString(), users.findById(it.correctedBy)?.name.orEmpty()))
                            },
                            reportNumber = useCases.reports.findByVisit(e.visit.id)?.number?.display,
                        )
                    }
                }
                call.respond(ExtinguisherHistoryResponse(items))
            }
        }

        withRoles(*VALIDATION_ROLES) {
            get("/visits") {
                if (call.request.queryParameters["status"] != "submitted") {
                    return@get call.respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, "Only status=submitted is supported"))
                }
                val items = withContext(Dispatchers.IO) { useCases.awaitingValidation().map { it.toSummary(users) } }
                call.respond(VisitListResponse(items))
            }
            put("/visits/{id}/extinguishers/{extinguisherId}/correction") {
                val id = call.idParameter() ?: return@put call.respondNotFound()
                val extinguisherId = call.parameters["extinguisherId"]?.toUuidOrNull() ?: return@put call.respondNotFound()
                val request = call.receive<CorrectVisitRecordRequest>()
                val record = request.record.toDomain() ?: return@put call.respondVisitError(VisitError.INVALID_RECORD)
                val result = withContext(Dispatchers.IO) { useCases.correct(call.actorId(), id, extinguisherId, record, request.reason) }
                call.respondChange(result, id, useCases, users)
            }
            post("/visits/{id}/validate") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val result = withContext(Dispatchers.IO) { useCases.validate(call.actorId(), id) }
                call.respondChange(result, id, useCases, users)
            }
        }

        withRoles(*VISIT_ROLES) {
            get("/technician/offline-package") {
                val offline = withContext(Dispatchers.IO) { useCases.offlinePackage(call.actorId()) }
                val response = withContext(Dispatchers.IO) {
                    OfflinePackageResponse(
                        downloadedAt = offline.downloadedAt.toString(),
                        installations = offline.installations.map { it.toDto(users) },
                        workshops = offline.workshops.map { it.toDto() },
                        rejectionReasons = offline.rejectionReasons.map { RejectionReasonDto(it.code, it.name, it.component, it.blocking) },
                        signers = offline.signers.toResponse(),
                    )
                }
                call.respond(response)
            }
            post("/installations/{id}/visits") {
                val installationId = call.idParameter() ?: return@post call.respondNotFound()
                val request = call.receive<OpenVisitRequest>()
                val workshopId = request.workshopId.toUuidOrNull() ?: return@post call.respondVisitError(VisitError.INVALID_RECORD, invalidWorkshop = true)
                val visitId = request.visitId?.let { it.toUuidOrNull() ?: return@post call.respondInvalidRequest("visitId is not a UUID") }
                val visitDate = request.visitDate?.let { it.toLocalDateOrNull() ?: return@post call.respondInvalidRequest("visitDate is not an ISO date") }
                val result = withContext(Dispatchers.IO) {
                    useCases.open(
                        call.actorId(), installationId, workshopId, request.contactsConfirmed,
                        request.charges.mapNotNull { it.toUuidOrNull() }.toSet(), request.hydraulicTests.mapNotNull { it.toUuidOrNull() }.toSet(),
                        visitId, visitDate,
                    )
                }
                when (result) {
                    is OpenVisitResult.Opened -> call.respondVisit(result.visit.id, useCases, users, HttpStatusCode.Created)
                    is OpenVisitResult.AlreadyInProgress ->
                        call.respond(HttpStatusCode.Conflict, ErrorResponse(ErrorCodes.VISIT_IN_PROGRESS, "This installation already has a visit in progress"))
                    OpenVisitResult.InvalidWorkshop -> call.respondVisitError(VisitError.INVALID_RECORD, invalidWorkshop = true)
                    is OpenVisitResult.InvalidRequest -> call.respondInvalidRequest(result.message)
                    OpenVisitResult.NotFound -> call.respondNotFound()
                }
            }
            put("/visits/{id}/extinguishers/{extinguisherId}") {
                val id = call.idParameter() ?: return@put call.respondNotFound()
                val extinguisherId = call.parameters["extinguisherId"]?.toUuidOrNull() ?: return@put call.respondNotFound()
                // `If-Match: 3` or `If-Match: "3"`; `*` (or none) saves over any version
                val ifMatch = call.request.headers[HttpHeaders.IfMatch]?.trim()?.removeSurrounding("\"")?.takeIf { it != "*" }
                val expectedVersion = ifMatch?.let { it.toIntOrNull() ?: return@put call.respondInvalidRequest("If-Match is not a version") }
                val record = call.receive<VisitRecordDto>().toDomain() ?: return@put call.respondVisitError(VisitError.INVALID_RECORD)
                val result = withContext(Dispatchers.IO) { useCases.saveRecord(call.actorId(), id, extinguisherId, record, expectedVersion) }
                call.respondChange(result, id, useCases, users)
            }
            post("/visits/{id}/extinguishers") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val extinguisherId = call.request.queryParameters["extinguisherId"]?.let {
                    it.toUuidOrNull() ?: return@post call.respondInvalidRequest("extinguisherId is not a UUID")
                }
                val request = call.receive<ExtinguisherRequest>()
                val result = withContext(Dispatchers.IO) { useCases.addExtinguisher(call.actorId(), id, request.toInput(), extinguisherId) }
                call.respondAdded(result, id, useCases, users)
            }
            post("/visits/{id}/extinguishers/{extinguisherId}/move") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val extinguisherId = call.parameters["extinguisherId"]?.toUuidOrNull() ?: return@post call.respondNotFound()
                val result = withContext(Dispatchers.IO) { useCases.addExtinguisher.move(call.actorId(), id, extinguisherId) }
                call.respondAdded(result, id, useCases, users)
            }
            post("/visits/{id}/submit") {
                val id = call.idParameter() ?: return@post call.respondNotFound()
                val request = call.receive<SubmitVisitRequest>()
                val s = request.signatures
                // An id that is not one cannot name a signer
                val technicianInChargeId = request.technicianInChargeId?.let { it.toUuidOrNull() ?: return@post call.respondVisitError(VisitError.INVALID_SIGNER) }
                val coordinatorId = request.coordinatorId?.let { it.toUuidOrNull() ?: return@post call.respondVisitError(VisitError.INVALID_SIGNER) }
                val submission = VisitSubmission(
                    technicianSignature = s.technician, customerSignature = s.customer, customerName = s.customerName,
                    coordinatorSignature = s.coordinator, coordinatorName = s.coordinatorName,
                    technicianInChargeId = technicianInChargeId, coordinatorId = coordinatorId,
                )
                val result = withContext(Dispatchers.IO) { useCases.submit(call.actorId(), id, submission) }
                call.respondChange(result, id, useCases, users)
            }
        }
    }
}

private suspend fun ApplicationCall.respondVisit(id: UUID, useCases: VisitUseCases, users: UserRepository, status: HttpStatusCode) {
    val details = withContext(Dispatchers.IO) { useCases.get(id) } ?: return respondNotFound()
    val response = withContext(Dispatchers.IO) { details.toResponse(users, useCases.reports.findByVisit(id)?.toDto(users)) }
    respond(status, response)
}

private fun VisitPreparation.toResponse() = VisitPreparationResponse(
    installation = installation.toDto(),
    extinguisherCount = extinguishers.size,
    annualMaintenance = extinguishers.map { PlannedExtinguisherDto(it.id.toString(), it.number) },
    charges = charges.map { it.toDto() },
    hydraulicTests = hydraulicTests.map { it.toDto() },
    newForecast = newForecast.map { it.toDto() },
    workshops = workshops.map { it.toDto() },
    contacts = installation.contacts(),
    visitInProgressId = visitInProgress?.id?.toString(),
)

/** The visit with everything its screens show. Resolves user names, so it reads the database. */
private fun VisitDetails.toResponse(users: UserRepository, report: ReportDto? = null): VisitResponse {
    fun userRef(userId: UUID) = UserRefDto(userId.toString(), users.findById(userId)?.name.orEmpty())
    // As the user is now: the report freezes its own copy when the visit is validated
    fun signer(userId: UUID) = users.findById(userId)?.let { VisitSignerDto(it.id.toString(), it.name, it.signature) }
    val numbers = extinguishers.associate { (_, e) -> e.id to e.number }
    return VisitResponse(
        id = visit.id.toString(),
        installation = installation.toDto(),
        status = visit.status,
        workshop = workshop.toDto(),
        technician = userRef(visit.technicianId),
        openedAt = visit.openedAt.toString(),
        visitDate = visit.visitDate.toString(),
        submittedAt = visit.submittedAt?.toString(),
        submittedBy = visit.submittedBy?.let(::userRef),
        validatedAt = visit.validatedAt?.toString(),
        validatedBy = visit.validatedBy?.let(::userRef),
        signatures = visit.signatures?.let { VisitSignaturesDto(it.technician, it.coordinator, it.coordinatorName, it.customer, it.customerName) },
        technicianInChargeId = visit.technicianInChargeId?.toString(),
        coordinatorId = visit.coordinatorId?.toString(),
        technicianInCharge = visit.technicianInChargeId?.let(::signer),
        coordinator = visit.coordinatorId?.let(::signer),
        extinguishers = extinguishers.map { (row, e) -> e.toVisitDto(row, previous[e.id]) },
        blockers = blockers.map { (extinguisherId, kind, count) -> VisitBlockerDto(extinguisherId.toString(), kind, count) },
        rejectionReasons = rejectionReasons.map { RejectionReasonDto(it.code, it.name, it.component, it.blocking) },
        corrections = corrections.map {
            VisitCorrectionDto(it.extinguisherId.toString(), numbers[it.extinguisherId].orEmpty(), it.reason, it.correctedAt.toString(), userRef(it.correctedBy))
        },
        report = report,
    )
}

/** An extinguisher in a visit: as recorded in [row], or, with none, as planned (nothing recorded yet). */
private fun Extinguisher.toVisitDto(row: VisitExtinguisher?, previous: PreviousRecord?) = VisitExtinguisherDto(
    id = id.toString(), number = number, serialNumber = serialNumber, brand = brand, agent = agent,
    agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
    building = building, block = block, floor = floor, zone = zone, locationDetail = locationDetail,
    registryLastHydraulicTestOn = lastHydraulicTestOn?.toString(), registryLastChargeOn = lastChargeOn?.toString(),
    addedOnSite = row?.addedOnSite ?: false,
    plannedOperations = row?.plannedOperations.orEmpty(),
    status = row?.record?.status ?: VisitExtinguisherStatus.PLANNED,
    record = row?.record?.toDto() ?: VisitRecordDto(),
    previous = previous?.let { PreviousRecordDto(it.visitDate.toString(), it.record.result, it.record.pressureBar, it.record.finalWeightKg, it.record.powderBatch) },
    updatedAt = row?.updatedAt?.toString(),
    version = row?.version ?: 0,
)

/** An installation of the offline package; its visit in progress is the one `GET /visits/{id}` would return. */
private fun OfflineInstallation.toDto(users: UserRepository) = OfflineInstallationDto(
    preparation = preparation.toResponse(),
    extinguishers = preparation.extinguishers.map { it.toVisitDto(row = null, previous = previous[it.id]) },
    visitInProgress = visitInProgress?.toResponse(users),
)

private suspend fun ApplicationCall.respondChange(result: VisitChangeResult, id: UUID, useCases: VisitUseCases, users: UserRepository) = when (result) {
    VisitChangeResult.Changed -> respondVisit(id, useCases, users, HttpStatusCode.OK)
    is VisitChangeResult.Invalid -> respondVisitError(result.error)
    VisitChangeResult.NotFound -> respondNotFound()
}

private suspend fun ApplicationCall.respondAdded(result: AddToVisitResult, id: UUID, useCases: VisitUseCases, users: UserRepository) = when (result) {
    AddToVisitResult.Added -> respondVisit(id, useCases, users, HttpStatusCode.OK)
    is AddToVisitResult.Invalid -> respondError(result.error)
    is AddToVisitResult.InOtherInstallation -> respond(HttpStatusCode.Conflict, result.extinguisher.elsewhere(result.installation))
    is AddToVisitResult.VisitInvalid -> respondVisitError(result.error)
    AddToVisitResult.IdInUse -> respondInvalidRequest("This extinguisher ID belongs to another installation")
    AddToVisitResult.NotFound -> respondNotFound()
}

private suspend fun ApplicationCall.respondVisitError(error: VisitError, invalidWorkshop: Boolean = false) {
    if (invalidWorkshop) return respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_WORKSHOP, "Choose one of the workshops"))
    val (status, code, message) = when (error) {
        VisitError.NOT_IN_PROGRESS -> Triple(HttpStatusCode.Conflict, ErrorCodes.VISIT_NOT_IN_PROGRESS, "The visit was already submitted")
        VisitError.INVALID_RECORD -> Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_VISIT_RECORD, "What was recorded is not consistent")
        VisitError.INVALID_REPLACEMENT -> Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REPLACEMENT, "Choose another active extinguisher of this visit")
        VisitError.INCOMPLETE -> Triple(HttpStatusCode.Conflict, ErrorCodes.VISIT_INCOMPLETE, "Some extinguishers are still to verify")
        VisitError.MISSING_SIGNATURE -> Triple(HttpStatusCode.BadRequest, ErrorCodes.MISSING_SIGNATURE, "The technician's and the customer's signatures are required")
        VisitError.SIGNATURE_TOO_LONG -> Triple(HttpStatusCode.BadRequest, ErrorCodes.SIGNATURE_TOO_LONG, "A signature is too long")
        VisitError.INVALID_SIGNER -> Triple(HttpStatusCode.BadRequest, ErrorCodes.INVALID_SIGNER, "Choose a technician in charge and a coordinator who can sign")
        VisitError.NOT_SUBMITTED -> Triple(HttpStatusCode.Conflict, ErrorCodes.VISIT_NOT_SUBMITTED, "The visit is not awaiting validation")
        VisitError.MISSING_REASON -> Triple(HttpStatusCode.BadRequest, ErrorCodes.MISSING_REASON, "A correction needs its reason")
        VisitError.CHANGED -> Triple(HttpStatusCode.Conflict, ErrorCodes.VISIT_CHANGED, "The record changed since this version")
    }
    respond(status, ErrorResponse(code, message))
}

private fun VisitDetails.toSummary(users: UserRepository): VisitSummaryDto {
    val records = extinguishers.map { it.first.record }
    return VisitSummaryDto(
        id = visit.id.toString(),
        installation = installation.toDto(),
        technician = UserRefDto(visit.technicianId.toString(), users.findById(visit.technicianId)?.name.orEmpty()),
        visitDate = visit.visitDate.toString(),
        submittedAt = visit.submittedAt.toString(),
        extinguisherCount = records.size,
        approved = records.count { it.result == VisitResult.APPROVED },
        rejected = records.count { it.result == VisitResult.REJECTED },
        notVerified = records.count { it.outcome != null },
        corrections = corrections.size,
    )
}

private fun InstallationDetails.toDto() =
    VisitInstallationDto(installation.id.toString(), installation.name, customer.id.toString(), customer.name, customer.number)

/** The installation's site contact first, then the customer's. */
private fun InstallationDetails.contacts(): List<VisitContactDto> = buildList {
    installation.siteContactName?.let { add(VisitContactDto(it, null, installation.siteContactPhone)) }
    customer.mainContact.name?.let { add(VisitContactDto(it, null, customer.mainContact.phone)) }
    customer.additionalContacts.forEach { add(VisitContactDto(it.name, it.role, it.phone)) }
}.distinctBy { it.name to it.phone }

private fun Workshop.toDto() = WorkshopDto(id.toString(), kind, name, address, licensePlate)

private fun PlannedExtinguisher.toDto() = PlannedExtinguisherDto(extinguisher.id.toString(), extinguisher.number, lastOn?.toString())

private fun Extinguisher.elsewhere(installation: InstallationDetails) = ExtinguisherElsewhereResponse(
    code = ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION, extinguisherId = id.toString(), number = number, agent = agent,
    capacity = capacity, capacityUnit = capacityUnit, installationName = installation.installation.name,
    customerName = installation.customer.name, city = installation.installation.address.city,
)

private fun VisitRecord.toDto() = VisitRecordDto(
    pressureBar = pressureBar, finalWeightKg = finalWeightKg, powderBatch = powderBatch,
    lastHydraulicTestOn = lastHydraulicTestOn?.toString(), lastChargeOn = lastChargeOn?.toString(),
    checks = checks, conditions = conditions, conditionsNote = conditionsNote, operations = operations,
    replacedParts = replacedParts, observations = observations, result = result,
    rejections = rejections.map { RejectionDto(it.reasonCode, it.component, it.description, it.action) },
    operationalOnSite = operationalOnSite, outcome = outcome, replacedById = replacedById?.toString(),
)

/** Null when a date or an ID is malformed, or a measure is negative. */
private fun VisitRecordDto.toDomain(): VisitRecord? {
    fun date(text: String?): LocalDate? = text?.let { LocalDate.parse(it) }
    if (listOfNotNull(pressureBar, finalWeightKg).any { it < 0 }) return null
    return try {
        VisitRecord(
            pressureBar = pressureBar, finalWeightKg = finalWeightKg, powderBatch = powderBatch,
            lastHydraulicTestOn = date(lastHydraulicTestOn), lastChargeOn = date(lastChargeOn),
            checks = checks, conditions = conditions, conditionsNote = conditionsNote, operations = operations,
            replacedParts = replacedParts, observations = observations, result = result,
            rejections = rejections.map { Rejection(it.reasonCode, it.component, it.description, it.action) },
            operationalOnSite = operationalOnSite, outcome = outcome,
            replacedById = replacedById?.let { it.toUuidOrNull() ?: return null },
        )
    } catch (e: DateTimeParseException) {
        null
    }
}

private suspend fun ApplicationCall.respondInvalidRequest(message: String) =
    respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, message))

private fun String.toLocalDateOrNull(): LocalDate? = try {
    LocalDate.parse(this)
} catch (e: DateTimeParseException) {
    null
}

private suspend fun ApplicationCall.respondNotFound() = respond(HttpStatusCode.NotFound, ErrorResponse(ErrorCodes.NOT_FOUND, "Not found"))

private fun ApplicationCall.idParameter(): UUID? = parameters["id"]?.toUuidOrNull()

private fun String.toUuidOrNull(): UUID? = runCatching { UUID.fromString(this) }.getOrNull()

private fun ApplicationCall.actorId(): UUID = principal<UserPrincipal>()!!.userId
