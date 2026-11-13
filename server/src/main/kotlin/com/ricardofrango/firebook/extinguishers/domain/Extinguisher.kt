package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Registry status stored on the extinguisher. "Transferred" is derived from the events, see `ExtinguisherStatus`. */
enum class RegistryStatus(val id: String) {
    ACTIVE("active"),
    REMOVED("removed"),
    REPLACED("replaced"),
    SCRAPPED("scrapped");

    /** Still in the installation: counts for maintenance and keeps its number reserved. */
    val inService: Boolean get() = this == ACTIVE || this == REMOVED

    companion object {
        fun fromId(id: String): RegistryStatus = entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Unknown status '$id'")
    }
}

/** One physical extinguisher, with a permanent identity and history (REQUIREMENTS section 4.4). Never deleted. */
data class Extinguisher(
    val id: UUID,
    val installationId: UUID,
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
    val manufacturedOn: LocalDate?,
    val inServiceOn: LocalDate?,
    val lastHydraulicTestOn: LocalDate?,
    val lastChargeOn: LocalDate?,
    val building: String?,
    val block: String?,
    val floor: String?,
    val zone: String?,
    val locationDetail: String?,
    val notes: String?,
    val status: RegistryStatus,
    val replacesId: UUID?,
    val replacedById: UUID?,
    val audit: AuditInfo,
)

/** A registry change: removed, reactivated, scrapped, replaced, or transferred (REQUIREMENTS sections 9 and 13). */
data class ExtinguisherEvent(
    val id: UUID,
    val extinguisherId: UUID,
    val type: ExtinguisherEventType,
    val reason: String?,
    val fromInstallationId: UUID?,
    val toInstallationId: UUID?,
    val relatedExtinguisherId: UUID?,
    val occurredAt: Instant,
    val occurredBy: UUID,
)

interface ExtinguisherRepository {
    fun findById(id: UUID): Extinguisher?

    /** Every active extinguisher, for the dashboard. */
    fun findActive(): List<Extinguisher>

    /** Extinguishers now in [installationId], ordered by number. */
    fun findByInstallation(installationId: UUID): List<Extinguisher>

    /** Extinguishers transferred out of [installationId] and not back in it, with the transfer that took them out. */
    fun findTransferredOut(installationId: UUID): List<Pair<Extinguisher, ExtinguisherEvent>>

    /** Whether another extinguisher in service in [installationId] uses [number] (ignoring case). */
    fun numberInUse(installationId: UUID, number: String, exceptId: UUID?): Boolean

    /** The extinguisher with [serialNumber] (ignoring case), if any. */
    fun findBySerialNumber(serialNumber: String): Extinguisher?

    /** Whether another extinguisher has [serialNumber] (ignoring case). */
    fun serialNumberInUse(serialNumber: String, exceptId: UUID?): Boolean

    fun create(extinguisher: Extinguisher)

    fun update(extinguisher: Extinguisher)

    /** Saves [changed] extinguishers and records [event], in one transaction. */
    fun saveChange(changed: List<Extinguisher>, event: ExtinguisherEvent)

    /** The latest registry change, or the latest of [type] when given. */
    fun lastEvent(extinguisherId: UUID, type: ExtinguisherEventType? = null): ExtinguisherEvent?
}
