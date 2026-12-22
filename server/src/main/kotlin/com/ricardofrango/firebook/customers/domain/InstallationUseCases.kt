package com.ricardofrango.firebook.customers.domain

import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.User
import com.ricardofrango.firebook.auth.domain.UserRepository
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.extinguishers.domain.today
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

/** What the office types for an installation, before validation. */
data class InstallationInput(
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
    val lastMaintenanceOn: LocalDate? = null,
)

/** An installation and its customer, for the details screen. */
data class InstallationDetails(val installation: Installation, val customer: Customer)

/** Profiles that can be an installation's usual technician. */
val TECHNICIAN_ROLES = setOf(Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN)

/** Active users holding a technician profile (coordinator, technician in charge, maintenance technician): the choices for an installation's usual technician. */
class ListTechniciansUseCase(private val users: UserRepository) {
    operator fun invoke(): List<User> = users.findAll().filter { it.active && it.holdsAny(TECHNICIAN_ROLES) }
}

class GetInstallationUseCase(private val installations: InstallationRepository, private val customers: CustomerRepository) {
    operator fun invoke(id: UUID): InstallationDetails? {
        val installation = installations.findById(id) ?: return null
        val customer = customers.findById(installation.customerId) ?: return null
        return InstallationDetails(installation, customer)
    }
}

/** Active installations matching [query], with their customers: the destinations of an extinguisher transfer. */
class SearchInstallationsUseCase(private val installations: InstallationRepository, private val customers: CustomerRepository) {
    operator fun invoke(query: String?): List<InstallationDetails> {
        val text = query?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        return installations.searchActive(text, MAX_RESULTS).mapNotNull { installation ->
            customers.findById(installation.customerId)?.let { InstallationDetails(installation, it) }
        }
    }

    companion object {
        const val MAX_RESULTS = 20
    }
}

/** Result of creating or editing an installation. */
sealed interface SaveInstallationResult {
    data class Saved(val installation: Installation) : SaveInstallationResult
    data class Invalid(val error: InputError) : SaveInstallationResult
    data object NotFound : SaveInstallationResult
}

/** Adds an installation to a customer. */
class CreateInstallationUseCase(
    private val installations: InstallationRepository,
    private val customers: CustomerRepository,
    private val users: UserRepository,
    private val clock: Clock,
) {
    operator fun invoke(actorId: UUID, customerId: UUID, input: InstallationInput): SaveInstallationResult {
        customers.findById(customerId) ?: return SaveInstallationResult.NotFound
        val fields = try {
            input.validated(users, clock.today())
        } catch (e: InvalidInput) {
            return SaveInstallationResult.Invalid(e.error)
        }
        val now = clock.instant()
        val installation = fields.toInstallation(UUID.randomUUID(), customerId, AuditInfo(now, actorId, now, actorId))
        installations.create(installation)
        return SaveInstallationResult.Saved(installation)
    }
}

/** Replaces every field of an installation. Its customer does not change. */
class UpdateInstallationUseCase(
    private val installations: InstallationRepository,
    private val users: UserRepository,
    private val clock: Clock,
) {
    operator fun invoke(actorId: UUID, id: UUID, input: InstallationInput): SaveInstallationResult {
        val current = installations.findById(id) ?: return SaveInstallationResult.NotFound
        val fields = try {
            // The current usual technician stays valid even if they were deactivated since
            input.validated(users, clock.today(), keepTechnician = current.usualTechnicianId)
        } catch (e: InvalidInput) {
            return SaveInstallationResult.Invalid(e.error)
        }
        val installation = fields.toInstallation(id, current.customerId, current.audit.copy(updatedAt = clock.instant(), updatedBy = actorId))
        installations.update(installation)
        return SaveInstallationResult.Saved(installation)
    }
}

private fun InstallationInput.validated(users: UserRepository, today: LocalDate, keepTechnician: UUID? = null): InstallationInput {
    if ((latitude == null) != (longitude == null)) throw InvalidInput(InputError.INVALID_COORDINATES)
    // A maintenance already done: not in the future
    if (lastMaintenanceOn != null && lastMaintenanceOn.isAfter(today)) throw InvalidInput(InputError.INVALID_DATE)
    if (latitude != null && latitude !in -90.0..90.0) throw InvalidInput(InputError.INVALID_COORDINATES)
    if (longitude != null && longitude !in -180.0..180.0) throw InvalidInput(InputError.INVALID_COORDINATES)
    if (plannedMonth != null && plannedMonth !in 1..12) throw InvalidInput(InputError.INVALID_MONTH)
    if (usualTechnicianId != null && usualTechnicianId != keepTechnician) {
        val technician = users.findById(usualTechnicianId)
        if (technician == null || !technician.active || !technician.holdsAny(TECHNICIAN_ROLES)) throw InvalidInput(InputError.INVALID_TECHNICIAN)
    }
    return copy(
        name = name.required(InputError.INVALID_NAME, MAX_NAME_LENGTH),
        address = address.cleaned(),
        building = building.clean(),
        block = block.clean(),
        floor = floor.clean(),
        zone = zone.clean(),
        accessInstructions = accessInstructions.clean(MAX_NOTES_LENGTH),
        siteContactName = siteContactName.clean(),
        siteContactPhone = siteContactPhone.clean(),
        technicalNotes = technicalNotes.clean(MAX_NOTES_LENGTH),
    )
}

private fun InstallationInput.toInstallation(id: UUID, customerId: UUID, audit: AuditInfo) = Installation(
    id = id,
    customerId = customerId,
    name = name,
    address = address,
    building = building,
    block = block,
    floor = floor,
    zone = zone,
    latitude = latitude,
    longitude = longitude,
    accessInstructions = accessInstructions,
    siteContactName = siteContactName,
    siteContactPhone = siteContactPhone,
    periodicity = periodicity,
    plannedMonth = plannedMonth,
    usualTechnicianId = usualTechnicianId,
    status = status,
    technicalNotes = technicalNotes,
    audit = audit,
    lastMaintenanceOn = lastMaintenanceOn,
)
