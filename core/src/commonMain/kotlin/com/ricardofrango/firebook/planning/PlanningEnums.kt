package com.ricardofrango.firebook.planning

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Where an installation's next maintenance stands (REQUIREMENTS section 5). */
@Serializable
enum class MaintenanceStatus {
    /** Planned for a later month. */
    @SerialName("scheduled") SCHEDULED,

    /** Planned for the current month. */
    @SerialName("due") DUE,

    /** Its month has passed without a newer maintenance. */
    @SerialName("overdue") OVERDUE,

    /** No planned month and no last maintenance to count from. */
    @SerialName("unscheduled") UNSCHEDULED,
}

/** The stage of a maintenance alert (REQUIREMENTS section 5.2). */
@Serializable
enum class AlertKind {
    /** A configured number of days before the first day of the due month. */
    @SerialName("before") BEFORE,

    /** The due month has started. */
    @SerialName("month") MONTH,

    /** Last day of the due month. */
    @SerialName("deadline") DEADLINE,

    @SerialName("overdue") OVERDUE,
}

/** Where the installation's latest maintenance visit stands, when it has one this month (REQUIREMENTS section 5.3). */
@Serializable
enum class PlanningVisitStatus {
    /** Being carried out: the technician is verifying the extinguishers. */
    @SerialName("in_progress") IN_PROGRESS,

    /** Concluded on site, waiting for a coordinator's validation. */
    @SerialName("awaiting_validation") AWAITING_VALIDATION,

    /** Validated this month; the registry follows it. */
    @SerialName("validated") VALIDATED,
}

/** Which installations the monthly listing shows (REQUIREMENTS section 5.3). */
@Serializable
enum class PlanningView(val id: String) {
    /** Due in the chosen month. */
    @SerialName("month") MONTH("month"),

    @SerialName("overdue") OVERDUE("overdue"),

    @SerialName("unscheduled") UNSCHEDULED("unscheduled");

    companion object {
        fun fromId(id: String): PlanningView? = entries.firstOrNull { it.id == id }
    }
}
