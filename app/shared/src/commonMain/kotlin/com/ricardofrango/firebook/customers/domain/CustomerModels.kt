package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.planning.domain.NextMaintenance
import kotlin.time.Instant

data class Address(
    val street: String? = null,
    val postalCode: String? = null,
    val city: String? = null,
    val municipality: String? = null,
    val district: String? = null,
)

data class Contact(val name: String? = null, val role: String? = null, val phone: String? = null, val email: String? = null)

/** A user a record points to, by name. */
data class UserRef(val id: String, val name: String)

/** Who created and last changed a record, and when. */
data class AuditInfo(val createdAt: Instant, val createdBy: UserRef, val updatedAt: Instant, val updatedBy: UserRef)

/** A customer in the list. */
data class CustomerSummary(
    val id: String,
    val number: String,
    val name: String,
    val taxNumber: String?,
    val city: String?,
    val status: CustomerStatus,
    val installationCount: Int,
)

/** An installation as listed in its customer's details. */
data class InstallationSummary(
    val id: String,
    val name: String,
    val address: Address,
    val periodicity: MaintenancePeriodicity,
    val plannedMonth: Int?,
    val status: InstallationStatus,
    val building: String? = null,
    val block: String? = null,
    val floor: String? = null,
    val zone: String? = null,
)

data class Customer(
    val id: String,
    val number: String,
    val name: String,
    val taxNumber: String?,
    val billingAddress: Address,
    val mainContact: Contact,
    val additionalContacts: List<Contact>,
    val status: CustomerStatus,
    val adminNotes: String?,
    val reportEmailConsent: Boolean,
    val dataProcessingConsent: Boolean,
    val audit: AuditInfo,
    val installations: List<InstallationSummary>,
)

data class Installation(
    val id: String,
    val customerId: String,
    val customerName: String,
    /** A blocked customer has an unpaid invoice: maintenance waits until it is paid. */
    val customerStatus: CustomerStatus,
    val name: String,
    val address: Address,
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
    val usualTechnician: UserRef?,
    val status: InstallationStatus,
    val technicalNotes: String?,
    val audit: AuditInfo,
    /** Typed by the office until maintenance visits are recorded in the application. */
    val lastMaintenanceOn: CalendarDate? = null,
    val nextMaintenance: NextMaintenance? = null,
)

/** Someone who can be an installation's usual technician, with every profile they hold. */
data class Technician(val id: String, val name: String, val roles: Set<Role>)

/** A customer as typed in the form, before checks. Empty text means "not filled in". */
data class CustomerDraft(
    val number: String = "",
    val name: String = "",
    val taxNumber: String = "",
    val billingAddress: Address = Address(),
    val mainContact: Contact = Contact(),
    val additionalContacts: List<Contact> = emptyList(),
    val status: CustomerStatus = CustomerStatus.ACTIVE,
    val adminNotes: String = "",
    val reportEmailConsent: Boolean = false,
    val dataProcessingConsent: Boolean = false,
)

/** An installation as typed in the form, before checks. [coordinates] is "latitude, longitude" or empty. */
data class InstallationDraft(
    val name: String = "",
    val address: Address = Address(),
    val building: String = "",
    val block: String = "",
    val floor: String = "",
    val zone: String = "",
    val coordinates: String = "",
    val accessInstructions: String = "",
    val siteContactName: String = "",
    val siteContactPhone: String = "",
    val periodicity: MaintenancePeriodicity = MaintenancePeriodicity.ANNUAL,
    val plannedMonth: Int? = null,
    val usualTechnicianId: String? = null,
    val status: InstallationStatus = InstallationStatus.ACTIVE,
    val technicalNotes: String = "",
    /** "14/03/2026", chosen in the calendar, or empty. */
    val lastMaintenanceOn: String = "",
)
