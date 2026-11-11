package com.ricardofrango.firebook.extinguishers

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Extinguisher type / extinguishing agent (REQUIREMENTS section 4.4). [OTHER] needs a description. */
@Serializable
enum class ExtinguisherAgent(val id: String) {
    @SerialName("powder_abc") POWDER_ABC("powder_abc"),
    @SerialName("powder_bc") POWDER_BC("powder_bc"),
    @SerialName("co2") CO2("co2"),
    @SerialName("water") WATER("water"),
    @SerialName("water_additive") WATER_ADDITIVE("water_additive"),
    @SerialName("foam") FOAM("foam"),
    @SerialName("other") OTHER("other");

    companion object {
        fun fromId(id: String): ExtinguisherAgent = entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown agent '$id'")
    }
}

@Serializable
enum class CapacityUnit(val id: String) {
    @SerialName("kg") KG("kg"),
    @SerialName("l") LITRES("l");

    companion object {
        fun fromId(id: String): CapacityUnit = entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown unit '$id'")
    }
}

/**
 * Registry status (REQUIREMENTS section 4.4). [TRANSFERRED] is only shown in the installation the extinguisher left:
 * the extinguisher itself moves and is [ACTIVE] in its new installation.
 */
@Serializable
enum class ExtinguisherStatus(val id: String) {
    @SerialName("active") ACTIVE("active"),

    /** Out of service until reactivated, for example waiting for a part. */
    @SerialName("removed") REMOVED("removed"),

    /** Swapped for another extinguisher (see the replacement link). */
    @SerialName("replaced") REPLACED("replaced"),

    /** Taken out of use for good. Cannot be reactivated. */
    @SerialName("scrapped") SCRAPPED("scrapped"),

    @SerialName("transferred") TRANSFERRED("transferred");

    companion object {
        fun fromId(id: String): ExtinguisherStatus = entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown status '$id'")
    }
}

/** Whether a dated operation (hydraulic test, charge) is due. [UNKNOWN] when the dates to calculate it are missing. */
@Serializable
enum class DueStatus {
    @SerialName("ok") OK,
    @SerialName("due_soon") DUE_SOON,
    @SerialName("overdue") OVERDUE,
    @SerialName("unknown") UNKNOWN,
}

/** A registry change, kept in the extinguisher's history. */
@Serializable
enum class ExtinguisherEventType(val id: String) {
    @SerialName("removed") REMOVED("removed"),
    @SerialName("reactivated") REACTIVATED("reactivated"),
    @SerialName("scrapped") SCRAPPED("scrapped"),
    @SerialName("replaced") REPLACED("replaced"),
    @SerialName("transferred") TRANSFERRED("transferred");

    companion object {
        fun fromId(id: String): ExtinguisherEventType = entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown event '$id'")
    }
}

/** Which photo of an extinguisher (REQUIREMENTS section 4.4): of the equipment, or of where it is. */
@Serializable
enum class PhotoKind(val id: String) {
    @SerialName("equipment") EQUIPMENT("equipment"),
    @SerialName("location") LOCATION("location");

    companion object {
        fun fromId(id: String): PhotoKind? = entries.firstOrNull { it.id == id }
    }
}
