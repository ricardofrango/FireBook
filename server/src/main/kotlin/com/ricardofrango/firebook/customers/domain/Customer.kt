package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** A postal address; any part can be missing. */
data class Address(
    val street: String? = null,
    val postalCode: String? = null,
    val city: String? = null,
    val municipality: String? = null,
    val district: String? = null,
)

data class MainContact(val name: String? = null, val phone: String? = null, val email: String? = null)

/** An additional contact of a customer. */
data class CustomerContact(val name: String, val role: String? = null, val phone: String? = null, val email: String? = null)

/** Who created and last changed a record, and when (REQUIREMENTS section 9). */
data class AuditInfo(val createdAt: Instant, val createdBy: UUID, val updatedAt: Instant, val updatedBy: UUID)

/** A customer of the maintenance company (REQUIREMENTS section 4.2). Never deleted, only made inactive or blocked. */
data class Customer(
    val id: UUID,
    val number: String,
    val name: String,
    val taxNumber: String?,
    val billingAddress: Address,
    val mainContact: MainContact,
    val additionalContacts: List<CustomerContact>,
    val status: CustomerStatus,
    val adminNotes: String?,
    val reportEmailConsent: Boolean,
    val dataProcessingConsent: Boolean,
    val audit: AuditInfo,
)

/** A place of a customer where equipment is maintained (REQUIREMENTS section 4.3). Never deleted. */
data class Installation(
    val id: UUID,
    val customerId: UUID,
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
    val usualTechnicianId: UUID?,
    val status: InstallationStatus,
    val technicalNotes: String?,
    val audit: AuditInfo,
    /** Typed by the office until maintenance visits are recorded in the application (REQUIREMENTS section 5.1). */
    val lastMaintenanceOn: LocalDate? = null,
)

/** A customer in the list, with how many installations it has. */
data class CustomerSummary(
    val id: UUID,
    val number: String,
    val name: String,
    val taxNumber: String?,
    val city: String?,
    val status: CustomerStatus,
    val installationCount: Int,
)

data class CustomerPage(val items: List<CustomerSummary>, val total: Long)
