package com.ricardofrango.firebook.customers.api

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.planning.api.NextMaintenanceDto
import kotlinx.serialization.Serializable

// Request and response bodies of the /customers, /installations, and /technicians endpoints, shared by the
// server and the apps. Optional text is null when empty. Timestamps are ISO-8601 instants in UTC.

/** A postal address. Every part is optional; [postalCode] is "0000-000" when given. */
@Serializable
data class AddressDto(
    val street: String? = null,
    val postalCode: String? = null,
    val city: String? = null,
    val municipality: String? = null,
    val district: String? = null,
)

/** The main contact of a customer. */
@Serializable
data class MainContactDto(
    val name: String? = null,
    val phone: String? = null,
    val email: String? = null,
)

/** An additional contact of a customer. [name] is required. */
@Serializable
data class ContactDto(
    val name: String,
    val role: String? = null,
    val phone: String? = null,
    val email: String? = null,
)

/** A user referenced by a record: who created or changed it, or an installation's usual technician. */
@Serializable
data class UserRefDto(
    val id: String,
    val name: String,
)

/** Body of `POST /customers` and `PUT /customers/{id}`: the full customer. */
@Serializable
data class CustomerRequest(
    val number: String,
    val name: String,
    val taxNumber: String? = null,
    val billingAddress: AddressDto = AddressDto(),
    val mainContact: MainContactDto = MainContactDto(),
    val additionalContacts: List<ContactDto> = emptyList(),
    val status: CustomerStatus = CustomerStatus.ACTIVE,
    val adminNotes: String? = null,
    val reportEmailConsent: Boolean = false,
    val dataProcessingConsent: Boolean = false,
)

/** A customer in the list. */
@Serializable
data class CustomerSummaryResponse(
    val id: String,
    val number: String,
    val name: String,
    val taxNumber: String?,
    val city: String?,
    val status: CustomerStatus,
    val installationCount: Int,
)

/** A page of `GET /customers`: [items] in name order, and how many customers match in [total]. */
@Serializable
data class CustomerPageResponse(
    val items: List<CustomerSummaryResponse>,
    val total: Long,
)

/** An installation in its customer's details. */
@Serializable
data class InstallationSummaryResponse(
    val id: String,
    val name: String,
    val address: AddressDto,
    val periodicity: MaintenancePeriodicity,
    val plannedMonth: Int?,
    val status: InstallationStatus,
    val building: String? = null,
    val block: String? = null,
    val floor: String? = null,
    val zone: String? = null,
)

/** An installation found by `GET /installations?query=`, with its customer: a destination for a transfer. */
@Serializable
data class InstallationOptionResponse(
    val id: String,
    val name: String,
    val customerId: String,
    val customerName: String,
    val address: AddressDto,
)

/** A customer with everything about it, returned by `GET`, `POST`, and `PUT /customers`. */
@Serializable
data class CustomerResponse(
    val id: String,
    val number: String,
    val name: String,
    val taxNumber: String?,
    val billingAddress: AddressDto,
    val mainContact: MainContactDto,
    val additionalContacts: List<ContactDto>,
    val status: CustomerStatus,
    val adminNotes: String?,
    val reportEmailConsent: Boolean,
    val dataProcessingConsent: Boolean,
    val createdAt: String,
    val createdBy: UserRefDto,
    val updatedAt: String,
    val updatedBy: UserRefDto,
    val installations: List<InstallationSummaryResponse>,
)

/** Body of `POST /customers/{id}/installations` and `PUT /installations/{id}`: the full installation. */
@Serializable
data class InstallationRequest(
    val name: String,
    val address: AddressDto = AddressDto(),
    val building: String? = null,
    val block: String? = null,
    val floor: String? = null,
    val zone: String? = null,
    /** Both coordinates or neither, in decimal degrees. */
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accessInstructions: String? = null,
    val siteContactName: String? = null,
    val siteContactPhone: String? = null,
    val periodicity: MaintenancePeriodicity = MaintenancePeriodicity.ANNUAL,
    /** 1 (January) to 12 (December). */
    val plannedMonth: Int? = null,
    /** An active coordinator or maintenance technician (see `GET /technicians`). */
    val usualTechnicianId: String? = null,
    val status: InstallationStatus = InstallationStatus.ACTIVE,
    val technicalNotes: String? = null,
    /** Date of the last maintenance done ("2026-03-14"), typed by the office until visits are in the application. */
    val lastMaintenanceOn: String? = null,
)

/** The customer an installation belongs to. [status] shows when the customer is blocked (unpaid invoice). */
@Serializable
data class CustomerRefDto(
    val id: String,
    val number: String,
    val name: String,
    val status: CustomerStatus = CustomerStatus.ACTIVE,
)

/** An installation with everything about it, returned by `GET`, `POST`, and `PUT` of installations. */
@Serializable
data class InstallationResponse(
    val id: String,
    val customer: CustomerRefDto,
    val name: String,
    val address: AddressDto,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val latitude: Double?,
    val longitude: Double?,
    val accessInstructions: String?,
    val siteContactName: String?,
    val siteContactPhone: String?,
    val periodicity: MaintenancePeriodicity,
    val plannedMonth: Int?,
    val usualTechnician: UserRefDto?,
    val status: InstallationStatus,
    val technicalNotes: String?,
    val createdAt: String,
    val createdBy: UserRefDto,
    val updatedAt: String,
    val updatedBy: UserRefDto,
    val lastMaintenanceOn: String? = null,
    /** When the next maintenance is due, from the last one, the planned month, and the periodicity. */
    val nextMaintenance: NextMaintenanceDto? = null,
)

/** An active technician who can be an installation's usual technician (`GET /technicians`). */
@Serializable
data class TechnicianResponse(
    val id: String,
    val name: String,
    /** One of the technician's profiles, for app versions that know a single one; never technician in charge. */
    val role: Role,
    /** Every profile of the technician; empty only in a response from an older server. */
    val roles: Set<Role> = emptySet(),
)
