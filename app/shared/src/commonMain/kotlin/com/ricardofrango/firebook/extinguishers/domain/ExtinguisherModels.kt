package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import kotlin.time.Instant

/** When an operation is next due ([date] null when it cannot be calculated) and how close it is. */
data class Due(val date: CalendarDate?, val status: DueStatus)

/** An installation an extinguisher is in or went to, with its customer. */
data class InstallationRef(val id: String, val name: String, val customerId: String, val customerName: String)

/** Another extinguisher, by number. */
data class ExtinguisherRef(val id: String, val number: String)

/** An extinguisher in its installation's list. */
data class ExtinguisherSummary(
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
    val nextHydraulicTest: Due,
    val nextCharge: Due,
    /** Where it went, when [status] is TRANSFERRED. */
    val transferredTo: InstallationRef? = null,
)

/** The latest registry change: removed, reactivated, scrapped, replaced, or transferred. */
data class ExtinguisherEvent(
    val type: ExtinguisherEventType,
    val reason: String?,
    val occurredAt: Instant,
    val occurredBy: UserRef,
    val toInstallation: InstallationRef?,
    val relatedExtinguisher: ExtinguisherRef?,
)

data class Extinguisher(
    val id: String,
    val installation: InstallationRef,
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
    val manufacturedOn: CalendarDate?,
    val inServiceOn: CalendarDate?,
    val lastHydraulicTestOn: CalendarDate?,
    val lastChargeOn: CalendarDate?,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val locationDetail: String?,
    val notes: String?,
    val status: ExtinguisherStatus,
    val replaces: ExtinguisherRef?,
    val replacedBy: ExtinguisherRef?,
    val lastEvent: ExtinguisherEvent?,
    /** Why it is removed or scrapped, even if a transfer came after. */
    val statusEvent: ExtinguisherEvent? = null,
    val nextHydraulicTest: Due,
    val nextCharge: Due,
    val audit: AuditInfo,
    /** The current photos, at most one of each kind. */
    val photos: List<ExtinguisherPhoto> = emptyList(),
)

/** A current photo of an extinguisher. [id] changes when it is replaced. */
data class ExtinguisherPhoto(val kind: PhotoKind, val id: String, val uploadedAt: Instant, val uploadedBy: UserRef)

/** Why a photo could not be added, replaced, or deleted. */
enum class PhotoError {
    /** Not a JPEG, PNG, or WebP image. */
    UNSUPPORTED_TYPE,

    /** Larger than 10 MB. */
    TOO_LARGE,

    /** No connection, or the server's file storage was unavailable: try again. */
    NO_CONNECTION,
    NOT_FOUND,
    UNEXPECTED,
}

sealed interface PhotoChangeResult {
    data class Changed(val extinguisher: Extinguisher) : PhotoChangeResult
    data class Failed(val error: PhotoError) : PhotoChangeResult
}

/** An active installation found when choosing where to transfer an extinguisher. */
data class InstallationOption(val id: String, val name: String, val customerName: String, val address: Address)

/** Which extinguishers a list shows. */
enum class ExtinguisherFilter(val id: String) {
    ALL("all"),
    ACTIVE("active"),

    /** Removed, replaced, scrapped, or transferred out. */
    OUT_OF_SERVICE("out_of_service"),
}

/**
 * An extinguisher as typed in the form, before checks. Empty text means "not filled in". Numbers are typed with a
 * comma or a point ("9,8"); dates as "14/03/2019".
 */
data class ExtinguisherDraft(
    val number: String = "",
    val registryNumber: String = "",
    val serialNumber: String = "",
    val brand: String = "",
    val agent: ExtinguisherAgent = ExtinguisherAgent.POWDER_ABC,
    val agentDescription: String = "",
    val capacity: String = "",
    val capacityUnit: CapacityUnit = CapacityUnit.KG,
    val pressureBar: String = "",
    val tareKg: String = "",
    val nominalChargeKg: String = "",
    val expectedWeightKg: String = "",
    val manufacturedOn: String = "",
    val inServiceOn: String = "",
    val lastHydraulicTestOn: String = "",
    val lastChargeOn: String = "",
    val building: String = "",
    val block: String = "",
    val floor: String = "",
    val zone: String = "",
    val locationDetail: String = "",
    val notes: String = "",
)

/** The form fields that can show an error of their own. */
enum class ExtinguisherField {
    NUMBER,
    SERIAL_NUMBER,
    AGENT_DESCRIPTION,
    CAPACITY,
    PRESSURE,
    TARE,
    NOMINAL_CHARGE,
    EXPECTED_WEIGHT,
    MANUFACTURED_ON,
    IN_SERVICE_ON,
    LAST_HYDRAULIC_TEST_ON,
    LAST_CHARGE_ON,
}

/** Why a field was refused. */
enum class FieldError {
    REQUIRED,
    IN_USE,

    /** Not a positive number within limits. */
    INVALID_NUMBER,

    /** Not a real date as dd/mm/aaaa. */
    INVALID_DATE,
    FUTURE_DATE,
    BEFORE_MANUFACTURE,
}

/** Why saving failed, when it is not a field's fault. */
enum class SaveFailure { TEXT_TOO_LONG, NOT_FOUND, NO_CONNECTION, UNEXPECTED }

sealed interface ExtinguisherSaveResult {
    data class Saved(val extinguisher: Extinguisher) : ExtinguisherSaveResult

    /** One or more fields are wrong; each shows its message. */
    data class Invalid(val fields: Map<ExtinguisherField, FieldError>) : ExtinguisherSaveResult

    data class Failed(val failure: SaveFailure) : ExtinguisherSaveResult
}

/** Why a registry change was refused. */
enum class StatusChangeError {
    MISSING_REASON,

    /** The change does not apply any more, for example someone else already changed it. */
    INVALID_STATUS_CHANGE,
    INVALID_REPLACEMENT,
    INVALID_DESTINATION,

    /** The destination already has an extinguisher in service with this number. */
    NUMBER_IN_USE,
    TEXT_TOO_LONG,
    NOT_FOUND,
    NO_CONNECTION,
    UNEXPECTED,
}

sealed interface StatusChangeResult {
    data class Changed(val extinguisher: Extinguisher) : StatusChangeResult
    data class Failed(val error: StatusChangeError) : StatusChangeResult
}
