package com.ricardofrango.firebook.visits.domain

import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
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
import kotlin.time.Instant

data class Workshop(val id: String, val kind: WorkshopKind, val name: String, val address: String?, val licensePlate: String?)

data class VisitInstallation(val id: String, val name: String, val customerId: String, val customerName: String, val customerNumber: String)

data class VisitContact(val name: String, val role: String?, val phone: String?)

/** An extinguisher in a preparation list, with the date that put it there. */
data class PlannedExtinguisher(val id: String, val number: String, val lastOn: CalendarDate?)

/** What a visit will involve (REQUIREMENTS section 6.1): totals by operation, not summed. */
data class VisitPreparation(
    val installation: VisitInstallation,
    val extinguisherCount: Int,
    val annualMaintenance: List<PlannedExtinguisher>,
    val charges: List<PlannedExtinguisher>,
    val hydraulicTests: List<PlannedExtinguisher>,
    val newForecast: List<PlannedExtinguisher>,
    val workshops: List<Workshop>,
    val contacts: List<VisitContact>,
    val visitInProgressId: String?,
)

data class RejectionReason(val code: String, val name: String, val component: String?, val blocking: Boolean)

data class Rejection(val reasonCode: String, val component: String? = null, val description: String? = null, val action: RecommendedAction? = null)

/** What one extinguisher recorded in a visit. */
data class VisitRecord(
    val pressureBar: Double? = null,
    val finalWeightKg: Double? = null,
    val powderBatch: String? = null,
    val lastHydraulicTestOn: CalendarDate? = null,
    val lastChargeOn: CalendarDate? = null,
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
    val replacedById: String? = null,
)

/** What the extinguisher got in the previous visit, shown as a reference. */
data class PreviousRecord(val visitDate: CalendarDate, val result: VisitResult?, val pressureBar: Double?, val finalWeightKg: Double?, val powderBatch: String?)

data class VisitExtinguisher(
    val id: String,
    val number: String,
    val serialNumber: String?,
    val brand: String?,
    val agent: ExtinguisherAgent,
    val agentDescription: String?,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val locationDetail: String?,
    val registryLastHydraulicTestOn: CalendarDate?,
    val registryLastChargeOn: CalendarDate?,
    val addedOnSite: Boolean,
    val plannedOperations: Set<VisitOperation>,
    val status: VisitExtinguisherStatus,
    val record: VisitRecord,
    val previous: PreviousRecord?,
    val updatedAt: Instant?,
)

data class VisitBlocker(val extinguisherId: String, val kind: VisitBlockerKind, val count: Int)

/** A change a coordinator made to an extinguisher's record after the visit was submitted, with its reason. */
data class VisitCorrection(val extinguisherId: String, val extinguisherNumber: String, val reason: String, val correctedAt: Instant, val correctedBy: UserRef)

/** A correction made to a visit's record, as the extinguisher's history shows it. */
data class HistoryCorrection(val reason: String, val correctedAt: Instant, val correctedBy: UserRef)

/** One validated visit an extinguisher took part in (REQUIREMENTS section 9). */
data class ExtinguisherHistoryItem(
    val visitId: String,
    val visitDate: CalendarDate,
    val installation: VisitInstallation,
    val technician: UserRef,
    val status: VisitExtinguisherStatus,
    val record: VisitRecord,
    val corrections: List<HistoryCorrection>,
    /** The report of the visit, such as `PROV 2026/0001`. Network-only: not kept in the offline package. */
    val reportNumber: String? = null,
)

/** A visit in the list of those awaiting validation. [notVerified]: not found, inaccessible, taken to the workshop, or replaced. */
data class VisitSummary(
    val id: String,
    val installation: VisitInstallation,
    val technician: UserRef,
    val visitDate: CalendarDate,
    val submittedAt: Instant,
    val extinguisherCount: Int,
    val approved: Int,
    val rejected: Int,
    val notVerified: Int,
    val corrections: Int,
)

/**
 * The maintenance report issued when a visit is validated. [number] reads like `PROV 2026/0001`; [issuedAt] is an ISO
 * instant and [visitDate] an ISO date, both formatted by the screens. [fileName] is what the PDF is saved as.
 */
data class Report(
    val visitId: String,
    val number: String,
    val provisional: Boolean,
    val issuedAt: String,
    val issuedByName: String,
    val visitDate: String,
    val fileName: String,
    val approved: Int,
    val rejected: Int,
)

/** A maintenance visit (REQUIREMENTS section 7). */
data class Visit(
    val id: String,
    val installation: VisitInstallation,
    val status: VisitStatus,
    val workshop: Workshop,
    val technician: UserRef,
    val openedAt: Instant,
    val visitDate: CalendarDate,
    val submittedAt: Instant?,
    val extinguishers: List<VisitExtinguisher>,
    val blockers: List<VisitBlocker>,
    val rejectionReasons: List<RejectionReason>,
    val validatedAt: Instant? = null,
    val validatedBy: UserRef? = null,
    /**
     * Who submitted the visit, whose signature [VisitSignatures.technician] is; it can be someone other than
     * [technician], who opened it. Null before then, or when not known.
     */
    val submittedBy: UserRef? = null,
    /** Set once the visit is submitted. */
    val signatures: VisitSignatures? = null,
    /** Chosen to sign as technician in charge when the visit was submitted; null when no one was (or before then). */
    val technicianInCharge: VisitSigner? = null,
    /** As [technicianInCharge], for the coordinator. */
    val coordinator: VisitSigner? = null,
    /** Corrections made after the visit was submitted, oldest first. */
    val corrections: List<VisitCorrection> = emptyList(),
    /** Set once the visit is validated. Network-only: not kept in the offline package, so null when read from the device. */
    val report: Report? = null,
) {
    /** Extinguishers with a result or a quick outcome. */
    val verifiedCount: Int get() = extinguishers.count { !it.status.pending }

    /** Verifications left unanswered on extinguishers that have a result. */
    val missingChecks: Int get() = blockers.filter { it.kind == VisitBlockerKind.MISSING_CHECKS }.sumOf { it.count }
}

/** Signatures as SVG path data, drawn in a [SIGNATURE_WIDTH]×[SIGNATURE_HEIGHT] box. */
data class VisitSignatures(
    val technician: String,
    val coordinator: String?,
    val coordinatorName: String?,
    val customer: String,
    val customerName: String,
) {
    companion object {
        const val SIGNATURE_WIDTH = 600f
        const val SIGNATURE_HEIGHT = 200f
    }
}

/**
 * What concluding a visit sends: the maintenance technician's signature (drawn, or their saved one when
 * [savedTechnicianSignature]: the server then uses the saved one), the customer's signature and name, and who was
 * chosen to sign as technician in charge and as coordinator (null when no one could be).
 */
data class VisitSubmission(
    val technicianSignature: String,
    val savedTechnicianSignature: Boolean,
    val customerSignature: String,
    val customerName: String,
    val technicianInChargeId: String? = null,
    val coordinatorId: String? = null,
)

/** An active user with a saved signature (SVG path data), offered to sign a visit as technician in charge or coordinator. */
data class Signer(val id: String, val name: String, val signature: String)

/** A user chosen to sign a visit, with their saved signature (SVG path data) if they have one. */
data class VisitSigner(val id: String, val name: String, val signature: String?)

/** Who can be chosen when concluding a visit; a person holding both profiles is in both lists. */
data class Signers(val techniciansInCharge: List<Signer>, val coordinators: List<Signer>)

/** An extinguisher registered on site, from the "Adicionar extintor" sheet. */
data class NewVisitExtinguisher(
    val number: String,
    val serialNumber: String?,
    val agent: ExtinguisherAgent,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val floor: String?,
    val locationDetail: String?,
)

/** The extinguisher found in another installation when adding one on site ("Extintor de outra instalação"). */
data class ExtinguisherElsewhere(
    val extinguisherId: String,
    val number: String,
    val agent: ExtinguisherAgent,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val installationName: String,
    val customerName: String,
    val city: String?,
)

enum class VisitError {
    NO_CONNECTION,

    /** Another visit is already in progress for the installation. */
    VISIT_IN_PROGRESS,

    /** Submitted already: nothing can change. */
    NOT_IN_PROGRESS,

    /** What was recorded contradicts itself (APV with a blocking reason). */
    INVALID_RECORD,
    INVALID_REPLACEMENT,
    INCOMPLETE,
    MISSING_SIGNATURE,

    /** The chosen technician in charge or coordinator can no longer sign (deactivated, or no saved signature). */
    INVALID_SIGNER,

    /** Validated already, or not submitted yet: it cannot be corrected or validated. */
    NOT_SUBMITTED,

    /** A correction after submission without its reason. */
    MISSING_REASON,
    NUMBER_IN_USE,

    /** An extinguisher added to the visit has a serial number the installation already has. */
    SERIAL_NUMBER_IN_USE,
    MISSING_NUMBER,

    /**
     * Offline: the visit has changes on this device, not sent yet, made by another technician. They are sent only when
     * that technician signs in again, so this user cannot change the visit meanwhile.
     */
    OTHER_TECHNICIAN,

    /**
     * Offline: the app cannot tell who is signed in, so a change could not be kept under its technician; nothing is
     * saved on the device.
     */
    USER_UNKNOWN,
    NOT_FOUND,
    UNEXPECTED,
}

sealed interface VisitChangeResult {
    data class Changed(val visit: Visit) : VisitChangeResult
    data class Failed(val error: VisitError) : VisitChangeResult
}

sealed interface AddToVisitResult {
    data class Added(val visit: Visit) : AddToVisitResult
    data class Elsewhere(val extinguisher: ExtinguisherElsewhere) : AddToVisitResult
    data class Failed(val error: VisitError) : AddToVisitResult
}
