package com.ricardofrango.firebook.visits

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.NewVisitExtinguisher
import com.ricardofrango.firebook.visits.domain.PlannedExtinguisher
import com.ricardofrango.firebook.visits.domain.PreviousRecord
import com.ricardofrango.firebook.visits.domain.RejectionReason
import com.ricardofrango.firebook.visits.domain.Report
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitBlocker
import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryItem
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitContact
import com.ricardofrango.firebook.visits.domain.VisitCorrection
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitInstallation
import com.ricardofrango.firebook.visits.domain.VisitPreparation
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import com.ricardofrango.firebook.visits.domain.VisitSummary
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import com.ricardofrango.firebook.visits.domain.Workshop
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Instant

val testVisitInstallation = VisitInstallation("i1", "Padaria — Forno", "c1", "Padaria Sol Nascente", "1042")

val testWorkshops = listOf(
    Workshop("w1", WorkshopKind.FIXED, "Oficina fixa", "Quinta Dr. Beirão, Lote 14, Castelo Branco", null),
    Workshop("w2", WorkshopKind.MOBILE, "Oficina móvel", null, "70-LA-05"),
)

fun testPreparation(visitInProgressId: String? = null) = VisitPreparation(
    installation = testVisitInstallation,
    extinguisherCount = 3,
    annualMaintenance = listOf("e1", "e2", "e3").map { PlannedExtinguisher(it, it.drop(1), CalendarDate(2025, 9, 14)) },
    charges = listOf(PlannedExtinguisher("e2", "2", CalendarDate(2021, 3, 1)), PlannedExtinguisher("e3", "3", null)),
    hydraulicTests = listOf(PlannedExtinguisher("e3", "3", CalendarDate(2016, 10, 1))),
    newForecast = emptyList(),
    workshops = testWorkshops,
    contacts = listOf(VisitContact("Sofia Silva", "Responsável", "+351 229 000 000")),
    visitInProgressId = visitInProgressId,
)

fun testVisitExtinguisher(
    id: String,
    status: VisitExtinguisherStatus = VisitExtinguisherStatus.PLANNED,
    record: VisitRecord = VisitRecord(),
    planned: Set<VisitOperation> = setOf(VisitOperation.ANNUAL_MAINTENANCE),
    addedOnSite: Boolean = false,
) = VisitExtinguisher(
    id = id, number = id.drop(1).padStart(2, '0'), serialNumber = "PQ-$id", brand = "Firetek", agent = ExtinguisherAgent.POWDER_ABC,
    agentDescription = null, capacity = 6.0, capacityUnit = CapacityUnit.KG, building = null, block = null, floor = "0", zone = null,
    locationDetail = "Cozinha", registryLastHydraulicTestOn = CalendarDate(2016, 10, 1), registryLastChargeOn = CalendarDate(2021, 3, 1),
    addedOnSite = addedOnSite, plannedOperations = planned, status = status, record = record,
    previous = PreviousRecord(CalendarDate(2025, 9, 14), VisitResult.APPROVED, 12.0, 9.8, "L-2024-1180"),
    updatedAt = null,
)

val testRejectionReasons = listOf(
    RejectionReason("corrosion", "Corrosão no recipiente", "Recipiente", blocking = true),
    RejectionReason("label", "Rótulo ilegível", "Rótulo", blocking = false),
)

fun testVisit(
    vararg extinguishers: VisitExtinguisher = arrayOf(testVisitExtinguisher("e1"), testVisitExtinguisher("e2"), testVisitExtinguisher("e3")),
    status: VisitStatus = VisitStatus.IN_PROGRESS,
    blockers: List<VisitBlocker>? = null,
) = Visit(
    id = "v1",
    installation = testVisitInstallation,
    status = status,
    workshop = testWorkshops.first(),
    technician = UserRef("u1", "Ana Mendes"),
    openedAt = Instant.parse("2026-11-11T09:40:00Z"),
    visitDate = CalendarDate(2026, 11, 11),
    submittedAt = null,
    extinguishers = extinguishers.toList(),
    blockers = blockers ?: extinguishers.filter { it.status.pending }.map { VisitBlocker(it.id, VisitBlockerKind.UNVERIFIED, 1) },
    rejectionReasons = testRejectionReasons,
)

fun testVisitSummary(id: String = "v1") = VisitSummary(
    id = id, installation = testVisitInstallation, technician = UserRef("u1", "Ana Mendes"), visitDate = CalendarDate(2026, 11, 11),
    submittedAt = Instant.parse("2026-11-11T12:00:00Z"), extinguisherCount = 3, approved = 2, rejected = 1, notVerified = 0, corrections = 0,
)

/** Visits in memory. Saving a record marks the extinguisher approved, rejected, or verified, as the server would. */
class FakeVisitsRepository : VisitsRepository {
    var preparationResult: LoadResult<VisitPreparation> = LoadResult.Loaded(testPreparation())
    var visit: Visit = testVisit()
    var loadError: LoadResult<Visit>? = null
    var failNext: VisitError? = null
    var addResult: AddToVisitResult? = null
    val opened = mutableListOf<OpenCall>()
    val saved = mutableListOf<Pair<String, VisitRecord>>()
    val added = mutableListOf<NewVisitExtinguisher>()
    val moved = mutableListOf<String>()
    val submitted = mutableListOf<VisitSubmission>()
    var signersResult: LoadResult<Signers> = LoadResult.Loaded(Signers(emptyList(), emptyList()))
    var awaiting: LoadResult<List<VisitSummary>> = LoadResult.Loaded(listOf(testVisitSummary()))
    var validated = 0
    var history: LoadResult<List<ExtinguisherHistoryItem>> = LoadResult.Loaded(emptyList())

    data class OpenCall(val installationId: String, val workshopId: String, val contactsConfirmed: Boolean, val charges: Set<String>, val hydraulicTests: Set<String>)

    override suspend fun preparation(installationId: String) = preparationResult

    override suspend fun open(installationId: String, workshopId: String, contactsConfirmed: Boolean, charges: Set<String>, hydraulicTests: Set<String>): VisitChangeResult {
        opened += OpenCall(installationId, workshopId, contactsConfirmed, charges, hydraulicTests)
        return failure() ?: VisitChangeResult.Changed(visit)
    }

    override suspend fun visit(id: String): LoadResult<Visit> = loadError ?: LoadResult.Loaded(visit)

    override suspend fun visitInProgress(installationId: String): LoadResult<Visit> = loadError ?: LoadResult.Loaded(visit)

    override suspend fun saveRecord(visitId: String, extinguisherId: String, record: VisitRecord): VisitChangeResult {
        failure()?.let { return it }
        saved += extinguisherId to record
        val status = when {
            record.outcome == QuickOutcome.NOT_FOUND -> VisitExtinguisherStatus.NOT_FOUND
            record.outcome == QuickOutcome.REPLACED -> VisitExtinguisherStatus.REPLACED
            record.outcome != null -> VisitExtinguisherStatus.INACCESSIBLE
            record.result == VisitResult.APPROVED -> VisitExtinguisherStatus.APPROVED
            record.result == VisitResult.REJECTED -> VisitExtinguisherStatus.REJECTED
            else -> VisitExtinguisherStatus.VERIFIED
        }
        val extinguishers = visit.extinguishers.map { if (it.id == extinguisherId) it.copy(record = record, status = status) else it }
        visit = testVisit(*extinguishers.toTypedArray(), status = visit.status)
        return VisitChangeResult.Changed(visit)
    }

    override suspend fun addExtinguisher(visitId: String, extinguisher: NewVisitExtinguisher): AddToVisitResult {
        added += extinguisher
        addResult?.let { addResult = null; return it }
        visit = testVisit(*(visit.extinguishers + testVisitExtinguisher("e${visit.extinguishers.size + 1}", addedOnSite = true)).toTypedArray())
        return AddToVisitResult.Added(visit)
    }

    override suspend fun moveExtinguisher(visitId: String, extinguisherId: String): AddToVisitResult {
        moved += extinguisherId
        visit = testVisit(*(visit.extinguishers + testVisitExtinguisher(extinguisherId)).toTypedArray())
        return AddToVisitResult.Added(visit)
    }

    /** While set, [signers] waits for it: the server has not answered yet. */
    var signersGate: CompletableDeferred<Unit>? = null

    /** The signers kept on the device (the offline package's); null with none. */
    var signersOnDeviceResult: Signers? = null

    override suspend fun signers(): LoadResult<Signers> {
        signersGate?.await()
        return signersResult
    }

    override suspend fun signersOnDevice(): Signers? = signersOnDeviceResult

    /** While set, [submit] waits for it: the server has not answered yet. */
    var submitGate: CompletableDeferred<Unit>? = null

    override suspend fun submit(visitId: String, submission: VisitSubmission): VisitChangeResult {
        submitGate?.await()
        failure()?.let { return it }
        submitted += submission
        visit = visit.copy(status = VisitStatus.SUBMITTED, submittedAt = Instant.parse("2026-11-11T12:00:00Z"))
        return VisitChangeResult.Changed(visit)
    }

    override suspend fun awaitingValidation(): LoadResult<List<VisitSummary>> = awaiting

    override suspend fun correctRecord(visitId: String, extinguisherId: String, record: VisitRecord, reason: String): VisitChangeResult {
        failure()?.let { return it }
        val corrected = visit.extinguishers.first { it.id == extinguisherId }
        visit = visit.copy(
            extinguishers = visit.extinguishers.map { if (it.id == extinguisherId) it.copy(record = record) else it },
            corrections = visit.corrections + VisitCorrection(extinguisherId, corrected.number, reason, Instant.parse("2026-11-12T10:00:00Z"), UserRef("u2", "Rui Costa")),
        )
        return VisitChangeResult.Changed(visit)
    }

    override suspend fun extinguisherHistory(extinguisherId: String): LoadResult<List<ExtinguisherHistoryItem>> = history

    var reports: LoadResult<List<Report>> = LoadResult.Loaded(emptyList())
    var pdf: LoadResult<ByteArray> = LoadResult.Loaded(ByteArray(0))

    /** The report a validated visit gets, as the server issues it. */
    var reportOnValidate: Report? = null

    override suspend fun installationReports(installationId: String): LoadResult<List<Report>> = reports

    override suspend fun reportPdf(visitId: String): LoadResult<ByteArray> = pdf

    override suspend fun validate(visitId: String): VisitChangeResult {
        failure()?.let { return it }
        validated++
        visit = visit.copy(status = VisitStatus.VALIDATED, validatedAt = Instant.parse("2026-11-12T10:30:00Z"), validatedBy = UserRef("u2", "Rui Costa"), report = reportOnValidate)
        return VisitChangeResult.Changed(visit)
    }

    private fun failure(): VisitChangeResult.Failed? = failNext?.let { failNext = null; VisitChangeResult.Failed(it) }
}

fun testReport(visitId: String = "v1", number: String = "PROV 2026/0001", visitDate: String = "2026-12-18") =
    Report(visitId, number, provisional = true, issuedAt = "2026-12-18T10:30:00Z", issuedByName = "Ana Silva", visitDate = visitDate, fileName = "RIME_PROV2026-0001_1042_2026-12-18.pdf", approved = 12, rejected = 1)
