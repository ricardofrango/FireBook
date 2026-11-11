package com.ricardofrango.firebook.extinguishers.api

import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.PhotoKind
import kotlinx.serialization.Serializable

// Request and response bodies of the extinguisher endpoints, shared by the server and the apps.
// Dates are ISO-8601 calendar dates ("2026-11-10"); timestamps are ISO-8601 instants in UTC.

/** Body of `POST /installations/{id}/extinguishers` and `PUT /extinguishers/{id}`: the full extinguisher. */
@Serializable
data class ExtinguisherRequest(
    val number: String,
    val registryNumber: String? = null,
    val serialNumber: String? = null,
    val brand: String? = null,
    val agent: ExtinguisherAgent,
    /** Required when [agent] is OTHER, ignored otherwise. */
    val agentDescription: String? = null,
    /** With [capacityUnit], or both null. */
    val capacity: Double? = null,
    val capacityUnit: CapacityUnit? = null,
    val pressureBar: Double? = null,
    val tareKg: Double? = null,
    val nominalChargeKg: Double? = null,
    val expectedWeightKg: Double? = null,
    val manufacturedOn: String? = null,
    val inServiceOn: String? = null,
    val lastHydraulicTestOn: String? = null,
    val lastChargeOn: String? = null,
    val building: String? = null,
    val block: String? = null,
    val floor: String? = null,
    val zone: String? = null,
    val locationDetail: String? = null,
    val notes: String? = null,
)

/** When an operation is next due ([date] null when it cannot be calculated) and how close it is. */
@Serializable
data class DueDto(val date: String?, val status: DueStatus)

/** An installation an extinguisher is in, or was transferred to. */
@Serializable
data class InstallationRefDto(val id: String, val name: String, val customerId: String, val customerName: String)

/** Another extinguisher, by number: the one it replaces or that replaced it. */
@Serializable
data class ExtinguisherRefDto(val id: String, val number: String)

/** An extinguisher in its installation's list. */
@Serializable
data class ExtinguisherSummaryResponse(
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
    val status: ExtinguisherStatus,
    val nextHydraulicTest: DueDto,
    val nextCharge: DueDto,
    /** Set when [status] is TRANSFERRED: where it went. */
    val transferredTo: InstallationRefDto? = null,
)

/** The latest registry change, shown with removed, scrapped, replaced, and transferred extinguishers. */
@Serializable
data class ExtinguisherEventDto(
    val type: ExtinguisherEventType,
    val reason: String?,
    val occurredAt: String,
    val occurredBy: UserRefDto,
    val toInstallation: InstallationRefDto? = null,
    val relatedExtinguisher: ExtinguisherRefDto? = null,
)

/** An extinguisher with everything about it. */
@Serializable
data class ExtinguisherResponse(
    val id: String,
    val installation: InstallationRefDto,
    val number: String,
    val registryNumber: String?,
    val serialNumber: String?,
    val brand: String?,
    val agent: ExtinguisherAgent,
    val agentDescription: String?,
    val capacity: Double?,
    val capacityUnit: CapacityUnit?,
    val pressureBar: Double?,
    val tareKg: Double?,
    val nominalChargeKg: Double?,
    val expectedWeightKg: Double?,
    val manufacturedOn: String?,
    val inServiceOn: String?,
    val lastHydraulicTestOn: String?,
    val lastChargeOn: String?,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val locationDetail: String?,
    val notes: String?,
    val status: ExtinguisherStatus,
    val replaces: ExtinguisherRefDto?,
    val replacedBy: ExtinguisherRefDto?,
    val lastEvent: ExtinguisherEventDto?,
    /** Why it is removed or scrapped: the change that set its status, which may be older than [lastEvent]. */
    val statusEvent: ExtinguisherEventDto? = null,
    val nextHydraulicTest: DueDto,
    val nextCharge: DueDto,
    val createdAt: String,
    val createdBy: UserRefDto,
    val updatedAt: String,
    val updatedBy: UserRefDto,
    /** The current photos; their images are at `GET /extinguishers/{id}/photos/{kind}`. */
    val photos: List<PhotoDto> = emptyList(),
)

/** A current photo of an extinguisher. [id] changes when it is replaced, so it can key a cached image. */
@Serializable
data class PhotoDto(
    val kind: PhotoKind,
    val id: String,
    val contentType: String,
    val sizeBytes: Long,
    val uploadedAt: String,
    val uploadedBy: UserRefDto,
)

/** Body of `POST /extinguishers/{id}/remove` and `/scrap` (where [reason] is required). */
@Serializable
data class StatusReasonRequest(val reason: String? = null)

/** Body of `POST /extinguishers/{id}/replace`: the extinguisher, in the same installation, that takes its place. */
@Serializable
data class ReplaceRequest(val replacementId: String)

/** Body of `POST /extinguishers/{id}/transfer`. */
@Serializable
data class TransferRequest(val installationId: String)
