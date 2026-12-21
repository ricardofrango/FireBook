package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.users.domain.MAX_SIGNATURE_LENGTH
import com.ricardofrango.firebook.users.domain.canSignAs
import com.ricardofrango.firebook.customers.domain.InstallationDetails
import com.ricardofrango.firebook.customers.domain.InstallationRepository
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.database.Transactor
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.ChangeStatusResult
import com.ricardofrango.firebook.extinguishers.domain.CreateExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.DueDates
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherError
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherInput
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.domain.RegistryStatus
import com.ricardofrango.firebook.extinguishers.domain.SaveExtinguisherResult
import com.ricardofrango.firebook.extinguishers.domain.today
import com.ricardofrango.firebook.reports.domain.IssueReportUseCase
import com.ricardofrango.firebook.reports.domain.VisitReport
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitBlockerKind
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.cleanText
import com.ricardofrango.firebook.visits.keptOperationalOnSite
import com.ricardofrango.firebook.visits.storedMeasure
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/** An extinguisher in a preparation list, with the date that put it there. */
data class PlannedExtinguisher(val extinguisher: Extinguisher, val lastOn: LocalDate?)

/** What a visit to an installation will involve (REQUIREMENTS section 6.1): totals by operation, not summed. */
data class VisitPreparation(
    val installation: InstallationDetails,
    val extinguishers: List<Extinguisher>,
    val charges: List<PlannedExtinguisher>,
    val hydraulicTests: List<PlannedExtinguisher>,
    val newForecast: List<PlannedExtinguisher>,
    val workshops: List<Workshop>,
    val visitInProgress: Visit?,
)

/**
 * Prepares a visit: every active extinguisher gets its annual maintenance; those whose charge or hydraulic test is
 * due by the end of the visit's month are listed for it (decision 13: placeholder intervals until the NP 4413 rules
 * arrive); temporarily removed extinguishers, and those rejected and not left operational last time, are the forecast
 * of new ones.
 */
class PrepareVisitUseCase(
    private val getInstallation: GetInstallationUseCase,
    private val extinguishers: ExtinguisherRepository,
    private val visits: VisitRepository,
    private val dueDates: DueDates,
    private val clock: Clock,
) {
    operator fun invoke(installationId: UUID): VisitPreparation? {
        val installation = getInstallation(installationId) ?: return null
        val all = extinguishers.findByInstallation(installationId)
        val active = all.filter { it.status == RegistryStatus.ACTIVE }
        val today = clock.today()
        val endOfMonth = today.withDayOfMonth(today.lengthOfMonth())
        fun dueBy(date: LocalDate?, status: DueStatus) = status == DueStatus.OVERDUE || (date != null && !date.isAfter(endOfMonth))
        val charges = active.filter { dueDates.nextCharge(it, today).let { due -> dueBy(due.date, due.status) } }
            .map { PlannedExtinguisher(it, it.lastChargeOn ?: it.inServiceOn ?: it.manufacturedOn) }
        val hydraulicTests = active.filter { dueDates.nextHydraulicTest(it, today).let { due -> dueBy(due.date, due.status) } }
            .map { PlannedExtinguisher(it, it.lastHydraulicTestOn ?: it.manufacturedOn) }
        val previous = visits.previousRecords(active.map { it.id })
        val removed = all.filter { it.status == RegistryStatus.REMOVED }.map { PlannedExtinguisher(it, null) }
        val rejected = active.mapNotNull { e ->
            previous[e.id]?.takeIf { it.record.result == VisitResult.REJECTED && it.record.operationalOnSite == false }
                ?.let { PlannedExtinguisher(e, it.visitDate) }
        }
        return VisitPreparation(installation, active, charges, hydraulicTests, removed + rejected, visits.workshops(), visits.findInProgress(installationId))
    }
}

sealed interface OpenVisitResult {
    data class Opened(val visit: Visit) : OpenVisitResult
    data class AlreadyInProgress(val visit: Visit) : OpenVisitResult
    data object InvalidWorkshop : OpenVisitResult

    /** A visit date after today, or a visit ID already used by a visit of another installation. */
    data class InvalidRequest(val message: String) : OpenVisitResult
    data object NotFound : OpenVisitResult
}

/**
 * Opens a visit with the installation's active extinguishers, each planned for its annual maintenance and for the
 * charges and hydraulic tests the technician confirmed ([charges], [hydraulicTests]).
 *
 * A device that opened the visit offline sends its own [visitId] and [visitDate]: opening again with the same ID
 * returns that visit (the device may not have heard the first answer), and the date is kept unless it is after today.
 */
class OpenVisitUseCase(
    private val getInstallation: GetInstallationUseCase,
    private val extinguishers: ExtinguisherRepository,
    private val visits: VisitRepository,
    private val clock: Clock,
) {
    operator fun invoke(
        actorId: UUID,
        installationId: UUID,
        workshopId: UUID,
        contactsConfirmed: Boolean,
        charges: Set<UUID>,
        hydraulicTests: Set<UUID>,
        visitId: UUID? = null,
        visitDate: LocalDate? = null,
    ): OpenVisitResult {
        getInstallation(installationId) ?: return OpenVisitResult.NotFound
        visitId?.let { alreadyOpened(it, installationId) }?.let { return it }
        val today = clock.today()
        if (visitDate != null && visitDate.isAfter(today)) return OpenVisitResult.InvalidRequest("The visit date cannot be after today")
        visits.findInProgress(installationId)?.let { return OpenVisitResult.AlreadyInProgress(it) }
        if (visits.workshops().none { it.id == workshopId }) return OpenVisitResult.InvalidWorkshop
        val now = clock.instant()
        val visit = Visit(
            id = visitId ?: UUID.randomUUID(), installationId = installationId, status = VisitStatus.IN_PROGRESS, workshopId = workshopId,
            technicianId = actorId, openedAt = now, visitDate = visitDate ?: today, contactsConfirmed = contactsConfirmed,
            updatedAt = now, updatedBy = actorId,
        )
        val rows = extinguishers.findByInstallation(installationId).filter { it.status == RegistryStatus.ACTIVE }.mapIndexed { index, e ->
            val planned = buildSet {
                add(VisitOperation.ANNUAL_MAINTENANCE)
                if (e.id in charges) add(VisitOperation.CHARGE)
                if (e.id in hydraulicTests) add(VisitOperation.HYDRAULIC_TEST)
            }
            VisitExtinguisher(visit.id, e.id, index, addedOnSite = false, plannedOperations = planned, record = VisitRecord(operations = planned))
        }
        return try {
            visits.create(visit, rows)
            OpenVisitResult.Opened(visit)
        } catch (e: VisitInProgressException) {
            // The same device ID sent twice at once: the other request created it
            visitId?.let { alreadyOpened(it, installationId) }
                ?: visits.findInProgress(installationId)?.let { OpenVisitResult.AlreadyInProgress(it) }
                ?: throw e
        }
    }

    /** The visit with the device's [visitId], whatever its status now; refused if it belongs to another installation. */
    private fun alreadyOpened(visitId: UUID, installationId: UUID): OpenVisitResult? {
        val existing = visits.findById(visitId) ?: return null
        return if (existing.installationId == installationId) OpenVisitResult.Opened(existing)
        else OpenVisitResult.InvalidRequest("This visit ID belongs to another installation")
    }
}

/** A visit with everything its screens show. */
data class VisitDetails(
    val visit: Visit,
    val installation: InstallationDetails,
    val workshop: Workshop,
    val extinguishers: List<Pair<VisitExtinguisher, Extinguisher>>,
    val previous: Map<UUID, PreviousRecord>,
    val rejectionReasons: List<RejectionReason>,
    /** Corrections made after the visit was submitted, oldest first. */
    val corrections: List<VisitCorrection> = emptyList(),
) {
    /** What keeps the visit from concluding, per extinguisher. */
    val blockers: List<Triple<UUID, VisitBlockerKind, Int>>
        get() = extinguishers.flatMap { (row, _) -> row.record.blockers().map { (kind, count) -> Triple(row.extinguisherId, kind, count) } }
}

class GetVisitUseCase(
    private val visits: VisitRepository,
    private val getInstallation: GetInstallationUseCase,
    private val extinguishers: ExtinguisherRepository,
) {
    operator fun invoke(id: UUID): VisitDetails? {
        val visit = visits.findById(id) ?: return null
        val installation = getInstallation(visit.installationId) ?: return null
        val workshop = visits.workshops().firstOrNull { it.id == visit.workshopId } ?: return null
        val rows = visits.extinguishers(id).mapNotNull { row -> extinguishers.findById(row.extinguisherId)?.let { row to it } }
        // The reference values are those of the visit before this one
        val previous = if (visit.status == VisitStatus.IN_PROGRESS) visits.previousRecords(rows.map { it.first.extinguisherId }) else emptyMap()
        val corrections = if (visit.status == VisitStatus.IN_PROGRESS) emptyList() else visits.corrections(id)
        return VisitDetails(visit, installation, workshop, rows, previous, visits.rejectionReasons(), corrections)
    }
}

enum class VisitError {
    NOT_IN_PROGRESS,

    /** APV with a blocking rejection reason, a result together with a quick outcome, or an unknown reason. */
    INVALID_RECORD,

    /** The replacement is not another active extinguisher of the visit. */
    INVALID_REPLACEMENT,
    INCOMPLETE,
    MISSING_SIGNATURE,

    /** A signature is longer than allowed. */
    SIGNATURE_TOO_LONG,

    /** The chosen technician in charge or coordinator is not an active user of that profile with a saved signature. */
    INVALID_SIGNER,

    /** Validating or correcting a visit that is not awaiting validation. */
    NOT_SUBMITTED,

    /** A correction after submission without its reason. */
    MISSING_REASON,

    /** The record changed since the version the device based its save on. */
    CHANGED,
}

sealed interface VisitChangeResult {
    data object Changed : VisitChangeResult
    data class Invalid(val error: VisitError) : VisitChangeResult
    data object NotFound : VisitChangeResult
}

/**
 * Saves what was recorded for one extinguisher. A replacement is final: it links both extinguishers in the registry
 * at once, so the record cannot change afterwards.
 *
 * With [expectedVersion] (a device's `If-Match`): a save equal to the stored record changes nothing and succeeds (a
 * resend of one already applied), and otherwise the stored version must still be [expectedVersion]
 * ([VisitError.CHANGED]). Without it, the save goes through as it always did.
 */
class SaveVisitRecordUseCase(
    private val visits: VisitRepository,
    private val changeStatus: ChangeExtinguisherStatusUseCase,
    private val clock: Clock,
) {
    operator fun invoke(actorId: UUID, visitId: UUID, extinguisherId: UUID, record: VisitRecord, expectedVersion: Int? = null): VisitChangeResult =
        // Checks, replacement and save as one step per visit: two copies of one save cannot both pass the checks
        visits.withVisitLocked(visitId) { save(actorId, visitId, extinguisherId, record, expectedVersion) }

    private fun save(actorId: UUID, visitId: UUID, extinguisherId: UUID, record: VisitRecord, expectedVersion: Int?): VisitChangeResult {
        val visit = visits.findById(visitId) ?: return VisitChangeResult.NotFound
        val rows = visits.extinguishers(visitId)
        val row = rows.firstOrNull { it.extinguisherId == extinguisherId }
        val sent = record.cleaned().asStored()
        // Before any other check: a resend of a replacement, or of a save made before submitting, must not fail
        if (expectedVersion != null && row != null && row.record == sent) return VisitChangeResult.Changed
        if (visit.status != VisitStatus.IN_PROGRESS) return VisitChangeResult.Invalid(VisitError.NOT_IN_PROGRESS)
        row ?: return VisitChangeResult.NotFound
        if (expectedVersion != null && row.version != expectedVersion) return VisitChangeResult.Invalid(VisitError.CHANGED)
        if (row.record.outcome == QuickOutcome.REPLACED) return VisitChangeResult.Invalid(VisitError.INVALID_RECORD)
        if (!record.isConsistent(visits.rejectionReasons())) return VisitChangeResult.Invalid(VisitError.INVALID_RECORD)
        if (record.outcome == QuickOutcome.REPLACED) {
            val replacementId = record.replacedById!!
            if (replacementId == extinguisherId || rows.none { it.extinguisherId == replacementId }) {
                return VisitChangeResult.Invalid(VisitError.INVALID_REPLACEMENT)
            }
            if (changeStatus.replace(actorId, extinguisherId, replacementId) != ChangeStatusResult.Changed) {
                return VisitChangeResult.Invalid(VisitError.INVALID_REPLACEMENT)
            }
        }
        // The repository checks the version again in the write itself; if another write got there first and saved
        // exactly this record, this one is a repeat and succeeds
        if (!visits.saveRecord(visitId, extinguisherId, record.cleaned(), clock.instant(), actorId, expectedVersion)) {
            val now = visits.extinguishers(visitId).firstOrNull { it.extinguisherId == extinguisherId }
            return if (now?.record == sent) VisitChangeResult.Changed else VisitChangeResult.Invalid(VisitError.CHANGED)
        }
        return VisitChangeResult.Changed
    }
}

/** The record as it reads back from the database, whose measures keep two decimals. */
private fun VisitRecord.asStored() = copy(pressureBar = pressureBar?.let(::storedMeasure), finalWeightKg = finalWeightKg?.let(::storedMeasure))

/** False for APV with a blocking rejection reason, a result together with a quick outcome, or an unknown reason. */
private fun VisitRecord.isConsistent(catalog: List<RejectionReason>): Boolean {
    val reasons = catalog.associateBy { it.code }
    return (result == null || outcome == null) &&
        rejections.all { it.reasonCode in reasons } &&
        !(result == VisitResult.APPROVED && rejections.any { reasons[it.reasonCode]?.blocking == true }) &&
        (outcome == QuickOutcome.REPLACED) == (replacedById != null)
}

private fun VisitRecord.cleaned() = copy(
    powderBatch = cleanText(powderBatch),
    conditionsNote = cleanText(conditionsNote),
    replacedParts = cleanText(replacedParts),
    observations = cleanText(observations),
    rejections = rejections.map { it.copy(component = cleanText(it.component), description = cleanText(it.description)) },
    operationalOnSite = keptOperationalOnSite(result, operationalOnSite),
)

sealed interface AddToVisitResult {
    data object Added : AddToVisitResult
    data class Invalid(val error: ExtinguisherError) : AddToVisitResult

    /** Its serial number belongs to an extinguisher of another installation, which can be moved here instead. */
    data class InOtherInstallation(val extinguisher: Extinguisher, val installation: InstallationDetails) : AddToVisitResult
    data class VisitInvalid(val error: VisitError) : AddToVisitResult

    /** The device's extinguisher ID belongs to an extinguisher of another installation. */
    data object IdInUse : AddToVisitResult
    data object NotFound : AddToVisitResult
}

/**
 * Registers on site an extinguisher missing from the customer's registry (decision 23): it joins the registry and
 * this visit. Technicians may do it during a visit, unlike in the registry screens.
 *
 * A device sends the [id] it gave the extinguisher: sending it again adds nothing, and if an earlier send registered
 * it without adding it to the visit, it is added now.
 */
class AddExtinguisherToVisitUseCase(
    private val visits: VisitRepository,
    private val create: CreateExtinguisherUseCase,
    private val extinguishers: ExtinguisherRepository,
    private val getInstallation: GetInstallationUseCase,
    private val changeStatus: ChangeExtinguisherStatusUseCase,
) {
    operator fun invoke(actorId: UUID, visitId: UUID, input: ExtinguisherInput, id: UUID? = null): AddToVisitResult = try {
        // The check that the ID is not in the visit yet and the inserts run as one step per visit
        visits.withVisitLocked(visitId) { add(actorId, visitId, input, id) }
    } catch (e: DuplicateKeyException) {
        // Another copy of this add inserted it first (its transaction rolled back this one): a repeat succeeds
        if (id != null && visits.extinguishers(visitId).any { it.extinguisherId == id }) AddToVisitResult.Added else throw e
    }

    private fun add(actorId: UUID, visitId: UUID, input: ExtinguisherInput, id: UUID?): AddToVisitResult {
        val visit = visits.findById(visitId) ?: return AddToVisitResult.NotFound
        if (id != null && visits.extinguishers(visitId).any { it.extinguisherId == id }) return AddToVisitResult.Added
        if (visit.status != VisitStatus.IN_PROGRESS) return AddToVisitResult.VisitInvalid(VisitError.NOT_IN_PROGRESS)
        id?.let { extinguishers.findById(it) }?.let { existing ->
            if (existing.installationId != visit.installationId) return AddToVisitResult.IdInUse
            visits.addExtinguisher(newRow(visit, existing.id))
            return AddToVisitResult.Added
        }
        return when (val result = create(actorId, visit.installationId, input, id)) {
            is SaveExtinguisherResult.Saved -> {
                visits.addExtinguisher(newRow(visit, result.extinguisher.id))
                AddToVisitResult.Added
            }
            is SaveExtinguisherResult.Invalid -> elsewhere(visit, input, result.error) ?: AddToVisitResult.Invalid(result.error)
            SaveExtinguisherResult.NotFound -> AddToVisitResult.NotFound
        }
    }

    private fun elsewhere(visit: Visit, input: ExtinguisherInput, error: ExtinguisherError): AddToVisitResult? {
        if (error != ExtinguisherError.SERIAL_NUMBER_IN_USE) return null
        val serial = input.serialNumber?.trim() ?: return null
        val existing = extinguishers.findBySerialNumber(serial)?.takeIf { it.status.inService && it.installationId != visit.installationId } ?: return null
        val installation = getInstallation(existing.installationId) ?: return null
        return AddToVisitResult.InOtherInstallation(existing, installation)
    }

    private fun newRow(visit: Visit, extinguisherId: UUID): VisitExtinguisher {
        val order = (visits.extinguishers(visit.id).maxOfOrNull { it.sortOrder } ?: -1) + 1
        val planned = setOf(VisitOperation.ANNUAL_MAINTENANCE)
        return VisitExtinguisher(visit.id, extinguisherId, order, addedOnSite = true, plannedOperations = planned, record = VisitRecord(operations = planned))
    }

    /** Transfers [extinguisherId] from its installation into the visit's ("Mover para aqui"), and adds it to the visit. */
    fun move(actorId: UUID, visitId: UUID, extinguisherId: UUID): AddToVisitResult {
        val visit = visits.findById(visitId) ?: return AddToVisitResult.NotFound
        if (visit.status != VisitStatus.IN_PROGRESS) return AddToVisitResult.VisitInvalid(VisitError.NOT_IN_PROGRESS)
        if (visits.extinguishers(visitId).any { it.extinguisherId == extinguisherId }) return AddToVisitResult.Added
        return when (val result = changeStatus.transfer(actorId, extinguisherId, visit.installationId)) {
            ChangeStatusResult.Changed -> {
                visits.addExtinguisher(newRow(visit, extinguisherId))
                AddToVisitResult.Added
            }
            is ChangeStatusResult.Invalid -> AddToVisitResult.Invalid(result.error)
            ChangeStatusResult.NotFound -> AddToVisitResult.NotFound
        }
    }
}

/**
 * What a technician sends to conclude a visit. A [technicianSignature] left out is their saved one. The coordinator's
 * on-site signature and name come only from app versions that predate choosing the coordinator ([coordinatorId]).
 */
data class VisitSubmission(
    val technicianSignature: String?,
    val customerSignature: String,
    val customerName: String,
    val coordinatorSignature: String? = null,
    val coordinatorName: String? = null,
    val technicianInChargeId: UUID? = null,
    val coordinatorId: UUID? = null,
)

/**
 * Concludes a visit on site with its signatures (REQUIREMENTS section 7.7) and submits it for validation. The registry
 * follows only once the visit is validated ([ValidateVisitUseCase]). The chosen technician in charge and coordinator
 * must be able to sign as such now; what the report prints of them is read when the visit is validated.
 */
class SubmitVisitUseCase(
    private val getVisit: GetVisitUseCase,
    private val visits: VisitRepository,
    private val users: UserRepository,
    private val clock: Clock,
) {
    operator fun invoke(actorId: UUID, visitId: UUID, submission: VisitSubmission): VisitChangeResult {
        val details = getVisit(visitId) ?: return VisitChangeResult.NotFound
        val visit = details.visit
        val sentTechnician = submission.technicianSignature.clean()
        val sent = VisitSignatures(
            technician = sentTechnician.orEmpty(), coordinator = submission.coordinatorSignature.clean(),
            coordinatorName = submission.coordinatorName.clean(), customer = submission.customerSignature.trim(),
            customerName = submission.customerName.trim(),
        )
        if (visit.status != VisitStatus.IN_PROGRESS) {
            // A resend of this same submission (the device did not hear back) succeeds and changes nothing. One that
            // left the technician's signature out matches whatever saved signature was used.
            val stored = visit.signatures
            val same = stored != null && sent.copy(technician = sentTechnician ?: stored.technician) == stored &&
                visit.technicianInChargeId == submission.technicianInChargeId && visit.coordinatorId == submission.coordinatorId
            return if (same) VisitChangeResult.Changed else VisitChangeResult.Invalid(VisitError.NOT_IN_PROGRESS)
        }
        if (details.blockers.isNotEmpty()) return VisitChangeResult.Invalid(VisitError.INCOMPLETE)
        val cleaned = sent.copy(technician = sentTechnician ?: users.findById(actorId)?.signature.clean().orEmpty())
        if (cleaned.technician.isEmpty() || cleaned.customer.isEmpty() || cleaned.customerName.isEmpty()) {
            return VisitChangeResult.Invalid(VisitError.MISSING_SIGNATURE)
        }
        if (listOf(cleaned.technician, cleaned.coordinator.orEmpty(), cleaned.customer).any { it.length > MAX_SIGNATURE_LENGTH }) {
            return VisitChangeResult.Invalid(VisitError.SIGNATURE_TOO_LONG)
        }
        if (!canSign(submission.technicianInChargeId, Role.TECHNICIAN_IN_CHARGE) || !canSign(submission.coordinatorId, Role.COORDINATOR_TECHNICIAN)) {
            return VisitChangeResult.Invalid(VisitError.INVALID_SIGNER)
        }
        val now = clock.instant()
        visits.update(
            visit.copy(
                status = VisitStatus.SUBMITTED, submittedAt = now, submittedBy = actorId, signatures = cleaned,
                technicianInChargeId = submission.technicianInChargeId, coordinatorId = submission.coordinatorId,
                updatedAt = now, updatedBy = actorId,
            ),
        )
        return VisitChangeResult.Changed
    }

    // No one chosen leaves that line of the report blank
    private fun canSign(userId: UUID?, role: Role) = userId == null || users.findById(userId)?.canSignAs(role) == true
}

/** The visits awaiting validation, oldest submission first, with what their list shows. */
class ListVisitsAwaitingValidationUseCase(private val visits: VisitRepository, private val getVisit: GetVisitUseCase) {
    operator fun invoke(): List<VisitDetails> = visits.findSubmitted().mapNotNull { getVisit(it.id) }
}

/**
 * A coordinator's or an administrator's correction of one extinguisher's record in a submitted visit, before validating
 * it (REQUIREMENTS sections 3.2 and 9): the reason is required and kept with who, when, and the record as it was. The
 * corrected record must be complete, as on site. Replacements changed the registry when they were recorded, so a
 * correction can neither make nor undo one.
 */
class CorrectVisitRecordUseCase(private val visits: VisitRepository, private val clock: Clock) {
    operator fun invoke(actorId: UUID, visitId: UUID, extinguisherId: UUID, record: VisitRecord, reason: String): VisitChangeResult {
        val visit = visits.findById(visitId) ?: return VisitChangeResult.NotFound
        if (visit.status != VisitStatus.SUBMITTED) return VisitChangeResult.Invalid(VisitError.NOT_SUBMITTED)
        val row = visits.extinguishers(visitId).firstOrNull { it.extinguisherId == extinguisherId } ?: return VisitChangeResult.NotFound
        val cleanedReason = reason.trim()
        if (cleanedReason.isEmpty()) return VisitChangeResult.Invalid(VisitError.MISSING_REASON)
        val replacement = row.record.outcome == QuickOutcome.REPLACED || record.outcome == QuickOutcome.REPLACED
        if (replacement || !record.isConsistent(visits.rejectionReasons())) return VisitChangeResult.Invalid(VisitError.INVALID_RECORD)
        val corrected = record.cleaned()
        if (corrected.blockers().isNotEmpty()) return VisitChangeResult.Invalid(VisitError.INCOMPLETE)
        if (corrected == row.record) return VisitChangeResult.Changed
        visits.correctRecord(VisitCorrection(UUID.randomUUID(), visitId, extinguisherId, cleanedReason, clock.instant(), actorId, previous = row.record), corrected)
        return VisitChangeResult.Changed
    }
}

/**
 * Validates a submitted visit (REQUIREMENTS sections 5.1 and 13). The registry follows it: the installation's last
 * maintenance becomes the visit's date; charges and hydraulic tests set the extinguishers' dates (as recorded, or the
 * visit's date); extinguishers taken to the workshop are removed from service. Nothing in the visit can change afterwards.
 * The report is numbered and frozen in the same transaction, so a visit is validated with its report or not at all;
 * [afterValidation] (drawing and storing the PDF) runs once that has committed, and its failure never undoes it.
 */
class ValidateVisitUseCase(
    private val getVisit: GetVisitUseCase,
    private val visits: VisitRepository,
    private val installations: InstallationRepository,
    private val extinguishers: ExtinguisherRepository,
    private val changeStatus: ChangeExtinguisherStatusUseCase,
    private val clock: Clock,
    private val transactor: Transactor,
    private val issueReport: IssueReportUseCase,
    private val afterValidation: (VisitReport) -> Unit = {},
) {
    operator fun invoke(actorId: UUID, visitId: UUID): VisitChangeResult {
        val first = getVisit(visitId) ?: return VisitChangeResult.NotFound
        if (first.visit.status != VisitStatus.SUBMITTED) return VisitChangeResult.Invalid(VisitError.NOT_SUBMITTED)
        val now = clock.instant()
        val report = transactor.inTransaction {
            // With the visit locked, a second validation of the same visit waits here and then finds it already validated
            visits.withVisitLocked(visitId) {
                val details = getVisit(visitId) ?: return@withVisitLocked null
                val visit = details.visit
                if (visit.status != VisitStatus.SUBMITTED) return@withVisitLocked null
                details.extinguishers.forEach { (row, extinguisher) -> applyToRegistry(actorId, visit, row.record, extinguisher, now) }
                val installation = details.installation.installation
                if (installation.lastMaintenanceOn == null || installation.lastMaintenanceOn.isBefore(visit.visitDate)) {
                    installations.update(installation.copy(lastMaintenanceOn = visit.visitDate, audit = installation.audit.copy(updatedAt = now, updatedBy = actorId)))
                }
                visits.update(visit.copy(status = VisitStatus.VALIDATED, validatedAt = now, validatedBy = actorId, updatedAt = now, updatedBy = actorId))
                issueReport(details, actorId)
            }
        } ?: return VisitChangeResult.Invalid(VisitError.NOT_SUBMITTED)
        try {
            afterValidation(report)
        } catch (e: Exception) {
            // The visit is validated and its report numbered; the PDF is rebuilt when it is first opened
            log.error("Report ${report.number.display} of visit $visitId was issued but its file was not prepared", e)
        }
        return VisitChangeResult.Changed
    }

    private fun applyToRegistry(actorId: UUID, visit: Visit, record: VisitRecord, extinguisher: Extinguisher, now: java.time.Instant) {
        if (record.outcome == QuickOutcome.REMOVED_TO_WORKSHOP) {
            if (extinguisher.status == RegistryStatus.ACTIVE) {
                changeStatus.remove(actorId, extinguisher.id, "Retirado para oficina na manutenção de ${visit.visitDate.format(PT_DATE)}")
            }
            return
        }
        if (record.result == null) return
        val charged = record.lastChargeOn ?: visit.visitDate.takeIf { VisitOperation.CHARGE in record.operations || VisitOperation.RECHARGE in record.operations }
        val tested = record.lastHydraulicTestOn ?: visit.visitDate.takeIf { VisitOperation.HYDRAULIC_TEST in record.operations }
        val updated = extinguisher.copy(
            lastChargeOn = charged ?: extinguisher.lastChargeOn,
            lastHydraulicTestOn = tested ?: extinguisher.lastHydraulicTestOn,
        )
        if (updated != extinguisher) extinguishers.update(updated.copy(audit = extinguisher.audit.copy(updatedAt = now, updatedBy = actorId)))
    }

    private companion object {
        val PT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val log = LoggerFactory.getLogger(ValidateVisitUseCase::class.java)
    }
}

private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** One validated visit of an extinguisher, with its installation and the corrections made to its record there. */
data class ExtinguisherHistoryEntry(
    val visit: Visit,
    val row: VisitExtinguisher,
    val installation: InstallationDetails,
    val corrections: List<VisitCorrection>,
)

/** The history of an extinguisher (REQUIREMENTS section 9): its validated visits only, newest first. */
class ExtinguisherHistoryUseCase(
    private val visits: VisitRepository,
    private val getInstallation: GetInstallationUseCase,
) {
    operator fun invoke(extinguisherId: UUID): List<ExtinguisherHistoryEntry> =
        visits.validatedVisitsOf(extinguisherId).mapNotNull { (visit, row) ->
            val installation = getInstallation(visit.installationId) ?: return@mapNotNull null
            ExtinguisherHistoryEntry(
                visit = visit,
                row = row,
                installation = installation,
                corrections = visits.corrections(visit.id).filter { it.extinguisherId == extinguisherId },
            )
        }
}
