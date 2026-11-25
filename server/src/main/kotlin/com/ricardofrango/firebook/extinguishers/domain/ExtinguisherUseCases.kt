package com.ricardofrango.firebook.extinguishers.domain

import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.InstallationDetails
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Dates are decided in mainland Portugal's time zone, where the company works. */
internal val COMPANY_ZONE: ZoneId = ZoneId.of("Europe/Lisbon")

internal fun Clock.today(): LocalDate = LocalDate.now(withZone(COMPANY_ZONE))

/** Which extinguishers a list shows. */
enum class ExtinguisherFilter {
    ALL,
    ACTIVE,

    /** Not active: removed, replaced, scrapped, or transferred out. */
    OUT_OF_SERVICE,
}

/** An extinguisher as listed in an installation, with its status there and, if it left, where it went. */
data class ExtinguisherListItem(val extinguisher: Extinguisher, val status: ExtinguisherStatus, val transferredTo: UUID?)

/** An extinguisher with everything shown on its details. */
data class ExtinguisherDetails(
    val extinguisher: Extinguisher,
    val installation: InstallationDetails,
    val replaces: Extinguisher?,
    val replacedBy: Extinguisher?,
    val lastEvent: ExtinguisherEvent?,
    /** Why it is removed or scrapped: the change that set its status, even if a transfer came after it. */
    val statusEvent: ExtinguisherEvent?,
)

/**
 * An installation's extinguishers: those in it now, then those transferred out (status "transferred"), filtered by
 * [query] (number, serial number, or brand, ignoring case) and [filter]. Null when the installation does not exist.
 */
class ListExtinguishersUseCase(private val extinguishers: ExtinguisherRepository, private val getInstallation: GetInstallationUseCase) {
    operator fun invoke(installationId: UUID, query: String?, filter: ExtinguisherFilter): List<ExtinguisherListItem>? {
        getInstallation(installationId) ?: return null
        val current = extinguishers.findByInstallation(installationId).map { ExtinguisherListItem(it, it.status.toApi(), null) }
        val transferred = extinguishers.findTransferredOut(installationId)
            .map { (extinguisher, event) -> ExtinguisherListItem(extinguisher, ExtinguisherStatus.TRANSFERRED, event.toInstallationId) }
        val text = query?.trim()?.takeIf { it.isNotEmpty() }
        return (current + transferred).filter { item ->
            val e = item.extinguisher
            val matchesText = text == null || listOfNotNull(e.number, e.serialNumber, e.brand).any { it.contains(text, ignoreCase = true) }
            val matchesFilter = when (filter) {
                ExtinguisherFilter.ALL -> true
                ExtinguisherFilter.ACTIVE -> item.status == ExtinguisherStatus.ACTIVE
                ExtinguisherFilter.OUT_OF_SERVICE -> item.status != ExtinguisherStatus.ACTIVE
            }
            matchesText && matchesFilter
        }
    }
}

class GetExtinguisherUseCase(private val extinguishers: ExtinguisherRepository, private val getInstallation: GetInstallationUseCase) {
    operator fun invoke(id: UUID): ExtinguisherDetails? {
        val extinguisher = extinguishers.findById(id) ?: return null
        val installation = getInstallation(extinguisher.installationId) ?: return null
        return ExtinguisherDetails(
            extinguisher = extinguisher,
            installation = installation,
            replaces = extinguisher.replacesId?.let(extinguishers::findById),
            replacedBy = extinguisher.replacedById?.let(extinguishers::findById),
            lastEvent = extinguishers.lastEvent(id),
            statusEvent = when (extinguisher.status) {
                RegistryStatus.REMOVED -> extinguishers.lastEvent(id, ExtinguisherEventType.REMOVED)
                RegistryStatus.SCRAPPED -> extinguishers.lastEvent(id, ExtinguisherEventType.SCRAPPED)
                RegistryStatus.ACTIVE, RegistryStatus.REPLACED -> null
            },
        )
    }
}

sealed interface SaveExtinguisherResult {
    data class Saved(val extinguisher: Extinguisher) : SaveExtinguisherResult
    data class Invalid(val error: ExtinguisherError) : SaveExtinguisherResult
    data object NotFound : SaveExtinguisherResult
}

/** Registers an extinguisher in an installation, active. */
class CreateExtinguisherUseCase(
    private val extinguishers: ExtinguisherRepository,
    private val getInstallation: GetInstallationUseCase,
    private val clock: Clock,
) {
    /** [id] is the one a device gave it; a new one otherwise. */
    operator fun invoke(actorId: UUID, installationId: UUID, input: ExtinguisherInput, id: UUID? = null): SaveExtinguisherResult {
        getInstallation(installationId) ?: return SaveExtinguisherResult.NotFound
        val fields = try {
            input.validated(clock.today())
        } catch (e: InvalidExtinguisher) {
            return SaveExtinguisherResult.Invalid(e.error)
        }
        uniquenessError(extinguishers, installationId, fields, exceptId = null)?.let { return SaveExtinguisherResult.Invalid(it) }
        val now = clock.instant()
        val extinguisher = fields.toExtinguisher(id ?: UUID.randomUUID(), installationId, RegistryStatus.ACTIVE, null, null, AuditInfo(now, actorId, now, actorId))
        extinguishers.create(extinguisher)
        return SaveExtinguisherResult.Saved(extinguisher)
    }
}

/** Replaces the typed fields of an extinguisher. Its installation, status, and replacement links do not change here. */
class UpdateExtinguisherUseCase(private val extinguishers: ExtinguisherRepository, private val clock: Clock) {
    operator fun invoke(actorId: UUID, id: UUID, input: ExtinguisherInput): SaveExtinguisherResult {
        val current = extinguishers.findById(id) ?: return SaveExtinguisherResult.NotFound
        val fields = try {
            input.validated(clock.today())
        } catch (e: InvalidExtinguisher) {
            return SaveExtinguisherResult.Invalid(e.error)
        }
        if (current.status.inService) {
            uniquenessError(extinguishers, current.installationId, fields, exceptId = id)?.let { return SaveExtinguisherResult.Invalid(it) }
        } else if (fields.serialNumber != null && extinguishers.serialNumberInUse(fields.serialNumber, id)) {
            return SaveExtinguisherResult.Invalid(ExtinguisherError.SERIAL_NUMBER_IN_USE)
        }
        val updated = fields.toExtinguisher(
            id, current.installationId, current.status, current.replacesId, current.replacedById,
            current.audit.copy(updatedAt = clock.instant(), updatedBy = actorId),
        )
        extinguishers.update(updated)
        return SaveExtinguisherResult.Saved(updated)
    }
}

sealed interface ChangeStatusResult {
    data object Changed : ChangeStatusResult
    data class Invalid(val error: ExtinguisherError) : ChangeStatusResult
    data object NotFound : ChangeStatusResult
}

/**
 * Registry changes (REQUIREMENTS section 4.4), each recorded as an event:
 * - remove: active → removed (out of service until reactivated), optional reason;
 * - reactivate: removed → active;
 * - scrap: active or removed → scrapped, for good, reason required;
 * - replace: active or removed → replaced by another active extinguisher of the same installation, both linked;
 * - transfer: an extinguisher in service moves to another active installation, keeping its history and status.
 */
class ChangeExtinguisherStatusUseCase(
    private val extinguishers: ExtinguisherRepository,
    private val getInstallation: GetInstallationUseCase,
    private val clock: Clock,
) {
    fun remove(actorId: UUID, id: UUID, reason: String?): ChangeStatusResult = change(id) { current ->
        require(current.status == RegistryStatus.ACTIVE)
        save(listOf(current.withStatus(RegistryStatus.REMOVED, actorId)), event(current, ExtinguisherEventType.REMOVED, actorId, reason = reason.cleanReason()))
    }

    fun reactivate(actorId: UUID, id: UUID): ChangeStatusResult = change(id) { current ->
        require(current.status == RegistryStatus.REMOVED)
        save(listOf(current.withStatus(RegistryStatus.ACTIVE, actorId)), event(current, ExtinguisherEventType.REACTIVATED, actorId))
    }

    fun scrap(actorId: UUID, id: UUID, reason: String?): ChangeStatusResult = change(id) { current ->
        require(current.status.inService)
        val cleaned = reason.cleanReason() ?: throw InvalidExtinguisher(ExtinguisherError.MISSING_REASON)
        save(listOf(current.withStatus(RegistryStatus.SCRAPPED, actorId)), event(current, ExtinguisherEventType.SCRAPPED, actorId, reason = cleaned))
    }

    fun replace(actorId: UUID, id: UUID, replacementId: UUID): ChangeStatusResult = change(id) { current ->
        require(current.status.inService)
        val replacement = extinguishers.findById(replacementId)
        val valid = replacement != null && replacement.id != current.id &&
            replacement.installationId == current.installationId &&
            replacement.status == RegistryStatus.ACTIVE && replacement.replacesId == null
        if (!valid) throw InvalidExtinguisher(ExtinguisherError.INVALID_REPLACEMENT)
        val old = current.withStatus(RegistryStatus.REPLACED, actorId).copy(replacedById = replacement!!.id)
        val new = replacement.copy(replacesId = current.id, audit = replacement.audit.copy(updatedAt = clock.instant(), updatedBy = actorId))
        save(listOf(old, new), event(current, ExtinguisherEventType.REPLACED, actorId, related = replacement.id))
    }

    fun transfer(actorId: UUID, id: UUID, destinationId: UUID): ChangeStatusResult = change(id) { current ->
        require(current.status.inService)
        val destination = getInstallation(destinationId)?.installation
        if (destinationId == current.installationId || destination?.status != InstallationStatus.ACTIVE) {
            throw InvalidExtinguisher(ExtinguisherError.INVALID_DESTINATION)
        }
        if (extinguishers.numberInUse(destinationId, current.number, current.id)) throw InvalidExtinguisher(ExtinguisherError.NUMBER_IN_USE)
        val moved = current.copy(installationId = destinationId, audit = current.audit.copy(updatedAt = clock.instant(), updatedBy = actorId))
        save(listOf(moved), event(current, ExtinguisherEventType.TRANSFERRED, actorId, from = current.installationId, to = destinationId))
    }

    private fun change(id: UUID, action: (Extinguisher) -> Unit): ChangeStatusResult {
        val current = extinguishers.findById(id) ?: return ChangeStatusResult.NotFound
        return try {
            action(current)
            ChangeStatusResult.Changed
        } catch (e: InvalidExtinguisher) {
            ChangeStatusResult.Invalid(e.error)
        } catch (e: IllegalArgumentException) {
            ChangeStatusResult.Invalid(ExtinguisherError.INVALID_STATUS_CHANGE)
        }
    }

    private fun save(changed: List<Extinguisher>, event: ExtinguisherEvent) = extinguishers.saveChange(changed, event)

    private fun Extinguisher.withStatus(status: RegistryStatus, actorId: UUID) =
        copy(status = status, audit = audit.copy(updatedAt = clock.instant(), updatedBy = actorId))

    private fun event(
        extinguisher: Extinguisher,
        type: ExtinguisherEventType,
        actorId: UUID,
        reason: String? = null,
        from: UUID? = null,
        to: UUID? = null,
        related: UUID? = null,
    ) = ExtinguisherEvent(UUID.randomUUID(), extinguisher.id, type, reason, from, to, related, clock.instant(), actorId)
}

private fun uniquenessError(repository: ExtinguisherRepository, installationId: UUID, fields: ExtinguisherFields, exceptId: UUID?): ExtinguisherError? = when {
    repository.numberInUse(installationId, fields.number, exceptId) -> ExtinguisherError.NUMBER_IN_USE
    fields.serialNumber != null && repository.serialNumberInUse(fields.serialNumber, exceptId) -> ExtinguisherError.SERIAL_NUMBER_IN_USE
    else -> null
}

internal fun RegistryStatus.toApi(): ExtinguisherStatus = ExtinguisherStatus.fromId(id)

private fun ExtinguisherFields.toExtinguisher(
    id: UUID,
    installationId: UUID,
    status: RegistryStatus,
    replacesId: UUID?,
    replacedById: UUID?,
    audit: AuditInfo,
) = Extinguisher(
    id = id, installationId = installationId, number = number, registryNumber = registryNumber, serialNumber = serialNumber,
    brand = brand, agent = agent, agentDescription = agentDescription, capacity = capacity, capacityUnit = capacityUnit,
    pressureBar = pressureBar, tareKg = tareKg, nominalChargeKg = nominalChargeKg, expectedWeightKg = expectedWeightKg,
    manufacturedOn = manufacturedOn, inServiceOn = inServiceOn, lastHydraulicTestOn = lastHydraulicTestOn, lastChargeOn = lastChargeOn,
    building = building, block = block, floor = floor, zone = zone, locationDetail = locationDetail, notes = notes,
    status = status, replacesId = replacesId, replacedById = replacedById, audit = audit,
)
