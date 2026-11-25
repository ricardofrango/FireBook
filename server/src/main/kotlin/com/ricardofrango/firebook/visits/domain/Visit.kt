package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.ConditionCode
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.RecommendedAction
import com.ricardofrango.firebook.visits.VisitBlockerKind
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class Workshop(val id: UUID, val kind: WorkshopKind, val name: String, val address: String?, val licensePlate: String?)

data class RejectionReason(val code: String, val name: String, val component: String?, val blocking: Boolean)

/** Signatures as SVG path data. The coordinator's is optional on site (to confirm with the client). */
data class VisitSignatures(
    val technician: String,
    val coordinator: String?,
    val coordinatorName: String?,
    val customer: String,
    val customerName: String,
)

/** A maintenance visit to an installation (REQUIREMENTS section 7). */
data class Visit(
    val id: UUID,
    val installationId: UUID,
    val status: VisitStatus,
    val workshopId: UUID,
    val technicianId: UUID,
    val openedAt: Instant,
    val visitDate: LocalDate,
    val contactsConfirmed: Boolean,
    val submittedAt: Instant? = null,
    val submittedBy: UUID? = null,
    val signatures: VisitSignatures? = null,
    val validatedAt: Instant? = null,
    val validatedBy: UUID? = null,
    val updatedAt: Instant,
    val updatedBy: UUID,
)

data class Rejection(val reasonCode: String, val component: String?, val description: String?, val action: RecommendedAction?)

/** What was recorded for one extinguisher in a visit. */
data class VisitRecord(
    val pressureBar: Double? = null,
    val finalWeightKg: Double? = null,
    val powderBatch: String? = null,
    val lastHydraulicTestOn: LocalDate? = null,
    val lastChargeOn: LocalDate? = null,
    val checks: Map<CheckCode, CheckValue> = emptyMap(),
    val conditions: Map<ConditionCode, CheckValue> = emptyMap(),
    val conditionsNote: String? = null,
    val operations: Set<VisitOperation> = emptySet(),
    val replacedParts: String? = null,
    val observations: String? = null,
    val result: VisitResult? = null,
    val rejections: List<Rejection> = emptyList(),
    val operationalOnSite: Boolean? = null,
    val outcome: QuickOutcome? = null,
    val replacedById: UUID? = null,
) {
    /** The extinguisher's state in the visit (REQUIREMENTS section 7.6). */
    val status: VisitExtinguisherStatus
        get() = when {
            outcome == QuickOutcome.NOT_FOUND -> VisitExtinguisherStatus.NOT_FOUND
            outcome == QuickOutcome.INACCESSIBLE -> VisitExtinguisherStatus.INACCESSIBLE
            outcome == QuickOutcome.REMOVED_TO_WORKSHOP -> VisitExtinguisherStatus.REMOVED_TO_WORKSHOP
            outcome == QuickOutcome.REPLACED -> VisitExtinguisherStatus.REPLACED
            result == VisitResult.APPROVED -> VisitExtinguisherStatus.APPROVED
            result == VisitResult.REJECTED -> VisitExtinguisherStatus.REJECTED
            // The operations come pre-filled from the plan, so they alone do not make it verified
            copy(operations = emptySet()) == VisitRecord() -> VisitExtinguisherStatus.PLANNED
            else -> VisitExtinguisherStatus.VERIFIED
        }

    /** What still keeps this extinguisher from letting the visit conclude, with how many verifications are missing. */
    fun blockers(): List<Pair<VisitBlockerKind, Int>> = buildList {
        if (outcome != null) return@buildList
        if (result == null) {
            add(VisitBlockerKind.UNVERIFIED to 1)
            return@buildList
        }
        val missing = CheckCode.entries.count { it !in checks }
        if (missing > 0) add(VisitBlockerKind.MISSING_CHECKS to missing)
        if (result == VisitResult.REJECTED && rejections.isEmpty()) add(VisitBlockerKind.MISSING_REJECTION_REASON to 1)
        if (conditions.any { (code, value) -> code.isNonConforming(value) } && conditionsNote.isNullOrBlank()) {
            add(VisitBlockerKind.MISSING_CONDITIONS_NOTE to 1)
        }
    }
}

/** An extinguisher in a visit. */
data class VisitExtinguisher(
    val visitId: UUID,
    val extinguisherId: UUID,
    val sortOrder: Int,
    val addedOnSite: Boolean,
    val plannedOperations: Set<VisitOperation>,
    val record: VisitRecord,
    val updatedAt: Instant? = null,
    val updatedBy: UUID? = null,
)

/** A change to an extinguisher's record after the visit was submitted (REQUIREMENTS section 9). [previous] is the record before it. */
data class VisitCorrection(
    val id: UUID,
    val visitId: UUID,
    val extinguisherId: UUID,
    val reason: String,
    val correctedAt: Instant,
    val correctedBy: UUID,
    val previous: VisitRecord,
)

/** The values an extinguisher got in the last validated visit, shown as a reference in the next one. */
data class PreviousRecord(val visitDate: LocalDate, val record: VisitRecord)

interface VisitRepository {
    fun workshops(): List<Workshop>

    fun rejectionReasons(): List<RejectionReason>

    fun findById(id: UUID): Visit?

    fun findInProgress(installationId: UUID): Visit?

    /** The visits awaiting validation, oldest submission first. */
    fun findSubmitted(): List<Visit>

    fun countSubmitted(): Int

    /** The extinguishers of [visitId], in their order. */
    fun extinguishers(visitId: UUID): List<VisitExtinguisher>

    /** The validated visits an extinguisher took part in, newest first, with what it recorded in each. */
    fun validatedVisitsOf(extinguisherId: UUID): List<Pair<Visit, VisitExtinguisher>>

    /** For each of [extinguisherIds], what it got in its latest validated visit. */
    fun previousRecords(extinguisherIds: Collection<UUID>): Map<UUID, PreviousRecord>

    /** Saves a new visit with its extinguishers. @throws VisitInProgressException if the installation already has one. */
    fun create(visit: Visit, extinguishers: List<VisitExtinguisher>)

    fun addExtinguisher(extinguisher: VisitExtinguisher)

    fun saveRecord(visitId: UUID, extinguisherId: UUID, record: VisitRecord, at: Instant, by: UUID)

    /** Replaces an extinguisher's record in a submitted visit, keeping [correction] in its history. */
    fun correctRecord(correction: VisitCorrection, record: VisitRecord)

    /** The corrections of [visitId], oldest first. */
    fun corrections(visitId: UUID): List<VisitCorrection>

    fun update(visit: Visit)
}

/** Another visit was opened for the installation at the same time. */
class VisitInProgressException : RuntimeException()
