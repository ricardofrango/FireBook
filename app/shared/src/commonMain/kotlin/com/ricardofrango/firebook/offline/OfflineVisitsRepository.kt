package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.users.api.SignerResponse
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitBlockerDto
import com.ricardofrango.firebook.visits.api.VisitExtinguisherDto
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.data.toDomain
import com.ricardofrango.firebook.visits.data.toDto
import com.ricardofrango.firebook.visits.data.toRequest
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryItem
import com.ricardofrango.firebook.visits.domain.NewVisitExtinguisher
import com.ricardofrango.firebook.visits.domain.Report
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitPreparation
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import com.ricardofrango.firebook.visits.domain.VisitSummary
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import com.ricardofrango.firebook.visits.extinguisherStatus
import com.ricardofrango.firebook.visits.normalised
import com.ricardofrango.firebook.visits.recordBlockers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * [VisitsRepository] that works with no connection: visits of downloaded installations are opened, recorded and
 * submitted on the device ([store]), and each write is queued in the outbox, in the same transaction, for the sync to
 * send. Blockers and statuses come from the rules the server uses. Installations and visits the device does not hold,
 * and the coordinator's work (corrections, validation, history), go to [online].
 *
 * Client IDs come from [newId]; the visit date is the Lisbon date of [clock] when the visit is opened.
 */
class OfflineVisitsRepository(
    private val store: OfflineVisitStore,
    private val online: VisitsRepository,
    private val currentUser: () -> UserRef?,
    private val clock: Clock,
    private val newId: () -> String,
) : VisitsRepository {

    /** Writes read the visit, change it and save it: one at a time, so two saves never start from the same version. */
    private val writes = Mutex()

    override suspend fun preparation(installationId: String): LoadResult<VisitPreparation> {
        val local = io { store.packageInstallation(installationId) }
        if (local == null) {
            // Not in the package: the server's preparation, but a visit still open on the device is the one to continue
            val onDevice = io { store.visitInProgress(installationId) } ?: return online.preparation(installationId)
            return when (val remote = online.preparation(installationId)) {
                is LoadResult.Loaded -> LoadResult.Loaded(remote.value.copy(visitInProgressId = onDevice.id))
                // Offline (or the server failed): the device's visit is enough to lead the start screen to it
                else -> LoadResult.Loaded(preparationOf(onDevice).toDomain())
            }
        }
        val inProgress = io { localVisitInProgress(installationId) }
        return LoadResult.Loaded(local.preparation.copy(visitInProgressId = inProgress?.id).toDomain())
    }

    override suspend fun visit(id: String): LoadResult<Visit> =
        io { localVisit(id) }?.let { LoadResult.Loaded(it.toDomain()) } ?: online.visit(id)

    override suspend fun visitInProgress(installationId: String): LoadResult<Visit> {
        if (io { store.packageInstallation(installationId) } == null) {
            return io { store.visitInProgress(installationId) }?.let { LoadResult.Loaded(it.toDomain()) } ?: online.visitInProgress(installationId)
        }
        return io { localVisitInProgress(installationId) }?.let { LoadResult.Loaded(it.toDomain()) } ?: LoadResult.NotFound
    }

    override suspend fun open(
        installationId: String,
        workshopId: String,
        contactsConfirmed: Boolean,
        charges: Set<String>,
        hydraulicTests: Set<String>,
    ): VisitChangeResult = writes.withLock {
        io {
            val installation = store.packageInstallation(installationId)
            if (installation == null) {
                // Not in the package: online, unless the device still holds a visit of it that the server may not have
                return@io if (store.visitInProgress(installationId) != null) VisitChangeResult.Failed(VisitError.VISIT_IN_PROGRESS) else null
            }
            if (localVisitInProgress(installationId) != null) return@io VisitChangeResult.Failed(VisitError.VISIT_IN_PROGRESS)
            val workshop = (installation.preparation.workshops + store.workshops()).firstOrNull { it.id == workshopId }
                ?: return@io VisitChangeResult.Failed(VisitError.UNEXPECTED)
            val technician = currentUser() ?: return@io VisitChangeResult.Failed(VisitError.USER_UNKNOWN)
            val now = clock.now()
            val visitDate = CalendarDate.inPortugal(now).toIso()
            val extinguishers = installation.extinguishers.map { e ->
                val planned = buildSet {
                    add(VisitOperation.ANNUAL_MAINTENANCE)
                    if (e.id in charges) add(VisitOperation.CHARGE)
                    if (e.id in hydraulicTests) add(VisitOperation.HYDRAULIC_TEST)
                }
                e.copy(
                    addedOnSite = false, plannedOperations = planned, status = VisitExtinguisherStatus.PLANNED,
                    record = VisitRecordDto(operations = planned), updatedAt = null, version = 0,
                )
            }
            val visit = VisitResponse(
                id = newId(),
                installation = installation.preparation.installation,
                status = VisitStatus.IN_PROGRESS,
                workshop = workshop,
                technician = UserRefDto(technician.id, technician.name),
                openedAt = now.toString(),
                visitDate = visitDate,
                extinguishers = extinguishers,
                blockers = blockersOf(extinguishers),
                rejectionReasons = store.rejectionReasons(),
            )
            val request = OpenVisitRequest(workshopId, contactsConfirmed, charges.toList(), hydraulicTests.toList(), visitId = visit.id, visitDate = visitDate)
            store.saveAndEnqueue(
                visit,
                OutboxChange(ChangeKind.OPEN, visit.id, "POST", "installations/$installationId/visits", encode(OpenVisitRequest.serializer(), request), ifMatch = null),
                owner = technician.id,
            )
            VisitChangeResult.Changed(visit.toDomain())
        }
    } ?: online.open(installationId, workshopId, contactsConfirmed, charges, hydraulicTests)

    override suspend fun saveRecord(visitId: String, extinguisherId: String, record: VisitRecord): VisitChangeResult = writes.withLock {
        io {
            val visit = localVisit(visitId) ?: return@io null
            val user = currentUser() ?: return@io VisitChangeResult.Failed(VisitError.USER_UNKNOWN)
            if (visit.status != VisitStatus.IN_PROGRESS) return@io VisitChangeResult.Failed(VisitError.NOT_IN_PROGRESS)
            if (heldForAnother(visitId, user.id)) return@io VisitChangeResult.Failed(VisitError.OTHER_TECHNICIAN)
            val before = visit.extinguishers.firstOrNull { it.id == extinguisherId } ?: return@io VisitChangeResult.Failed(VisitError.NOT_FOUND)
            // As the server stores it: what only differs in that is the same record, and the server keeps its version
            val dto = record.toDto().normalised()
            if (dto == before.record.normalised()) return@io VisitChangeResult.Changed(visit.toDomain())
            val after = before.copy(
                record = dto,
                status = extinguisherStatus(dto.result, dto.outcome, recordedAnything = dto.copy(operations = emptySet()) != VisitRecordDto()),
                updatedAt = clock.now().toString(),
                version = before.version + 1,
            )
            val extinguishers = visit.extinguishers.map { if (it.id == extinguisherId) after else it }
            val changed = visit.copy(extinguishers = extinguishers, blockers = blockersOf(extinguishers))
            store.saveAndEnqueue(
                changed,
                OutboxChange(
                    ChangeKind.SAVE_RECORD, visitId, "PUT", "visits/$visitId/extinguishers/$extinguisherId",
                    encode(VisitRecordDto.serializer(), dto), ifMatch = before.version,
                ),
                owner = user.id,
            )
            VisitChangeResult.Changed(changed.toDomain())
        }
    } ?: online.saveRecord(visitId, extinguisherId, record)

    override suspend fun addExtinguisher(visitId: String, extinguisher: NewVisitExtinguisher): AddToVisitResult = writes.withLock {
        io {
            val visit = localVisit(visitId) ?: return@io null
            val user = currentUser() ?: return@io AddToVisitResult.Failed(VisitError.USER_UNKNOWN)
            if (visit.status != VisitStatus.IN_PROGRESS) return@io AddToVisitResult.Failed(VisitError.NOT_IN_PROGRESS)
            if (heldForAnother(visitId, user.id)) return@io AddToVisitResult.Failed(VisitError.OTHER_TECHNICIAN)
            duplicateOf(visit, extinguisher)?.let { return@io AddToVisitResult.Failed(it) }
            val id = newId()
            val capacityUnit = extinguisher.capacity?.let { extinguisher.capacityUnit }
            val planned = setOf(VisitOperation.ANNUAL_MAINTENANCE)
            val added = VisitExtinguisherDto(
                id = id, number = extinguisher.number, serialNumber = extinguisher.serialNumber, agent = extinguisher.agent,
                capacity = extinguisher.capacity, capacityUnit = capacityUnit, floor = extinguisher.floor,
                locationDetail = extinguisher.locationDetail, addedOnSite = true, plannedOperations = planned,
                status = VisitExtinguisherStatus.PLANNED, record = VisitRecordDto(operations = planned),
            )
            val extinguishers = visit.extinguishers + added
            val changed = visit.copy(extinguishers = extinguishers, blockers = blockersOf(extinguishers))
            val request = ExtinguisherRequest(
                number = extinguisher.number, serialNumber = extinguisher.serialNumber, agent = extinguisher.agent,
                capacity = extinguisher.capacity, capacityUnit = capacityUnit,
                floor = extinguisher.floor, locationDetail = extinguisher.locationDetail,
            )
            store.saveAndEnqueue(
                changed,
                OutboxChange(
                    ChangeKind.ADD_EXTINGUISHER, visitId, "POST", "visits/$visitId/extinguishers?extinguisherId=$id",
                    encode(ExtinguisherRequest.serializer(), request), ifMatch = null,
                ),
                owner = user.id,
            )
            AddToVisitResult.Added(changed.toDomain())
        }
    } ?: online.addExtinguisher(visitId, extinguisher)

    override suspend fun moveExtinguisher(visitId: String, extinguisherId: String): AddToVisitResult =
        online.moveExtinguisher(visitId, extinguisherId)

    override suspend fun submit(visitId: String, submission: VisitSubmission): VisitChangeResult = writes.withLock {
        io {
            val visit = localVisit(visitId) ?: return@io null
            val user = currentUser() ?: return@io VisitChangeResult.Failed(VisitError.USER_UNKNOWN)
            // The same rules as the server: trimmed signatures, a resend of the same submission changes nothing. The
            // device keeps the technician's signature used, saved or drawn; the request leaves a saved one out.
            val request = submission.toRequest()
            val signatures = request.signatures.copy(technician = submission.technicianSignature.trim())
            if (visit.status != VisitStatus.IN_PROGRESS) {
                return@io if (visit.isSubmissionOf(request, signatures)) VisitChangeResult.Changed(visit.toDomain()) else VisitChangeResult.Failed(VisitError.NOT_IN_PROGRESS)
            }
            if (heldForAnother(visitId, user.id)) return@io VisitChangeResult.Failed(VisitError.OTHER_TECHNICIAN)
            if (visit.blockers.isNotEmpty()) return@io VisitChangeResult.Failed(VisitError.INCOMPLETE)
            if (signatures.technician.isNullOrEmpty() || signatures.customer.isEmpty() || signatures.customerName.isEmpty()) {
                return@io VisitChangeResult.Failed(VisitError.MISSING_SIGNATURE)
            }
            val changed = visit.copy(
                status = VisitStatus.SUBMITTED, submittedAt = clock.now().toString(),
                submittedBy = UserRefDto(user.id, user.name), signatures = signatures,
                technicianInChargeId = request.technicianInChargeId, coordinatorId = request.coordinatorId,
            )
            store.saveAndEnqueue(
                changed,
                OutboxChange(ChangeKind.SUBMIT, visitId, "POST", "visits/$visitId/submit", encode(SubmitVisitRequest.serializer(), request), ifMatch = null),
                owner = user.id,
            )
            VisitChangeResult.Changed(changed.toDomain())
        }
    } ?: online.submit(visitId, submission)

    /**
     * The server's, which are current, kept with the package for later. Whenever the server does not give them (no
     * connection, a server error while it starts, a captive portal), the package's, so they can be chosen offline; the
     * server checks them when the submission is sent.
     */
    override suspend fun signers(): LoadResult<Signers> {
        val remote = online.signers()
        if (remote is LoadResult.Loaded) {
            io { store.replaceSigners(remote.value.toResponse()) }
            return remote
        }
        return signersOnDevice()?.let { LoadResult.Loaded(it) } ?: remote
    }

    override suspend fun signersOnDevice(): Signers? = io { store.signers() }?.toDomain()

    override suspend fun awaitingValidation(): LoadResult<List<VisitSummary>> = online.awaitingValidation()

    override suspend fun correctRecord(visitId: String, extinguisherId: String, record: VisitRecord, reason: String): VisitChangeResult {
        if (io { onlyOnDevice(visitId) }) return VisitChangeResult.Failed(VisitError.NO_CONNECTION)
        return online.correctRecord(visitId, extinguisherId, record, reason)
    }

    override suspend fun validate(visitId: String): VisitChangeResult {
        if (io { onlyOnDevice(visitId) }) return VisitChangeResult.Failed(VisitError.NO_CONNECTION)
        return online.validate(visitId)
    }

    override suspend fun extinguisherHistory(extinguisherId: String): LoadResult<List<ExtinguisherHistoryItem>> =
        online.extinguisherHistory(extinguisherId)

    override suspend fun installationReports(installationId: String): LoadResult<List<Report>> = online.installationReports(installationId)

    override suspend fun reportPdf(visitId: String): LoadResult<ByteArray> = online.reportPdf(visitId)

    /** A visit the server does not have in its final state yet: still in progress here, or submitted and not sent. */
    private fun onlyOnDevice(visitId: String): Boolean {
        val visit = store.visit(visitId) ?: return false
        return visit.status == VisitStatus.IN_PROGRESS ||
            (visit.status == VisitStatus.SUBMITTED && store.pending().any { it.change.visitId == visitId })
    }

    /**
     * True when [visitId] has changes queued by another user than [user] (the one signed in): those are sent only under
     * that user, so a change made now would be sent in their name. The callers refuse every change first while the
     * signed-in user is unknown ([VisitError.USER_UNKNOWN]).
     */
    private fun heldForAnother(visitId: String, user: String): Boolean {
        val owner = store.visitOwner(visitId) ?: return false
        return owner != user && store.pendingFor(visitId).isNotEmpty()
    }

    /**
     * As the server checks it: another extinguisher of the installation (in the package, or already in the visit) with
     * the same number, or the same serial number, ignoring case and surrounding spaces.
     */
    private fun duplicateOf(visit: VisitResponse, extinguisher: NewVisitExtinguisher): VisitError? {
        val known = store.packageInstallation(visit.installation.id)?.extinguishers.orEmpty() + visit.extinguishers
        val number = extinguisher.number.key()
        val serial = extinguisher.serialNumber?.key()?.ifEmpty { null }
        return when {
            number.isNotEmpty() && known.any { it.number.key() == number } -> VisitError.NUMBER_IN_USE
            serial != null && known.any { it.serialNumber?.key() == serial } -> VisitError.SERIAL_NUMBER_IN_USE
            else -> null
        }
    }

    private fun String.key(): String = trim().lowercase()

    /** The visit as the device knows it: worked on here, or in progress when the package was downloaded. */
    private fun localVisit(id: String): VisitResponse? =
        store.visit(id) ?: store.packageInfo()?.installationIds
            ?.firstNotNullOfOrNull { store.packageInstallation(it)?.visitInProgress?.takeIf { visit -> visit.id == id } }

    /** The installation's open visit: one opened or kept on the device, else the package's unless the device moved it on. */
    private fun localVisitInProgress(installationId: String): VisitResponse? =
        store.visitInProgress(installationId)
            ?: store.packageInstallation(installationId)?.visitInProgress
                ?.takeIf { it.status == VisitStatus.IN_PROGRESS && store.visit(it.id) == null }

    /**
     * A preparation built from the visit [visit] the device holds, for an installation outside the package when the
     * server cannot be read: enough for the start screen to lead to that visit ([VisitPreparationResponse.visitInProgressId]).
     */
    private fun preparationOf(visit: VisitResponse) = VisitPreparationResponse(
        installation = visit.installation,
        extinguisherCount = visit.extinguishers.size,
        annualMaintenance = emptyList(),
        charges = emptyList(),
        hydraulicTests = emptyList(),
        newForecast = emptyList(),
        workshops = listOf(visit.workshop),
        contacts = emptyList(),
        visitInProgressId = visit.id,
    )

    private fun blockersOf(extinguishers: List<VisitExtinguisherDto>): List<VisitBlockerDto> = extinguishers.flatMap { e ->
        val r = e.record
        recordBlockers(r.result, r.outcome, r.checks.keys, r.conditions, r.conditionsNote, r.rejections.size)
            .map { (kind, count) -> VisitBlockerDto(e.id, kind, count) }
    }

    private fun Signers.toResponse() = SignersResponse(
        techniciansInCharge = techniciansInCharge.map { SignerResponse(it.id, it.name, it.signature) },
        coordinators = coordinators.map { SignerResponse(it.id, it.name, it.signature) },
    )

    private fun <T> encode(serializer: kotlinx.serialization.KSerializer<T>, value: T): String = ApiJson.encodeToString(serializer, value)

    /**
     * True when the visit was submitted with [request]: the same signatures ([signatures], with the technician's used)
     * and the same signers. As on the server, a request leaving the technician's signature out matches whichever saved
     * signature was used.
     */
    private fun VisitResponse.isSubmissionOf(request: SubmitVisitRequest, signatures: VisitSignaturesDto): Boolean {
        val stored = this.signatures ?: return false
        val sent = if (request.signatures.technician == null) signatures.copy(technician = stored.technician) else signatures
        return sent == stored && technicianInChargeId == request.technicianInChargeId && coordinatorId == request.coordinatorId
    }

    /** The store blocks on the database, so it runs off the caller's thread. */
    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.Default) { block() }
}
