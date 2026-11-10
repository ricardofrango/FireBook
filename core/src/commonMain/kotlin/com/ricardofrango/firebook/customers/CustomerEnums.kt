package com.ricardofrango.firebook.customers

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Status of a customer (REQUIREMENTS section 4.2). Customers are never deleted.
 *
 * @property id Identifier stored in the database and sent in API bodies.
 */
@Serializable
enum class CustomerStatus(val id: String) {
    @SerialName("active")
    ACTIVE("active"),

    @SerialName("inactive")
    INACTIVE("inactive"),

    /** No new maintenance can be scheduled for the customer (to confirm with the client). */
    @SerialName("blocked")
    BLOCKED("blocked");

    companion object {
        fun fromId(id: String): CustomerStatus = entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown customer status '$id'")
    }
}

/** Status of an installation (REQUIREMENTS section 4.3). Installations are never deleted. */
@Serializable
enum class InstallationStatus(val id: String) {
    @SerialName("active")
    ACTIVE("active"),

    @SerialName("inactive")
    INACTIVE("inactive");

    companion object {
        fun fromId(id: String): InstallationStatus =
            entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown installation status '$id'")
    }
}

/** How often an installation is maintained (REQUIREMENTS sections 4.3 and 5.1; annual is the rule). */
@Serializable
enum class MaintenancePeriodicity(val id: String) {
    @SerialName("annual")
    ANNUAL("annual"),

    @SerialName("semiannual")
    SEMIANNUAL("semiannual"),

    @SerialName("quarterly")
    QUARTERLY("quarterly"),

    @SerialName("monthly")
    MONTHLY("monthly");

    companion object {
        fun fromId(id: String): MaintenancePeriodicity =
            entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown periodicity '$id'")
    }
}
