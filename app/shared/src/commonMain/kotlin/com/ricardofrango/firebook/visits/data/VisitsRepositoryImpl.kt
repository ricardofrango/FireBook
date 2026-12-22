package com.ricardofrango.firebook.visits.data

import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.network.bodyOrNull
import com.ricardofrango.firebook.network.sendOrNull
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.visits.api.CorrectVisitRecordRequest
import com.ricardofrango.firebook.visits.api.ExtinguisherElsewhereResponse
import com.ricardofrango.firebook.visits.api.ExtinguisherHistoryItemDto
import com.ricardofrango.firebook.visits.api.ExtinguisherHistoryResponse
import com.ricardofrango.firebook.visits.api.InstallationReportsResponse
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.PlannedExtinguisherDto
import com.ricardofrango.firebook.visits.api.RejectionDto
import com.ricardofrango.firebook.visits.api.ReportDto
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitListResponse
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.api.WorkshopDto
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.ExtinguisherElsewhere
import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryItem
import com.ricardofrango.firebook.visits.domain.HistoryCorrection
import com.ricardofrango.firebook.visits.domain.NewVisitExtinguisher
import com.ricardofrango.firebook.visits.domain.PlannedExtinguisher
import com.ricardofrango.firebook.visits.domain.PreviousRecord
import com.ricardofrango.firebook.visits.domain.Rejection
import com.ricardofrango.firebook.visits.domain.Report
import com.ricardofrango.firebook.visits.domain.RejectionReason
import com.ricardofrango.firebook.visits.domain.Signer
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitBlocker
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitContact
import com.ricardofrango.firebook.visits.domain.VisitCorrection
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitInstallation
import com.ricardofrango.firebook.visits.domain.VisitPreparation
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import com.ricardofrango.firebook.visits.domain.VisitSigner
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import com.ricardofrango.firebook.visits.domain.VisitSummary
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import com.ricardofrango.firebook.visits.domain.Workshop
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.time.Instant

/** [VisitsRepository] backed by the server's visit endpoints. */
class VisitsRepositoryImpl(private val client: HttpClient) : VisitsRepository {

    override suspend fun preparation(installationId: String): LoadResult<VisitPreparation> =
        load<VisitPreparationResponse, VisitPreparation>({ client.get("installations/$installationId/visit-preparation") }) { it.toDomain() }

    override suspend fun open(installationId: String, workshopId: String, contactsConfirmed: Boolean, charges: Set<String>, hydraulicTests: Set<String>) =
        change { client.post("installations/$installationId/visits") { json(OpenVisitRequest(workshopId, contactsConfirmed, charges.toList(), hydraulicTests.toList())) } }

    override suspend fun visit(id: String): LoadResult<Visit> = load<VisitResponse, Visit>({ client.get("visits/$id") }) { it.toDomain() }

    override suspend fun visitInProgress(installationId: String): LoadResult<Visit> =
        load<VisitResponse, Visit>({ client.get("installations/$installationId/visit") }) { it.toDomain() }

    override suspend fun saveRecord(visitId: String, extinguisherId: String, record: VisitRecord) =
        change { client.put("visits/$visitId/extinguishers/$extinguisherId") { json(record.toDto()) } }

    override suspend fun addExtinguisher(visitId: String, extinguisher: NewVisitExtinguisher): AddToVisitResult = added {
        client.post("visits/$visitId/extinguishers") {
            json(
                ExtinguisherRequest(
                    number = extinguisher.number, serialNumber = extinguisher.serialNumber, agent = extinguisher.agent,
                    capacity = extinguisher.capacity, capacityUnit = extinguisher.capacity?.let { extinguisher.capacityUnit },
                    floor = extinguisher.floor, locationDetail = extinguisher.locationDetail,
                ),
            )
        }
    }

    override suspend fun moveExtinguisher(visitId: String, extinguisherId: String): AddToVisitResult =
        added { client.post("visits/$visitId/extinguishers/$extinguisherId/move") }

    override suspend fun submit(visitId: String, submission: VisitSubmission) = change {
        client.post("visits/$visitId/submit") { json(submission.toRequest()) }
    }

    override suspend fun signers(): LoadResult<Signers> = load<SignersResponse, Signers>({ client.get("signers") }) { it.toDomain() }

    /** Nothing is kept on the device: the signers come from the server only. */
    override suspend fun signersOnDevice(): Signers? = null

    override suspend fun awaitingValidation(): LoadResult<List<VisitSummary>> =
        load<VisitListResponse, List<VisitSummary>>({ client.get("visits") { parameter("status", "submitted") } }) { response ->
            response.items.map {
                VisitSummary(
                    id = it.id, installation = it.installation.toDomain(), technician = UserRef(it.technician.id, it.technician.name),
                    visitDate = it.visitDate.toDate() ?: CalendarDate.inPortugal(Instant.parse(it.submittedAt)), submittedAt = Instant.parse(it.submittedAt),
                    extinguisherCount = it.extinguisherCount, approved = it.approved, rejected = it.rejected, notVerified = it.notVerified, corrections = it.corrections,
                )
            }
        }

    override suspend fun correctRecord(visitId: String, extinguisherId: String, record: VisitRecord, reason: String) =
        change { client.put("visits/$visitId/extinguishers/$extinguisherId/correction") { json(CorrectVisitRecordRequest(record.toDto(), reason)) } }

    override suspend fun validate(visitId: String) = change { client.post("visits/$visitId/validate") }

    override suspend fun extinguisherHistory(extinguisherId: String): LoadResult<List<ExtinguisherHistoryItem>> =
        load<ExtinguisherHistoryResponse, List<ExtinguisherHistoryItem>>({ client.get("extinguishers/$extinguisherId/history") }) { response ->
            response.items.map { it.toDomain() }
        }

    override suspend fun installationReports(installationId: String): LoadResult<List<Report>> =
        load<InstallationReportsResponse, List<Report>>({ client.get("installations/$installationId/reports") }) { response -> response.items.map { it.toDomain() } }

    override suspend fun reportPdf(visitId: String): LoadResult<ByteArray> =
        load<ByteArray, ByteArray>({ client.get("visits/$visitId/report/pdf") }) { it }

    private suspend fun change(request: suspend () -> HttpResponse): VisitChangeResult {
        val response = sendOrNull(request) ?: return VisitChangeResult.Failed(VisitError.NO_CONNECTION)
        if (response.status == HttpStatusCode.OK || response.status == HttpStatusCode.Created) {
            return response.bodyOrNull<VisitResponse>()?.let { VisitChangeResult.Changed(it.toDomain()) } ?: VisitChangeResult.Failed(VisitError.UNEXPECTED)
        }
        return VisitChangeResult.Failed(response.error())
    }

    private suspend fun added(request: suspend () -> HttpResponse): AddToVisitResult {
        val response = sendOrNull(request) ?: return AddToVisitResult.Failed(VisitError.NO_CONNECTION)
        if (response.status == HttpStatusCode.OK) {
            return response.bodyOrNull<VisitResponse>()?.let { AddToVisitResult.Added(it.toDomain()) } ?: AddToVisitResult.Failed(VisitError.UNEXPECTED)
        }
        if (response.status == HttpStatusCode.Conflict) {
            response.bodyOrNull<ExtinguisherElsewhereResponse>()?.takeIf { it.code == ErrorCodes.EXTINGUISHER_IN_OTHER_INSTALLATION }?.let {
                return AddToVisitResult.Elsewhere(
                    ExtinguisherElsewhere(it.extinguisherId, it.number, it.agent, it.capacity, it.capacityUnit, it.installationName, it.customerName, it.city),
                )
            }
        }
        return AddToVisitResult.Failed(response.error())
    }

    private suspend fun HttpResponse.error(): VisitError = when (bodyOrNull<ErrorResponse>()?.code) {
        ErrorCodes.VISIT_IN_PROGRESS -> VisitError.VISIT_IN_PROGRESS
        ErrorCodes.VISIT_NOT_IN_PROGRESS -> VisitError.NOT_IN_PROGRESS
        ErrorCodes.INVALID_VISIT_RECORD -> VisitError.INVALID_RECORD
        ErrorCodes.INVALID_REPLACEMENT -> VisitError.INVALID_REPLACEMENT
        ErrorCodes.VISIT_INCOMPLETE -> VisitError.INCOMPLETE
        ErrorCodes.MISSING_SIGNATURE -> VisitError.MISSING_SIGNATURE
        ErrorCodes.INVALID_SIGNER -> VisitError.INVALID_SIGNER
        ErrorCodes.VISIT_NOT_SUBMITTED -> VisitError.NOT_SUBMITTED
        ErrorCodes.MISSING_REASON -> VisitError.MISSING_REASON
        ErrorCodes.EXTINGUISHER_NUMBER_IN_USE -> VisitError.NUMBER_IN_USE
        ErrorCodes.SERIAL_NUMBER_IN_USE -> VisitError.SERIAL_NUMBER_IN_USE
        ErrorCodes.INVALID_EXTINGUISHER_NUMBER -> VisitError.MISSING_NUMBER
        ErrorCodes.NOT_FOUND -> VisitError.NOT_FOUND
        else -> VisitError.UNEXPECTED
    }

    private suspend inline fun <reified B, T> load(noinline request: suspend () -> HttpResponse, map: (B) -> T): LoadResult<T> {
        val response = sendOrNull(request) ?: return LoadResult.NoConnection
        return when (response.status) {
            HttpStatusCode.OK -> response.bodyOrNull<B>()?.let { LoadResult.Loaded(map(it)) } ?: LoadResult.UnexpectedError
            HttpStatusCode.NotFound -> LoadResult.NotFound
            else -> LoadResult.UnexpectedError
        }
    }

    private fun HttpRequestBuilder.json(body: Any) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }
}

private fun String?.toDate(): CalendarDate? = this?.let(CalendarDate::parseIso)

/**
 * The request for [VisitSubmission]: the technician's saved signature is left out, so the server uses the one it
 * holds. The on-site coordinator signature and name are no longer sent.
 */
internal fun VisitSubmission.toRequest() = SubmitVisitRequest(
    signatures = VisitSignaturesDto(
        technician = technicianSignature.trim().takeUnless { savedTechnicianSignature },
        customer = customerSignature.trim(),
        customerName = customerName.trim(),
    ),
    technicianInChargeId = technicianInChargeId,
    coordinatorId = coordinatorId,
)

internal fun SignersResponse.toDomain() = Signers(
    techniciansInCharge = techniciansInCharge.map { Signer(it.id, it.name, it.signature) },
    coordinators = coordinators.map { Signer(it.id, it.name, it.signature) },
)

private fun VisitInstallationDto.toDomain() = VisitInstallation(id, name, customerId, customerName, customerNumber)

private fun WorkshopDto.toDomain() = Workshop(id, kind, name, address, licensePlate)

private fun PlannedExtinguisherDto.toDomain() = PlannedExtinguisher(id, number, lastOn.toDate())

internal fun VisitPreparationResponse.toDomain() = VisitPreparation(
    installation = installation.toDomain(),
    extinguisherCount = extinguisherCount,
    annualMaintenance = annualMaintenance.map { it.toDomain() },
    charges = charges.map { it.toDomain() },
    hydraulicTests = hydraulicTests.map { it.toDomain() },
    newForecast = newForecast.map { it.toDomain() },
    workshops = workshops.map { it.toDomain() },
    contacts = contacts.map { VisitContact(it.name, it.role, it.phone) },
    visitInProgressId = visitInProgressId,
)

private fun VisitRecordDto.toDomain() = VisitRecord(
    pressureBar = pressureBar, finalWeightKg = finalWeightKg, powderBatch = powderBatch,
    lastHydraulicTestOn = lastHydraulicTestOn.toDate(), lastChargeOn = lastChargeOn.toDate(),
    checks = checks, conditions = conditions, conditionsNote = conditionsNote, operations = operations,
    replacedParts = replacedParts, observations = observations, result = result,
    rejections = rejections.map { Rejection(it.reasonCode, it.component, it.description, it.action) },
    operationalOnSite = operationalOnSite, outcome = outcome, replacedById = replacedById,
)

internal fun VisitRecord.toDto() = VisitRecordDto(
    pressureBar = pressureBar, finalWeightKg = finalWeightKg, powderBatch = powderBatch,
    lastHydraulicTestOn = lastHydraulicTestOn?.toIso(), lastChargeOn = lastChargeOn?.toIso(),
    checks = checks, conditions = conditions, conditionsNote = conditionsNote, operations = operations,
    replacedParts = replacedParts, observations = observations, result = result,
    rejections = rejections.map { RejectionDto(it.reasonCode, it.component, it.description, it.action) },
    operationalOnSite = operationalOnSite, outcome = outcome, replacedById = replacedById,
)

private fun ExtinguisherHistoryItemDto.toDomain() = ExtinguisherHistoryItem(
    visitId = visitId,
    visitDate = visitDate.toDate() ?: CalendarDate(1970, 1, 1),
    installation = installation.toDomain(),
    technician = UserRef(technician.id, technician.name),
    status = status,
    record = record.toDomain(),
    corrections = corrections.map { HistoryCorrection(it.reason, Instant.parse(it.correctedAt), UserRef(it.correctedBy.id, it.correctedBy.name)) },
    reportNumber = reportNumber,
)

private fun ReportDto.toDomain() = Report(visitId, number, provisional, issuedAt, issuedBy.name, visitDate, fileName, approved, rejected)

internal fun VisitResponse.toDomain() = Visit(
    id = id,
    installation = installation.toDomain(),
    status = status,
    workshop = workshop.toDomain(),
    technician = UserRef(technician.id, technician.name),
    openedAt = Instant.parse(openedAt),
    visitDate = visitDate.toDate() ?: CalendarDate.inPortugal(Instant.parse(openedAt)),
    submittedAt = submittedAt?.let(Instant::parse),
    submittedBy = submittedBy?.let { UserRef(it.id, it.name) },
    extinguishers = extinguishers.map { e ->
        VisitExtinguisher(
            id = e.id, number = e.number, serialNumber = e.serialNumber, brand = e.brand, agent = e.agent, agentDescription = e.agentDescription,
            capacity = e.capacity, capacityUnit = e.capacityUnit, building = e.building, block = e.block, floor = e.floor, zone = e.zone,
            locationDetail = e.locationDetail, registryLastHydraulicTestOn = e.registryLastHydraulicTestOn.toDate(),
            registryLastChargeOn = e.registryLastChargeOn.toDate(), addedOnSite = e.addedOnSite, plannedOperations = e.plannedOperations,
            status = e.status, record = e.record.toDomain(),
            previous = e.previous?.let { p -> p.visitDate.toDate()?.let { PreviousRecord(it, p.result, p.pressureBar, p.finalWeightKg, p.powderBatch) } },
            updatedAt = e.updatedAt?.let(Instant::parse),
        )
    },
    blockers = blockers.map { VisitBlocker(it.extinguisherId, it.kind, it.count) },
    rejectionReasons = rejectionReasons.map { RejectionReason(it.code, it.name, it.component, it.blocking) },
    validatedAt = validatedAt?.let(Instant::parse),
    validatedBy = validatedBy?.let { UserRef(it.id, it.name) },
    signatures = signatures?.let { VisitSignatures(it.technician.orEmpty(), it.coordinator, it.coordinatorName, it.customer, it.customerName) },
    technicianInCharge = technicianInCharge?.let { VisitSigner(it.id, it.name, it.signature) },
    coordinator = coordinator?.let { VisitSigner(it.id, it.name, it.signature) },
    corrections = corrections.map { VisitCorrection(it.extinguisherId, it.extinguisherNumber, it.reason, Instant.parse(it.correctedAt), UserRef(it.correctedBy.id, it.correctedBy.name)) },
    report = report?.toDomain(),
)
