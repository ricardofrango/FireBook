package com.ricardofrango.firebook.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * User profile that decides which functions a user can access (REQUIREMENTS section 3).
 * Each user has one or more; what they may do is the union of what each allows.
 *
 * @property id Identifier stored in the database and sent in tokens and API responses.
 */
@Serializable
enum class Role(val id: String) {
    /** Manages users, company settings, documents, and audit logs (section 3.1). */
    @SerialName("administrator")
    ADMINISTRATOR("administrator"),

    /** Plans, assigns, and validates interventions, and signs reports (section 3.2). */
    @SerialName("coordinator_technician")
    COORDINATOR_TECHNICIAN("coordinator_technician"),

    /**
     * The company's technician in charge ("técnico responsável"): has every permission of the coordinator, always holds
     * ANEPC recognition, and signs the responsibility term with their NIF.
     */
    @SerialName("technician_in_charge")
    TECHNICIAN_IN_CHARGE("technician_in_charge"),

    /** Executes assigned interventions in the field (section 3.3). */
    @SerialName("maintenance_technician")
    MAINTENANCE_TECHNICIAN("maintenance_technician"),

    /** Manages customers, scheduling, and sending validated reports (section 3.4). */
    @SerialName("administrative")
    ADMINISTRATIVE("administrative");

    companion object {
        /** @throws IllegalArgumentException if [id] is not a known role. */
        fun fromId(id: String): Role =
            entries.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("Unknown role '$id'")
    }
}
