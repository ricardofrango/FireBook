package com.ricardofrango.firebook.visits.api

import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.users.api.SignersResponse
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
import kotlinx.serialization.Serializable

@Serializable
data class WorkshopDto(val id: String, val kind: WorkshopKind, val name: String, val address: String? = null, val licensePlate: String? = null)

/** A rejection reason of the catalog (REQUIREMENTS section 7.5.1). [blocking] reasons make APV unavailable. */
@Serializable
data class RejectionReasonDto(val code: String, val name: String, val component: String? = null, val blocking: Boolean = true)

/** A contact to confirm when opening a visit. */
@Serializable
data class VisitContactDto(val name: String, val role: String? = null, val phone: String? = null)

/** The installation of a visit. */
@Serializable
data class VisitInstallationDto(val id: String, val name: String, val customerId: String, val customerName: String, val customerNumber: String)

/** An extinguisher in a preparation list, with the date that put it there ("Carregamento: último em 03/2021"). */
@Serializable
data class PlannedExtinguisherDto(val id: String, val number: String, val lastOn: String? = null)

/**
 * `GET /installations/{id}/visit-preparation` (REQUIREMENTS section 6.1): totals by operation, not summed, the
 * workshops and contacts for opening, and the visit already in progress, if any.
 */
@Serializable
data class VisitPreparationResponse(
    val installation: VisitInstallationDto,
    val extinguisherCount: Int,
    val annualMaintenance: List<PlannedExtinguisherDto>,
    val charges: List<PlannedExtinguisherDto>,
    val hydraulicTests: List<PlannedExtinguisherDto>,
    /** Extinguishers likely to need a new one: out of service, or rejected and not operational last time. */
    val newForecast: List<PlannedExtinguisherDto>,
    val workshops: List<WorkshopDto>,
    val contacts: List<VisitContactDto>,
    val visitInProgressId: String? = null,
)

/**
 * `POST /installations/{id}/visits`. [charges] and [hydraulicTests] are the confirmed or corrected forecasts.
 * [visitId] is the ID the device gave the visit (opening again with it returns the same visit), and [visitDate] the ISO
 * date it was opened on the device (not after today); without them the server picks both.
 */
@Serializable
data class OpenVisitRequest(
    val workshopId: String,
    val contactsConfirmed: Boolean,
    val charges: List<String> = emptyList(),
    val hydraulicTests: List<String> = emptyList(),
    val visitId: String? = null,
    val visitDate: String? = null,
)

@Serializable
data class RejectionDto(
    val reasonCode: String,
    val component: String? = null,
    val description: String? = null,
    val action: RecommendedAction? = null,
)

/** What one extinguisher recorded in a visit; also the body of `PUT /visits/{id}/extinguishers/{extinguisherId}`. */
@Serializable
data class VisitRecordDto(
    val pressureBar: Double? = null,
    val finalWeightKg: Double? = null,
    val powderBatch: String? = null,
    /** ISO dates, as recorded in this visit; they update the registry when the visit is validated. */
    val lastHydraulicTestOn: String? = null,
    val lastChargeOn: String? = null,
    val checks: Map<CheckCode, CheckValue> = emptyMap(),
    val conditions: Map<ConditionCode, CheckValue> = emptyMap(),
    val conditionsNote: String? = null,
    val operations: Set<VisitOperation> = emptySet(),
    val replacedParts: String? = null,
    val observations: String? = null,
    val result: VisitResult? = null,
    val rejections: List<RejectionDto> = emptyList(),
    val operationalOnSite: Boolean? = null,
    val outcome: QuickOutcome? = null,
    /** With [QuickOutcome.REPLACED]: the extinguisher of the visit that replaces this one. */
    val replacedById: String? = null,
)

/** The values of the last validated visit, shown as a reference ("Anterior: 9,8 kg · 14/09/2025"). */
@Serializable
data class PreviousRecordDto(
    val visitDate: String,
    val result: VisitResult? = null,
    val pressureBar: Double? = null,
    val finalWeightKg: Double? = null,
    val powderBatch: String? = null,
)

@Serializable
data class VisitExtinguisherDto(
    val id: String,
    val number: String,
    val serialNumber: String? = null,
    val brand: String? = null,
    val agent: ExtinguisherAgent,
    val agentDescription: String? = null,
    val capacity: Double? = null,
    val capacityUnit: CapacityUnit? = null,
    val building: String? = null,
    val block: String? = null,
    val floor: String? = null,
    val zone: String? = null,
    val locationDetail: String? = null,
    /** From the registry, before this visit. */
    val registryLastHydraulicTestOn: String? = null,
    val registryLastChargeOn: String? = null,
    /** Registered on site during this visit. */
    val addedOnSite: Boolean = false,
    val plannedOperations: Set<VisitOperation> = emptySet(),
    val status: VisitExtinguisherStatus,
    val record: VisitRecordDto,
    val previous: PreviousRecordDto? = null,
    val updatedAt: String? = null,
    /** Goes up by one on each change of [record]; send it as `If-Match` to save only over this version. */
    val version: Int = 0,
)

@Serializable
data class VisitBlockerDto(val extinguisherId: String, val kind: VisitBlockerKind, val count: Int = 1)

@Serializable
data class VisitSignaturesDto(
    /**
     * Each signature is SVG path data ("M10 20 L12 22 ..."), drawn in a 600×200 box. On submit the technician's may be
     * left out to use their saved signature; a submitted visit always has it.
     */
    val technician: String? = null,
    /** Signed on site by visits concluded before the coordinator was chosen ([SubmitVisitRequest.coordinatorId]). */
    val coordinator: String? = null,
    val coordinatorName: String? = null,
    val customer: String,
    val customerName: String,
)

/** A user chosen to sign a visit, with their saved signature (SVG path data) if they have one. */
@Serializable
data class VisitSignerDto(
    val id: String,
    val name: String,
    val signature: String? = null,
)

/** A change a coordinator made to an extinguisher's record after the visit was submitted, with its reason. */
@Serializable
data class VisitCorrectionDto(
    val extinguisherId: String,
    val extinguisherNumber: String,
    val reason: String,
    val correctedAt: String,
    val correctedBy: UserRefDto,
)

/** A maintenance visit with its extinguishers, what still blocks concluding it, and the rejection reasons to pick. */
@Serializable
data class VisitResponse(
    val id: String,
    val installation: VisitInstallationDto,
    val status: VisitStatus,
    val workshop: WorkshopDto,
    val technician: UserRefDto,
    val openedAt: String,
    val visitDate: String,
    val submittedAt: String? = null,
    /**
     * Who submitted the visit: the maintenance technician whose signature [signatures] holds, and whose name the report
     * prints. It can be someone other than [technician], who opened it. Null before then, and from an older server.
     */
    val submittedBy: UserRefDto? = null,
    val validatedAt: String? = null,
    val validatedBy: UserRefDto? = null,
    /** Set once the visit is submitted. */
    val signatures: VisitSignaturesDto? = null,
    /** Chosen when the visit was submitted ([SubmitVisitRequest]); null when none was, or before then. */
    val technicianInChargeId: String? = null,
    val coordinatorId: String? = null,
    /** Who [technicianInChargeId] and [coordinatorId] are, as their user is now (read when the visit is read). */
    val technicianInCharge: VisitSignerDto? = null,
    val coordinator: VisitSignerDto? = null,
    val extinguishers: List<VisitExtinguisherDto>,
    val blockers: List<VisitBlockerDto>,
    val rejectionReasons: List<RejectionReasonDto>,
    /** Corrections made after the visit was submitted, oldest first. */
    val corrections: List<VisitCorrectionDto> = emptyList(),
    /** Set once the visit is validated: its maintenance report. */
    val report: ReportDto? = null,
)

/**
 * The maintenance report issued when a visit is validated. [number] reads like `PROV 2026/0001`; [provisional] is true
 * for a non-official series. [issuedAt] is an ISO instant and [visitDate] an ISO date. [fileName] is what the PDF is saved as.
 */
@Serializable
data class ReportDto(
    val visitId: String,
    val number: String,
    val provisional: Boolean,
    val issuedAt: String,
    val issuedBy: UserRefDto,
    val visitDate: String,
    val fileName: String,
    val approved: Int,
    val rejected: Int,
)

/** `GET /installations/{id}/reports`: the reports of an installation's visits, newest first. */
@Serializable
data class InstallationReportsResponse(val items: List<ReportDto>)

/** A visit in the list of those awaiting validation. */
@Serializable
data class VisitSummaryDto(
    val id: String,
    val installation: VisitInstallationDto,
    val technician: UserRefDto,
    val visitDate: String,
    val submittedAt: String,
    val extinguisherCount: Int,
    val approved: Int,
    val rejected: Int,
    /** Not found, inaccessible, taken to the workshop, or replaced. */
    val notVerified: Int,
    val corrections: Int,
)

/** `GET /visits?status=submitted`: the visits awaiting validation, oldest submission first. */
@Serializable
data class VisitListResponse(val items: List<VisitSummaryDto>)

/** `PUT /visits/{id}/extinguishers/{extinguisherId}/correction`: a coordinator's change to a submitted visit. */
@Serializable
data class CorrectVisitRecordRequest(val record: VisitRecordDto, val reason: String)

/** A correction made to the record in a visit, for the extinguisher's own history. */
@Serializable
data class HistoryCorrectionDto(val reason: String, val correctedAt: String, val correctedBy: UserRefDto)

/** One validated visit an extinguisher took part in, as shown in its history. */
@Serializable
data class ExtinguisherHistoryItemDto(
    val visitId: String,
    val visitDate: String,
    val installation: VisitInstallationDto,
    val technician: UserRefDto,
    val status: VisitExtinguisherStatus,
    val record: VisitRecordDto,
    val corrections: List<HistoryCorrectionDto> = emptyList(),
    /** The number of the visit's report, e.g. `PROV 2026/0001`. */
    val reportNumber: String? = null,
)

/** `GET /extinguishers/{id}/history`: the validated visits of an extinguisher, newest first. */
@Serializable
data class ExtinguisherHistoryResponse(val items: List<ExtinguisherHistoryItemDto>)

/**
 * `POST /visits/{id}/submit`. [technicianInChargeId] and [coordinatorId] are the people chosen to sign the report as
 * technician in charge and as coordinator (from `GET /signers` or the offline package); without one, that line of the
 * report stays blank.
 */
@Serializable
data class SubmitVisitRequest(
    val signatures: VisitSignaturesDto,
    val technicianInChargeId: String? = null,
    val coordinatorId: String? = null,
)

/**
 * Body of `409 extinguisher_in_other_installation` when an extinguisher added on site is already registered in another
 * installation: `POST /visits/{id}/extinguishers/{extinguisherId}/move` brings it into this one.
 */
@Serializable
data class ExtinguisherElsewhereResponse(
    val code: String,
    val extinguisherId: String,
    val number: String,
    val agent: ExtinguisherAgent,
    val capacity: Double? = null,
    val capacityUnit: CapacityUnit? = null,
    val installationName: String,
    val customerName: String,
    val city: String? = null,
)

/**
 * An installation of the offline package: its preparation, the active extinguishers (each [VisitExtinguisherStatus.PLANNED],
 * with an empty record and the values of the last validated visit as [VisitExtinguisherDto.previous]), and the visit
 * already in progress, if any.
 */
@Serializable
data class OfflineInstallationDto(
    val preparation: VisitPreparationResponse,
    val extinguishers: List<VisitExtinguisherDto>,
    val visitInProgress: VisitResponse? = null,
)

/**
 * `GET /technician/offline-package`: everything a technician needs to carry out this month's visits with no connection:
 * their usual installations whose next maintenance is due or overdue, with the workshops and the rejection reasons.
 */
@Serializable
data class OfflinePackageResponse(
    /** When the server built the package (ISO instant). */
    val downloadedAt: String,
    val installations: List<OfflineInstallationDto>,
    val workshops: List<WorkshopDto>,
    val rejectionReasons: List<RejectionReasonDto>,
    /** Who can be chosen to sign as technician in charge and as coordinator, as `GET /signers`. */
    val signers: SignersResponse = SignersResponse(emptyList(), emptyList()),
)
